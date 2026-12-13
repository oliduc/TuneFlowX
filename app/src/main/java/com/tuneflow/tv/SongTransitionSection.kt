package com.tuneflow.tv

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tuneflow.core.design.TuneFlowActionSurface
import com.tuneflow.core.design.TuneFlowButtonPadding
import com.tuneflow.core.design.TuneFlowSpacing
import com.tuneflow.core.design.tr
import com.tuneflow.core.network.PlaybackPreferencesStore
import kotlinx.coroutines.launch

/** The lengths offered for the fade between two songs, in seconds; 0 means no transition. */
private val TRANSITION_CHOICES = listOf(0, 10, 20)

/** Chooses how one song fades into the next; applied at once. */
@Composable
internal fun SongTransitionSection(onFocus: () -> Unit) {
    val context = LocalContext.current
    val preferences = remember { PlaybackPreferencesStore(context.applicationContext) }
    val current by preferences.crossfadeSecondsFlow.collectAsStateWithLifecycle(initialValue = 0)
    val scope = rememberCoroutineScope()

    Text(
        text = tr("Transition between songs"),
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
    )
    Text(
        text = tr("The end of a song fades out while the next one fades in."),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Row(horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xs)) {
        TRANSITION_CHOICES.forEach { seconds ->
            val isSelected = seconds == current
            val label = if (seconds == 0) tr("No transition") else tr("{0} seconds", seconds)
            val description = "${tr("Transition between songs")} : $label"
            TuneFlowActionSurface(
                onClick = { scope.launch { preferences.setCrossfadeSeconds(seconds) } },
                selected = isSelected,
                shape = CircleShape,
                contentPadding = TuneFlowButtonPadding.compact,
                onFocusedChange = { if (it) onFocus() },
                modifier =
                    Modifier.semantics(mergeDescendants = true) {
                        role = Role.RadioButton
                        selected = isSelected
                        contentDescription = description
                    },
            ) {
                Text(
                    text = if (isSelected) "✓ $label" else label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}
