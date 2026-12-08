package com.tuneflow.feature.playback

import androidx.compose.runtime.staticCompositionLocalOf

/** Opens the sleep timer and alarm of the music. Null where there are none. */
val LocalComfortRequest = staticCompositionLocalOf<(() -> Unit)?> { null }

/** Shows the full screen playback view at once. Null where there is no such view. */
val LocalFullScreenRequest = staticCompositionLocalOf<(() -> Unit)?> { null }
