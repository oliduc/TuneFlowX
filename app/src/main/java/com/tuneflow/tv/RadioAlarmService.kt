package com.tuneflow.tv

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import com.tuneflow.core.design.LanguageStore
import com.tuneflow.core.design.tr
import com.tuneflow.core.player.PlaybackQueue
import com.tuneflow.core.player.PlayerGraph
import com.tuneflow.core.player.QueueStore
import com.tuneflow.core.player.TvPlayerManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException

private const val ACTION_STOP = "com.tuneflow.tv.STOP_RADIO_ALARM"
private const val CHANNEL = "radio_alarm"
private const val NOTIFICATION_ID = 41
private const val WAKE_UP_MS = 30_000L

/** The time a radio is given to be heard before the ringtone of the device takes over. */
private const val RADIO_DEADLINE_MS = 45_000L
private const val RINGTONE_LIMIT_MS = 10 * 60_000L
private const val AWAKE_LIMIT_MS = 2 * 60 * 60_000L

/** Plays the radio of the alarm, and rings with the ringtone of the device if it cannot be heard. */
class RadioAlarmService : Service() {
    private var scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var ringtone: MediaPlayer? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var player: TvPlayerManager? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        LanguageStore.load(this)
        val url = intent?.getStringExtra(EXTRA_URL)
        if (intent?.action == ACTION_STOP || url == null) {
            player?.pause()
            stopSelf()
        } else {
            val name = intent.getStringExtra(EXTRA_NAME).orEmpty().ifBlank { tr("Music") }
            startForeground(NOTIFICATION_ID, notification(name))
            ring(RadioAlarm(0, 0, false, name, url, intent.getStringExtra(EXTRA_LOGO)))
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        stopRingtone()
        player?.endWakeUp()
        wakeLock?.takeIf { it.isHeld }?.release()
        super.onDestroy()
    }

    private fun ring(alarm: RadioAlarm) {
        scope.cancel()
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        stopRingtone()
        stayAwake()
        raiseMediaVolume()
        val manager = PlayerGraph.get(applicationContext)
        player = manager
        scope.launch {
            val queue =
                if (alarm.isMusic) {
                    lastQueue()
                } else {
                    PlaybackQueue(items = listOf(alarm.station().toQueueItem(tr("Live"))))
                }
            if (queue != null) {
                manager.playQueue(queue.items, queue.currentIndex.coerceIn(0, queue.items.lastIndex))
                manager.wakeUp(WAKE_UP_MS)
            }
            watch(manager, startedAtOnce = queue != null)
        }
    }

    /** The music listened to last, kept by the player; null when there is none. */
    private suspend fun lastQueue(): PlaybackQueue? =
        QueueStore(applicationContext).queueFlow.first()?.takeIf { it.items.isNotEmpty() }

    /** Follows the alarm: it ends with a pause, and the ringtone takes over if nothing can be heard. */
    private fun watch(
        manager: TvPlayerManager,
        startedAtOnce: Boolean,
    ) {
        scope.launch {
            manager.isPlaying.first { it }
            stopRingtone()
            // From then on, a pause from any button ends the alarm.
            manager.playbackStatus.first { !it.expectedToPlay }
            stopSelf()
        }
        scope.launch {
            // With nothing to play, the ringtone does not wait.
            delay(if (startedAtOnce) RADIO_DEADLINE_MS else 0L)
            if (!manager.isPlaying.value) {
                startRingtone()
                withTimeoutOrNull(RINGTONE_LIMIT_MS) {
                    // A pause ends the ringing; a radio refused from the start leaves it ringing.
                    if (manager.playbackStatus.value.expectedToPlay) {
                        manager.playbackStatus.first { !it.expectedToPlay }
                    } else {
                        awaitCancellation()
                    }
                }
                if (!manager.isPlaying.value) {
                    manager.pause()
                    stopSelf()
                }
            }
        }
    }

    private fun stayAwake() {
        if (wakeLock?.isHeld == true) return
        val power = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock =
            power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "TuneFlow:radioAlarm").apply { acquire(AWAKE_LIMIT_MS) }
    }

    /** A media volume left very low would make a silent alarm. */
    private fun raiseMediaVolume() {
        val audio = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val half = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC) / 2
        if (audio.getStreamVolume(AudioManager.STREAM_MUSIC) < half) {
            // Refused by Android in some "do not disturb" states.
            runCatching { audio.setStreamVolume(AudioManager.STREAM_MUSIC, half, 0) }
        }
    }

    private fun startRingtone() {
        val sound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM) ?: return
        val media = MediaPlayer()
        ringtone = media
        try {
            media.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build())
            media.setDataSource(this, sound)
            media.isLooping = true
            media.prepare()
            media.start()
        } catch (_: IOException) {
            stopRingtone()
        } catch (_: IllegalStateException) {
            stopRingtone()
        }
    }

    private fun stopRingtone() {
        ringtone?.release()
        ringtone = null
    }

    private fun notification(stationName: String) =
        NotificationCompat.Builder(this, createChannel())
            .setSmallIcon(R.drawable.ic_tuneflow)
            .setContentTitle(tr("Alarm"))
            .setContentText(stationName)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setOngoing(true)
            .setContentIntent(
                PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE),
            ).addAction(
                0,
                tr("Stop the alarm"),
                PendingIntent.getService(
                    this,
                    0,
                    Intent(this, RadioAlarmService::class.java).setAction(ACTION_STOP),
                    PendingIntent.FLAG_IMMUTABLE,
                ),
            ).build()

    private fun createChannel(): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL, tr("Alarm"), NotificationManager.IMPORTANCE_HIGH)
            // The radio is the sound of the alarm.
            channel.setSound(null, null)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
        return CHANNEL
    }

    internal companion object {
        private const val EXTRA_NAME = "name"
        private const val EXTRA_URL = "url"
        private const val EXTRA_LOGO = "logo"

        fun ringIntent(
            context: Context,
            alarm: RadioAlarm,
        ): Intent =
            Intent(context, RadioAlarmService::class.java)
                .putExtra(EXTRA_NAME, alarm.stationName)
                .putExtra(EXTRA_URL, alarm.streamUrl)
                .putExtra(EXTRA_LOGO, alarm.logoUrl)
    }
}
