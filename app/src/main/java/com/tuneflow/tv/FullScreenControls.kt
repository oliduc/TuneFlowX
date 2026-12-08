package com.tuneflow.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.tuneflow.core.design.TuneFlowSpacing
import com.tuneflow.core.design.fingerTarget
import com.tuneflow.core.design.focusOutline
import com.tuneflow.core.design.tr
import com.tuneflow.core.player.TvPlayerManager
import com.tuneflow.feature.video.R as VideoR

/** The buttons of the full screen playback view, from left to right. */
internal enum class FullScreenControl {
    Previous,
    PlayPause,
    Next,
    ;

    /** The neighbouring button, staying on the last one at either end. */
    fun moved(step: Int): FullScreenControl = entries[(ordinal + step).coerceIn(0, entries.lastIndex)]
}

internal data class FullScreenControlsState(
    val selected: FullScreenControl,
    val isPlaying: Boolean,
    val onControl: (FullScreenControl) -> Unit,
    val onDismiss: () -> Unit,
)

internal val LocalFullScreenControls = staticCompositionLocalOf<FullScreenControlsState?> { null }

internal fun performFullScreenControl(
    control: FullScreenControl,
    player: TvPlayerManager,
) {
    when (control) {
        FullScreenControl.Previous -> player.previous()
        FullScreenControl.PlayPause -> if (player.isPlaying.value) player.pause() else player.play()
        FullScreenControl.Next -> player.next()
    }
}

/**
 * The remote control moves the highlight itself (see MainActivity), so these buttons never take the
 * focus away from the screen behind. They also answer to touch.
 */
@Composable
internal fun FullScreenControlsRow(modifier: Modifier = Modifier) {
    val state = LocalFullScreenControls.current ?: return
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FullScreenControl.entries.forEach { control ->
            val highlighted = control == state.selected
            Box(
                modifier =
                    Modifier
                        .fingerTarget()
                        .size(60.dp)
                        .clip(CircleShape)
                        .background(
                            if (highlighted) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.14f),
                        )
                        .focusOutline(highlighted, CircleShape, restingColor = Color.White.copy(alpha = 0.30f))
                        .semantics { selected = highlighted }
                        .clickable(role = Role.Button) { state.onControl(control) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(control.icon(state.isPlaying)),
                    contentDescription = control.label(state.isPlaying),
                    modifier = Modifier.size(30.dp),
                    tint = if (highlighted) MaterialTheme.colorScheme.onPrimary else Color.White,
                )
            }
        }
    }
}

private fun FullScreenControl.icon(isPlaying: Boolean): Int =
    when (this) {
        FullScreenControl.Previous -> VideoR.drawable.smarttube_ic_skip_previous
        FullScreenControl.PlayPause ->
            if (isPlaying) VideoR.drawable.smarttube_ic_pause else VideoR.drawable.smarttube_ic_play
        FullScreenControl.Next -> VideoR.drawable.smarttube_ic_skip_next
    }

private fun FullScreenControl.label(isPlaying: Boolean): String =
    when (this) {
        FullScreenControl.Previous -> tr("Previous track")
        FullScreenControl.PlayPause -> if (isPlaying) tr("Pause") else tr("Play")
        FullScreenControl.Next -> tr("Next track")
    }
