package com.tuneflow.tv

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import com.tuneflow.core.design.TuneFlowShapes
import com.tuneflow.core.design.TuneFlowSpacing
import com.tuneflow.core.design.tr
import com.tuneflow.core.network.PlaybackPreferencesStore
import kotlinx.coroutines.launch

/** Chooses whether the music goes on after leaving the application; applied at once. */
@Composable
internal fun BackgroundPlaybackSection(onFocus: () -> Unit) {
    val context = LocalContext.current
    val preferences = remember { PlaybackPreferencesStore(context.applicationContext) }
    val current by preferences.keepPlayingInBackgroundFlow.collectAsStateWithLifecycle(initialValue = false)
    val scope = rememberCoroutineScope()

    Text(
        text = tr("Keep playing in the background"),
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
    )
    Text(
        text = tr("To stop, quit with Back or swipe the app away from the recent apps."),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Row(horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xs)) {
        listOf(false, true).forEach { option ->
            val isSelected = option == current
            val label = if (option) tr("On") else tr("Off")
            val description = "${tr("Keep playing in the background")} : $label"
            TuneFlowActionSurface(
                onClick = { scope.launch { preferences.setKeepPlayingInBackground(option) } },
                selected = isSelected,
                shape = TuneFlowShapes.row,
                contentPadding = PaddingValues(horizontal = TuneFlowSpacing.m, vertical = TuneFlowSpacing.xs),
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
