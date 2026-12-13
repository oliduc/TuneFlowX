package com.tuneflow.core.network

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.playbackPreferencesDataStore by preferencesDataStore(name = "tuneflow_playback_preferences")

class PlaybackPreferencesStore(private val context: Context) {
    private object Keys {
        val preferDirectWithFallback = booleanPreferencesKey("prefer_direct_with_fallback")
        val keepPlayingInBackground = booleanPreferencesKey("keep_playing_in_background")
        val crossfadeSeconds = intPreferencesKey("crossfade_seconds")
    }

    val preferDirectWithFallbackFlow: Flow<Boolean> =
        context.playbackPreferencesDataStore.data.map { preferences ->
            // Default false = always use MP3 max bitrate.
            // Users can opt into FLAC-first + fallback from the account menu.
            preferences[Keys.preferDirectWithFallback] ?: false
        }

    /** Off by default: leaving the application closes it. Only offered on phones. */
    val keepPlayingInBackgroundFlow: Flow<Boolean> =
        context.playbackPreferencesDataStore.data.map { preferences ->
            preferences[Keys.keepPlayingInBackground] ?: false
        }

    suspend fun setKeepPlayingInBackground(enabled: Boolean) {
        context.playbackPreferencesDataStore.edit { preferences ->
            preferences[Keys.keepPlayingInBackground] = enabled
        }
    }

    /** Seconds during which one song fades into the next; 0, the default, means no transition. */
    val crossfadeSecondsFlow: Flow<Int> =
        context.playbackPreferencesDataStore.data.map { preferences ->
            preferences[Keys.crossfadeSeconds] ?: 0
        }

    suspend fun setCrossfadeSeconds(seconds: Int) {
        context.playbackPreferencesDataStore.edit { preferences ->
            preferences[Keys.crossfadeSeconds] = seconds
        }
    }

    suspend fun setPreferDirectWithFallback(enabled: Boolean) {
        context.playbackPreferencesDataStore.edit { preferences ->
            preferences[Keys.preferDirectWithFallback] = enabled
        }
    }
}
