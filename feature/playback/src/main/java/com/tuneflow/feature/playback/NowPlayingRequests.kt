package com.tuneflow.feature.playback

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Asks the "Now playing" screen to show the list of upcoming songs, even when the screen is not
 * open yet: the request waits until the screen takes it.
 */
object NowPlayingRequests {
    private val _showTrackList = MutableStateFlow(false)
    val showTrackList: StateFlow<Boolean> = _showTrackList.asStateFlow()

    fun requestTrackList() {
        _showTrackList.value = true
    }

    internal fun consumeTrackList() {
        _showTrackList.value = false
    }
}
