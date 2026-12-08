package com.tuneflow.tv

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.tuneflow.core.network.radio.RadioStation
import com.tuneflow.core.network.radio.radioStationId
import com.tuneflow.core.network.radio.radioStream
import java.util.Calendar
import java.util.TimeZone

/** Stands for the last queue of music, in place of the address of a radio. */
internal const val MUSIC_ALARM_URL = "tuneflow:music-queue"

/** The radio that wakes the listener up, at the same time every day or only once. */
internal data class RadioAlarm(
    val hour: Int,
    val minute: Int,
    val daily: Boolean,
    val stationName: String,
    val streamUrl: String,
    val logoUrl: String? = null,
    /** When it rings next, as last planned. */
    val ringsAtMs: Long = 0L,
) {
    val isMusic: Boolean get() = streamUrl == MUSIC_ALARM_URL

    val time: String get() = "${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')}"

    fun station(): RadioStation =
        RadioStation(
            id = radioStationId(streamUrl),
            name = stationName,
            streams = listOf(radioStream(streamUrl)),
            logoUrl = logoUrl,
        )
}

/** The next time it is [hour]:[minute], strictly after [nowMs]. */
internal fun nextAlarmTime(
    hour: Int,
    minute: Int,
    nowMs: Long,
    zone: TimeZone = TimeZone.getDefault(),
): Long {
    val next =
        Calendar.getInstance(zone).apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
    if (next.timeInMillis <= nowMs) {
        next.add(Calendar.DAY_OF_MONTH, 1)
        // A time skipped by the change to summer time must not move the following days.
        next.set(Calendar.HOUR_OF_DAY, hour)
        next.set(Calendar.MINUTE, minute)
    }
    return next.timeInMillis
}

/** Keeps the alarm and plans it with Android, which rings it even when the application is closed. */
internal class RadioAlarmScheduler(
    context: Context,
) {
    private val appContext = context.applicationContext
    private val preferences = appContext.getSharedPreferences("tuneflow_radio_alarm", Context.MODE_PRIVATE)
    private val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    /** Whether Android lets the application ring at an exact time. */
    fun isAllowed(): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()

    fun load(): RadioAlarm? {
        val streamUrl = preferences.getString(URL, null) ?: return null
        return RadioAlarm(
            hour = preferences.getInt(HOUR, 0),
            minute = preferences.getInt(MINUTE, 0),
            daily = preferences.getBoolean(DAILY, false),
            stationName = preferences.getString(NAME, null).orEmpty(),
            streamUrl = streamUrl,
            logoUrl = preferences.getString(LOGO, null),
            ringsAtMs = preferences.getLong(RINGS_AT, 0L),
        )
    }

    /** Plans the next ringing; returns the alarm as planned, or null when Android does not allow it. */
    fun schedule(alarm: RadioAlarm): RadioAlarm? {
        val planned = alarm.copy(ringsAtMs = nextAlarmTime(alarm.hour, alarm.minute, System.currentTimeMillis()))
        if (!isAllowed() || !plan(planned.ringsAtMs)) return null
        preferences.edit()
            .putInt(HOUR, planned.hour)
            .putInt(MINUTE, planned.minute)
            .putBoolean(DAILY, planned.daily)
            .putString(NAME, planned.stationName)
            .putString(URL, planned.streamUrl)
            .putString(LOGO, planned.logoUrl)
            .putLong(RINGS_AT, planned.ringsAtMs)
            .apply()
        return planned
    }

    private fun plan(atMs: Long): Boolean =
        try {
            alarmManager.setAlarmClock(AlarmManager.AlarmClockInfo(atMs, openApplication()), ringing())
            true
        } catch (_: SecurityException) {
            false
        }

    fun cancel() {
        alarmManager.cancel(ringing())
        preferences.edit().clear().apply()
    }

    /** Android forgets alarms when the device restarts: this plans it again. */
    fun restore() {
        val alarm = load() ?: return
        // A single alarm whose time went by while the device was off is over.
        if (!alarm.daily && alarm.ringsAtMs <= System.currentTimeMillis()) cancel() else schedule(alarm)
    }

    private fun ringing(): PendingIntent =
        PendingIntent.getBroadcast(appContext, 0, Intent(appContext, RadioAlarmReceiver::class.java), PENDING_FLAGS)

    private fun openApplication(): PendingIntent =
        PendingIntent.getActivity(appContext, 0, Intent(appContext, MainActivity::class.java), PENDING_FLAGS)

    private companion object {
        const val PENDING_FLAGS = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        const val HOUR = "hour"
        const val MINUTE = "minute"
        const val DAILY = "daily"
        const val NAME = "station_name"
        const val URL = "stream_url"
        const val LOGO = "logo_url"
        const val RINGS_AT = "rings_at"
    }
}
