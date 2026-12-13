package com.tuneflow.core.player

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Metadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.extractor.metadata.icy.IcyInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private const val POSITION_SAVE_INTERVAL_MS = 10_000L

@Suppress("TooManyFunctions", "LargeClass")
class TvPlayerManager(
    context: Context,
    private val queueStore: QueueStore,
    scrobbleReporter: ScrobbleReporter = NoOpScrobbleReporter,
) : PlaybackController {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val appContext = context.applicationContext
    private var lastError: PlaybackException? = null
    private var expectedToPlay = false
    private var fallbackMonitorJob: Job? = null
    private var positionSaveJob: Job? = null
    private var isReleased = false
    private val listenSessionTracker = ListenSessionTracker(scope, scrobbleReporter)
    private var isLivePaused = false
    private val liveReconnector =
        LiveReconnector(
            scope = scope,
            shouldReconnect = { isLive() && player.playWhenReady && !player.isPlaying },
            reconnect = ::rejoinLive,
            stallTimeoutMs = { LIVE_STALL_TIMEOUT_MS + _prebufferSeconds.value * 1_000L },
        )
    private val radioPreferences = appContext.getSharedPreferences(RADIO_PREFERENCES, Context.MODE_PRIVATE)
    private val _prebufferSeconds = MutableStateFlow(radioPreferences.getInt(PREBUFFER_KEY, 0))

    /** The sound of a radio held in advance before it starts. */
    val prebufferSeconds: StateFlow<Int> = _prebufferSeconds.asStateFlow()

    private val _radioVolumePercent = MutableStateFlow(RADIO_LAUNCH_VOLUME_PERCENT)

    /** The volume of the radios, back to the same level at each launch. The music keeps the full one. */
    val radioVolumePercent: StateFlow<Int> = _radioVolumePercent.asStateFlow()

    /** Lowers the sound for a while: going to sleep, or waking up. */
    private var fade = 1f
    private var wakeUpJob: Job? = null

    private var crossfadeMs = 0L
    private var crossfadeGain = 1f
    private var crossfadeWatcher: Job? = null
    private var crossfadeRamp: Job? = null
    private var outgoingPlayer: ExoPlayer? = null

    private val _streamTitle = MutableStateFlow<String?>(null)

    /** What a radio announces inside its stream, usually the song on the air. */
    val streamTitle: StateFlow<String?> = _streamTitle.asStateFlow()

    private val _queue = MutableStateFlow(PlaybackQueue())
    override val queue: StateFlow<PlaybackQueue> = _queue.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    override val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _playbackStatus = MutableStateFlow(PlaybackStatus())
    override val playbackStatus: StateFlow<PlaybackStatus> = _playbackStatus.asStateFlow()

    private val _playbackMode = MutableStateFlow(PlaybackMode.Default)
    override val playbackMode: StateFlow<PlaybackMode> = _playbackMode.asStateFlow()

    private val _keepsPlayingInBackground = MutableStateFlow(false)
    val keepsPlayingInBackground: StateFlow<Boolean> = _keepsPlayingInBackground.asStateFlow()

    /** Whether a radio is playing, for the playback thread. */
    @Volatile
    private var isLiveForLoading = false

    @androidx.annotation.OptIn(markerClass = [UnstableApi::class])
    private fun newRenderersFactory() =
        DefaultRenderersFactory(appContext)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER)
            .setEnableDecoderFallback(true)

    @androidx.annotation.OptIn(markerClass = [UnstableApi::class])
    private fun newMediaSourceFactory() =
        DefaultMediaSourceFactory(
            SelectiveCacheDataSource.Factory(
                direct = DefaultDataSource.Factory(appContext),
                cache = PlaybackCache.get(appContext),
                upstream = DefaultDataSource.Factory(appContext),
            ),
        )

    @androidx.annotation.OptIn(markerClass = [UnstableApi::class])
    val player: ExoPlayer =
        ExoPlayer.Builder(appContext, newRenderersFactory())
            .setHandleAudioBecomingNoisy(true)
            .setMediaSourceFactory(newMediaSourceFactory())
            .setLoadControl(
                LiveStartLoadControl { if (isLiveForLoading) _prebufferSeconds.value * 1_000_000L else 0L },
            )
            .build().also { exo ->
                exo.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(C.USAGE_MEDIA)
                        .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                        .build(),
                    true,
                )
                exo.playWhenReady = true
                exo.addListener(
                    object : Player.Listener {
                        override fun onMetadata(metadata: Metadata) {
                            val announced =
                                (0 until metadata.length()).firstNotNullOfOrNull { (metadata.get(it) as? IcyInfo)?.title }
                            if (announced != null && isLive()) _streamTitle.value = announced.trim().ifEmpty { null }
                        }

                        override fun onIsPlayingChanged(isPlaying: Boolean) {
                            _isPlaying.value = isPlaying
                            if (isPlaying) startPositionSaving() else savePositionAndStop()
                            if (isPlaying) {
                                startCurrentListen()
                                liveReconnector.onPlaying()
                                lastError = null
                                cancelFallbackMonitor()
                            } else if (expectedToPlay) {
                                pauseCurrentListen()
                                scheduleFallbackMonitor()
                            } else {
                                pauseCurrentListen()
                            }
                            updatePlaybackStatus()
                        }

                        override fun onPlaybackStateChanged(playbackState: Int) {
                            when (playbackState) {
                                Player.STATE_BUFFERING -> {
                                    pauseCurrentListen()
                                    if (isLive() && exo.playWhenReady) liveReconnector.onLoading()
                                    if (expectedToPlay) scheduleFallbackMonitor()
                                }
                                Player.STATE_READY -> {
                                    lastError = null
                                    if (exo.isPlaying) {
                                        startCurrentListen()
                                        cancelFallbackMonitor()
                                    } else if (expectedToPlay) {
                                        pauseCurrentListen()
                                        scheduleFallbackMonitor()
                                    }
                                }
                                Player.STATE_ENDED -> {
                                    endCurrentListen()
                                    if (isLive() && exo.playWhenReady) liveReconnector.onFailure()
                                    if (_playbackMode.value != PlaybackMode.Loop) {
                                        expectedToPlay = false
                                        cancelFallbackMonitor()
                                    }
                                }
                                Player.STATE_IDLE -> {
                                    pauseCurrentListen()
                                    if (expectedToPlay) scheduleFallbackMonitor()
                                }
                            }
                            updateQueueIndex(exo.currentMediaItemIndex)
                            updatePlaybackStatus()
                        }

                        override fun onPlayWhenReadyChanged(
                            playWhenReady: Boolean,
                            reason: Int,
                        ) {
                            if (isLive()) onLivePlayWhenReady(playWhenReady)
                            if (!playWhenReady) cancelCrossfade()
                            if (!playWhenReady && !exo.isPlaying) {
                                pauseCurrentListen()
                                expectedToPlay = false
                                cancelFallbackMonitor()
                            }
                            updatePlaybackStatus()
                        }

                        override fun onMediaItemTransition(
                            mediaItem: MediaItem?,
                            reason: Int,
                        ) {
                            lastError = null
                            _streamTitle.value = null
                            if (reason.isNaturalTransition()) {
                                endCurrentListen()
                            }
                            updateQueueIndex(exo.currentMediaItemIndex)
                            liveReconnector.cancel()
                            // A station chosen from the lock screen after a failure has to be loaded.
                            if (isLive() && exo.playWhenReady && exo.playbackState == Player.STATE_IDLE) exo.prepare()
                            listenSessionTracker.onMediaChanged(
                                trackId = mediaItem?.mediaId?.takeUnless { isLive() },
                                forceNewSession = reason != Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED,
                            )
                            if (exo.isPlaying) {
                                startCurrentListen()
                            }
                            if (expectedToPlay) {
                                scheduleFallbackMonitor()
                            }
                            updatePlaybackStatus()
                            persist()
                        }

                        override fun onPositionDiscontinuity(
                            oldPosition: Player.PositionInfo,
                            newPosition: Player.PositionInfo,
                            reason: Int,
                        ) {
                            _queue.update { it.seek(exo.currentPosition) }
                            updateQueueIndex(exo.currentMediaItemIndex)
                            updatePlaybackStatus()
                            if (shouldPersistOnPositionDiscontinuity(reason)) {
                                persist()
                            }
                        }

                        override fun onPlayerError(error: PlaybackException) {
                            pauseCurrentListen()
                            lastError = error
                            if (isLive() && exo.playWhenReady) liveReconnector.onFailure()
                            if (!tryFallbackForCurrentItem()) {
                                _isPlaying.value = false
                                cancelFallbackMonitor()
                            }
                            updatePlaybackStatus()
                        }
                    },
                )
                // NOTE: Do NOT call updatePlaybackStatus() here.
                // The `player` val is not yet assigned when this .also{} block runs,
                // so updatePlaybackStatus() would NPE on player.playWhenReady (API 25).
                // The initial PlaybackStatus() default value is already correct.
            }

    val sleepTimer =
        SleepTimer(
            scope = scope,
            nowMs = SystemClock::elapsedRealtime,
            setVolume = ::setFade,
            stop = { player.pause() },
        )

    fun setRadioVolumePercent(percent: Int) {
        _radioVolumePercent.value = percent.coerceIn(0, 100)
        applyVolume()
    }

    /** Raises the sound from silence over [durationMs], as an alarm does. */
    fun wakeUp(durationMs: Long) {
        sleepTimer.set(null)
        setFade(0f)
        wakeUpJob =
            scope.launch {
                for (step in 1..WAKE_UP_STEPS) {
                    delay(durationMs / WAKE_UP_STEPS)
                    setFade(step.toFloat() / WAKE_UP_STEPS)
                }
            }
    }

    /** Gives the full sound back to a radio that was waking someone up. */
    fun endWakeUp() {
        wakeUpJob?.cancel()
        wakeUpJob = null
        setFade(1f)
    }

    private fun setFade(value: Float) {
        fade = value
        applyVolume()
    }

    private fun applyVolume() {
        player.volume = fade * crossfadeGain * if (isLive()) _radioVolumePercent.value / 100f else 1f
    }

    /** Brings back the saved queue, paused where it was left. */
    suspend fun restore() {
        val saved = queueStore.queueFlow.first() ?: return
        // Something may have started playing while the saved queue was being read.
        if (saved.items.isEmpty() || _queue.value.items.isNotEmpty()) return

        expectedToPlay = false
        _queue.value = saved
        isLiveForLoading = saved.currentItem?.isLive == true
        applyVolume()
        _playbackMode.value = saved.playbackMode
        player.playWhenReady = false
        val live = saved.currentItem?.isLive == true
        player.repeatMode = repeatModeFor(saved.playbackMode, live)
        player.setMediaItems(saved.items.map { it.toMediaItem() }, saved.currentIndex, if (live) C.TIME_UNSET else saved.currentPositionMs)
        // A radio is only connected to once it is listened to.
        if (!live) player.prepare()
        updatePlaybackStatus()
    }

    override fun playQueue(
        items: List<QueueItem>,
        startIndex: Int,
        sourcePlaylistId: String?,
        sourcePlaylistName: String?,
        playWhenReady: Boolean,
    ) {
        if (items.isEmpty()) return

        cancelCrossfade()
        listenSessionTracker.reset()
        val queue = PlaybackQueue().replace(items, startIndex, sourcePlaylistId, sourcePlaylistName)
        _queue.value = queue
        isLiveForLoading = queue.currentItem?.isLive == true
        applyVolume()
        _streamTitle.value = null
        lastError = null
        expectedToPlay = playWhenReady
        resetLive()

        val mediaItems = items.map { it.toMediaItem() }
        player.playWhenReady = playWhenReady
        if (!playWhenReady) player.stop()
        player.setMediaItems(mediaItems, queue.currentIndex, 0L)
        player.repeatMode = repeatModeFor(_playbackMode.value, isLive())
        if (playWhenReady) {
            player.prepare()
            player.play()
            scheduleFallbackMonitor()
        } else {
            player.pause()
        }
        updatePlaybackStatus()
        persist()
    }

    private fun isSongPlaying(): Boolean =
        player.playWhenReady && (player.playbackState == Player.STATE_READY || player.playbackState == Player.STATE_BUFFERING)

    override fun replaceUpcoming(
        items: List<QueueItem>,
        sourcePlaylistId: String?,
        sourcePlaylistName: String?,
    ) {
        val queue = _queue.value
        val current = queue.currentItem
        if (items.isEmpty() || current == null || current.isLive || !isSongPlaying() || player.mediaItemCount == 0) {
            playQueue(items, 0, sourcePlaylistId, sourcePlaylistName)
            return
        }

        val index = player.currentMediaItemIndex.coerceIn(0, queue.items.lastIndex)
        if (index + 1 < player.mediaItemCount) player.removeMediaItems(index + 1, player.mediaItemCount)
        player.addMediaItems(items.map { it.toMediaItem() })
        _queue.value =
            queue.copy(
                items = queue.items.take(index + 1) + items,
                currentIndex = index,
                sourcePlaylistId = sourcePlaylistId?.trim()?.takeIf(String::isNotEmpty),
                sourcePlaylistName = sourcePlaylistName?.trim()?.takeIf(String::isNotEmpty),
            )
        persist()
    }

    override fun play() {
        if (_queue.value.items.isEmpty()) return
        lastError = null
        expectedToPlay = true
        if (player.playbackState == Player.STATE_IDLE) player.prepare()
        // A finished queue starts again from its beginning.
        if (player.playbackState == Player.STATE_ENDED) {
            player.seekToDefaultPosition(if (isLive()) player.currentMediaItemIndex else 0)
        }
        player.play()
        scheduleFallbackMonitor()
        updatePlaybackStatus()
    }

    override fun pause() {
        pauseCurrentListen()
        expectedToPlay = false
        player.pause()
        liveReconnector.cancel()
        cancelFallbackMonitor()
        updatePlaybackStatus()
        persist()
    }

    override fun seekTo(positionMs: Long) {
        // What was broadcast cannot be gone back to.
        if (isLive()) return
        player.seekTo(positionMs)
        _queue.update { it.seek(positionMs) }
        updatePlaybackStatus()
    }

    override fun playFromIndex(
        index: Int,
        playWhenReady: Boolean,
    ) {
        val queue = _queue.value
        if (queue.items.isEmpty()) return

        val clamped = index.coerceIn(0, queue.items.lastIndex)
        cancelCrossfade()
        listenSessionTracker.reset()
        lastError = null
        expectedToPlay = playWhenReady
        resetLive()
        player.playWhenReady = playWhenReady
        if (!playWhenReady) player.stop()
        player.seekToDefaultPosition(clamped)
        if (playWhenReady && player.playbackState == Player.STATE_IDLE) {
            player.prepare()
        }
        if (playWhenReady) {
            player.play()
            scheduleFallbackMonitor()
        } else {
            player.pause()
        }
        updateQueueIndex(clamped)
        updatePlaybackStatus()
        persist()
    }

    override fun retryCurrent() {
        if (_queue.value.items.isEmpty()) return
        lastError = null
        expectedToPlay = true
        if (player.playbackState == Player.STATE_IDLE) {
            player.prepare()
        }
        player.playWhenReady = true
        player.play()
        scheduleFallbackMonitor()
        updatePlaybackStatus()
    }

    override fun stopAndClear() {
        cancelCrossfade()
        listenSessionTracker.reset()
        expectedToPlay = false
        lastError = null
        resetLive()
        cancelFallbackMonitor()
        player.pause()
        player.stop()
        player.clearMediaItems()
        _queue.value = PlaybackQueue()
        isLiveForLoading = false
        _streamTitle.value = null
        endWakeUp()
        sleepTimer.set(null)
        _isPlaying.value = false
        _playbackStatus.value = PlaybackStatus()
        _playbackMode.value = PlaybackMode.Default
        player.repeatMode = Player.REPEAT_MODE_OFF
        scope.launch {
            queueStore.clear()
        }
    }

    override fun next() {
        if (isLive()) {
            playStationBeside(1)
            return
        }
        cancelCrossfade()
        listenSessionTracker.reset()
        lastError = null
        expectedToPlay = player.playWhenReady || _isPlaying.value
        player.seekToNextMediaItem()
        updateQueueIndex(player.currentMediaItemIndex)
        scheduleFallbackMonitor()
        updatePlaybackStatus()
        persist()
    }

    override fun previous() {
        if (isLive()) {
            playStationBeside(-1)
            return
        }
        cancelCrossfade()
        listenSessionTracker.reset()
        lastError = null
        expectedToPlay = player.playWhenReady || _isPlaying.value
        player.seekToPreviousMediaItem()
        updateQueueIndex(player.currentMediaItemIndex)
        scheduleFallbackMonitor()
        updatePlaybackStatus()
        persist()
    }

    override fun currentPositionMs(): Long = player.currentPosition.coerceAtLeast(0L)

    override fun durationMs(): Long = player.duration.coerceAtLeast(0L)

    override fun cyclePlaybackMode() {
        if (isLive()) return
        when (_playbackMode.value) {
            PlaybackMode.Default -> {
                val queue = _queue.value
                if (queue.items.isEmpty()) return

                val currentItem = queue.currentItem
                val remainingItems = queue.items.filterIndexed { index, _ -> index != queue.currentIndex }.shuffled()
                val reorderedItems = listOfNotNull(currentItem) + remainingItems
                val currentPositionMs = player.currentPosition.coerceAtLeast(0L)

                _queue.value = queue.copy(items = reorderedItems, currentIndex = 0, currentPositionMs = currentPositionMs)
                player.setMediaItems(reorderedItems.map { it.toMediaItem() }, 0, currentPositionMs)
                player.repeatMode = Player.REPEAT_MODE_OFF
                player.prepare()
                if (expectedToPlay || _isPlaying.value) {
                    player.playWhenReady = true
                    player.play()
                }
                _playbackMode.value = PlaybackMode.Shuffle
                updatePlaybackStatus()
                persist()
            }

            PlaybackMode.Shuffle -> {
                _playbackMode.value = PlaybackMode.Loop
                player.repeatMode = Player.REPEAT_MODE_ALL
                updatePlaybackStatus()
                persist()
            }

            PlaybackMode.Loop -> {
                _playbackMode.value = PlaybackMode.Default
                player.repeatMode = Player.REPEAT_MODE_OFF
                updatePlaybackStatus()
                persist()
            }
        }
    }

    /** While on, the processor and the network stay awake during playback with the screen off. */
    @androidx.annotation.OptIn(markerClass = [UnstableApi::class])
    fun setKeepsPlayingInBackground(enabled: Boolean) {
        if (isReleased) return
        player.setWakeMode(if (enabled) C.WAKE_MODE_NETWORK else C.WAKE_MODE_NONE)
        _keepsPlayingInBackground.value = enabled
    }

    /**
     * Sets how long one song fades into the next: 0 for none. The song is handed over a few
     * seconds before its end: a second player finishes it, fading out, while the main player
     * already starts the next one, fading in.
     */
    fun setCrossfadeSeconds(seconds: Int) {
        crossfadeMs = seconds.coerceAtLeast(0) * 1_000L
        crossfadeWatcher?.cancel()
        crossfadeWatcher = null
        if (crossfadeMs == 0L) {
            cancelCrossfade()
            return
        }
        crossfadeWatcher =
            scope.launch {
                while (isActive) {
                    delay(CROSSFADE_POLL_MS)
                    startCrossfadeIfDue()
                }
            }
    }

    private fun canCrossfade(): Boolean =
        !isReleased && outgoingPlayer == null && !isLive() && player.isPlaying && player.hasNextMediaItem() &&
            !(_playbackMode.value == PlaybackMode.Loop && _queue.value.items.size <= 1)

    private fun startCrossfadeIfDue() {
        if (!canCrossfade()) return
        val duration = player.duration
        if (duration == C.TIME_UNSET || duration <= 0L) return
        // A short song gets a shorter fade: never more than a third of it.
        val fadeMs = minOf(crossfadeMs, duration / CROSSFADE_MAX_SHARE)
        val position = player.currentPosition
        val remaining = duration - position
        if (remaining in CROSSFADE_MIN_REMAINING_MS..fadeMs) beginCrossfade(position, remaining)
    }

    @androidx.annotation.OptIn(markerClass = [UnstableApi::class])
    private fun beginCrossfade(
        positionMs: Long,
        fadeMs: Long,
    ) {
        val item = player.currentMediaItem ?: return
        val helper =
            ExoPlayer.Builder(appContext, newRenderersFactory())
                .setMediaSourceFactory(newMediaSourceFactory())
                .build()
        // The helper only finishes the song: the main player keeps the focus, the queue and the session.
        helper.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                .build(),
            false,
        )
        helper.setMediaItem(item, positionMs)
        helper.volume = fade
        helper.prepare()
        helper.play()
        outgoingPlayer = helper
        endCurrentListen()
        crossfadeGain = 0f
        applyVolume()
        player.seekToNextMediaItem()
        crossfadeRamp =
            scope.launch {
                val started = SystemClock.elapsedRealtime()
                while (isActive) {
                    val progress = ((SystemClock.elapsedRealtime() - started).toFloat() / fadeMs).coerceIn(0f, 1f)
                    // Equal power: the sum of the two sounds keeps the same loudness.
                    val angle = progress * (Math.PI.toFloat() / 2f)
                    crossfadeGain = kotlin.math.sin(angle)
                    helper.volume = fade * kotlin.math.cos(angle)
                    applyVolume()
                    if (progress >= 1f) break
                    delay(CROSSFADE_STEP_MS)
                }
                finishCrossfade()
            }
    }

    private fun finishCrossfade() {
        outgoingPlayer?.release()
        outgoingPlayer = null
        crossfadeGain = 1f
        if (!isReleased) applyVolume()
    }

    /** Ends a fade in progress at once: the old song stops, the new one is at full volume. */
    private fun cancelCrossfade() {
        crossfadeRamp?.cancel()
        crossfadeRamp = null
        if (outgoingPlayer != null || crossfadeGain != 1f) finishCrossfade()
    }

    fun setPrebufferSeconds(seconds: Int) {
        _prebufferSeconds.value = seconds
        radioPreferences.edit().putInt(PREBUFFER_KEY, seconds).apply()
    }

    fun release() {
        crossfadeWatcher?.cancel()
        cancelCrossfade()
        wakeUpJob?.cancel()
        sleepTimer.set(null)
        listenSessionTracker.reset()
        cancelFallbackMonitor()
        positionSaveJob?.cancel()
        liveReconnector.cancel()
        persist()
        isReleased = true
        player.release()
    }

    fun setScrobbleReporter(reporter: ScrobbleReporter) {
        listenSessionTracker.setReporter(reporter)
        if (player.isPlaying) startCurrentListen()
    }

    private fun isLive(): Boolean = _queue.value.currentItem?.isLive == true

    private fun resetLive() {
        isLivePaused = false
        liveReconnector.cancel()
    }

    /** After a pause, from any button, a radio starts again with what is on the air. */
    private fun onLivePlayWhenReady(playWhenReady: Boolean) {
        if (!playWhenReady) {
            isLivePaused = true
            expectedToPlay = false
            liveReconnector.cancel()
        } else if (isLivePaused) {
            isLivePaused = false
            expectedToPlay = true
            rejoinLive()
        }
    }

    private fun rejoinLive() {
        player.stop()
        player.seekToDefaultPosition()
        player.prepare()
    }

    /** The list of stations goes round. */
    private fun playStationBeside(step: Int) {
        val queue = _queue.value
        if (queue.items.isEmpty()) return
        playFromIndex((queue.currentIndex + step).mod(queue.items.size))
    }

    private fun startCurrentListen() {
        // Radios are not listens of the music library.
        if (isLive()) return
        val track = _queue.value.currentItem ?: return
        listenSessionTracker.onPlaying(track.id, track.durationMs)
    }

    private fun pauseCurrentListen() {
        _queue.value.currentItem?.let { listenSessionTracker.onPaused(it.id) }
    }

    private fun endCurrentListen() {
        listenSessionTracker.onEnded()
    }

    private fun Int.isNaturalTransition(): Boolean =
        this == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO ||
            this == Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT

    private fun scheduleFallbackMonitor() {
        cancelFallbackMonitor()

        val queueSnapshot = _queue.value
        val trackIndex = queueSnapshot.currentIndex
        val track = queueSnapshot.currentItem ?: return
        if (track.fallbackStreamUrl.isNullOrBlank()) return

        fallbackMonitorJob =
            scope.launch {
                delay(5_000L)
                if (!expectedToPlay) return@launch
                if (_queue.value.currentIndex != trackIndex) return@launch
                if (player.isPlaying) return@launch
                tryFallbackForCurrentItem()
                updatePlaybackStatus()
            }
    }

    private fun cancelFallbackMonitor() {
        fallbackMonitorJob?.cancel()
        fallbackMonitorJob = null
    }

    private fun tryFallbackForCurrentItem(): Boolean {
        val queue = _queue.value
        val fallbackItem = queue.currentItem?.audioFallback(expectedToPlay) ?: return false
        val updatedItems = queue.items.mapIndexed { index, item -> if (index == queue.currentIndex) fallbackItem else item }
        val updatedQueue = queue.copy(items = updatedItems, currentPositionMs = player.currentPosition.coerceAtLeast(0L))

        _queue.value = updatedQueue
        lastError = null
        player.setMediaItems(updatedItems.map { it.toMediaItem() }, updatedQueue.currentIndex, updatedQueue.currentPositionMs)
        player.prepare()
        if (expectedToPlay) player.play()
        scheduleFallbackMonitor()
        persist()
        return true
    }

    private fun updateQueueIndex(index: Int) {
        _queue.update { queue ->
            if (queue.items.isEmpty()) {
                queue
            } else {
                queue.copy(
                    currentIndex = index.coerceIn(0, queue.items.lastIndex),
                    currentPositionMs = player.currentPosition.coerceAtLeast(0L),
                )
            }
        }
    }

    private fun updatePlaybackStatus() {
        val suppressionMessage =
            if (player.playWhenReady && player.playbackSuppressionReason != Player.PLAYBACK_SUPPRESSION_REASON_NONE) {
                "Playback is currently suppressed by the device."
            } else {
                null
            }

        _playbackStatus.value =
            PlaybackStatus(
                phase =
                    when (player.playbackState) {
                        Player.STATE_BUFFERING -> PlaybackPhase.Buffering
                        Player.STATE_READY -> PlaybackPhase.Ready
                        Player.STATE_ENDED -> PlaybackPhase.Ended
                        else -> PlaybackPhase.Idle
                    },
                currentIndex = _queue.value.currentIndex,
                expectedToPlay = expectedToPlay || player.playWhenReady,
                errorCategory = lastError?.errorCodeName,
                errorMessage = lastError?.localizedMessage ?: suppressionMessage,
            )
    }

    /** Saves regularly while playing, in case the system closes the app without notice. */
    private fun startPositionSaving() {
        positionSaveJob?.cancel()
        positionSaveJob =
            scope.launch {
                while (isActive) {
                    delay(POSITION_SAVE_INTERVAL_MS)
                    persist()
                }
            }
    }

    private fun savePositionAndStop() {
        positionSaveJob?.cancel()
        positionSaveJob = null
        persist()
    }

    private fun persist() {
        // Neither a released player (position 0) nor a queue not restored yet may overwrite the saved one.
        // Clearing goes through stopAndClear.
        if (isReleased || _queue.value.items.isEmpty()) return
        scope.launch {
            queueStore.save(
                _queue.value.copy(
                    currentPositionMs = player.currentPosition.coerceAtLeast(0L),
                    playbackMode = _playbackMode.value,
                ),
            )
        }
    }
}

private const val RADIO_PREFERENCES = "tuneflow_radio"
private const val RADIO_LAUNCH_VOLUME_PERCENT = 75
private const val WAKE_UP_STEPS = 30
private const val PREBUFFER_KEY = "prebuffer_seconds"
private const val CROSSFADE_POLL_MS = 250L
private const val CROSSFADE_STEP_MS = 100L
private const val CROSSFADE_MAX_SHARE = 3
private const val CROSSFADE_MIN_REMAINING_MS = 1_000L

@androidx.annotation.OptIn(markerClass = [UnstableApi::class])
internal fun QueueItem.toMediaItem(): MediaItem {
    val builder =
        MediaItem.Builder()
            .setUri(streamUrl)
            .setMediaId(id)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setArtist(artist)
                    .setAlbumTitle(album)
                    // Shown on the lock screen; the covers of the music library need a signed address.
                    .apply { if (isLive) artUrl?.let { setArtworkUri(Uri.parse(it)) } }
                    .build(),
            )
    resolvedStreamMimeType()?.let(builder::setMimeType)
    if (!isLive) cacheKeyFor(streamUrl)?.let(builder::setCustomCacheKey)
    return builder.build()
}

internal fun QueueItem.resolvedStreamMimeType(): String? =
    streamMimeType?.trim()?.lowercase()?.takeIf { it.isNotBlank() }
        ?: when (streamFormatLabel.uppercase()) {
            "FLAC" -> FLAC_AUDIO_MIME_TYPE
            "MP3" -> MPEG_AUDIO_MIME_TYPE
            else -> null
        }

/** A radio that ends is the same one to hear again, never the next station. */
internal fun repeatModeFor(
    mode: PlaybackMode,
    live: Boolean = false,
): Int =
    when {
        live -> Player.REPEAT_MODE_ONE
        mode == PlaybackMode.Loop -> Player.REPEAT_MODE_ALL
        else -> Player.REPEAT_MODE_OFF
    }

internal fun shouldPersistOnPositionDiscontinuity(reason: Int): Boolean {
    return reason == Player.DISCONTINUITY_REASON_SEEK
}

internal fun QueueItem.audioFallback(expectedToPlay: Boolean): QueueItem? {
    if (!expectedToPlay || fallbackStreamUrl.isNullOrBlank() || streamUrl == fallbackStreamUrl) return null
    return copy(
        streamUrl = fallbackStreamUrl,
        fallbackStreamUrl = null,
        streamFormatLabel = "MP3",
        streamBitrateLabel = "Max",
        streamMimeType = MPEG_AUDIO_MIME_TYPE,
    )
}
