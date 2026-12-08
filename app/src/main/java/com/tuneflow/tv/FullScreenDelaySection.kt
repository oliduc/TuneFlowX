package com.tuneflow.tv

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tuneflow.core.design.TuneFlowActionSurface
import com.tuneflow.core.design.TuneFlowShapes
import com.tuneflow.core.design.TuneFlowSpacing
import com.tuneflow.core.design.tr
import com.tuneflow.core.network.AccessibilityPreferencesStore
import com.tuneflow.core.network.FullScreenDelay
import kotlinx.coroutines.launch

/** Chooses when the playback view takes the whole screen; applied at once. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FullScreenDelaySection(onFocus: () -> Unit) {
    val context = LocalContext.current
    val preferences = remember { AccessibilityPreferencesStore(context.applicationContext) }
    val current by preferences.fullScreenDelayFlow.collectAsStateWithLifecycle(initialValue = FullScreenDelay.OneMinute)
    val scope = rememberCoroutineScope()

    Text(
        text = tr("Automatic full screen during playback"),
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
    )
    // Wraps on a narrow screen instead of squeezing the last choice.
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xs),
        verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xs),
    ) {
        FullScreenDelay.entries.forEach { option ->
            val isSelected = option == current
            val label = tr(option.label)
            TuneFlowActionSurface(
                onClick = { scope.launch { preferences.setFullScreenDelay(option) } },
                selected = isSelected,
                shape = TuneFlowShapes.row,
                contentPadding = PaddingValues(horizontal = TuneFlowSpacing.m, vertical = TuneFlowSpacing.xs),
                onFocusedChange = { if (it) onFocus() },
                modifier =
                    Modifier.semantics(mergeDescendants = true) {
                        role = Role.RadioButton
                        selected = isSelected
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

private val FullScreenDelay.label: String
    get() =
        when (this) {
            FullScreenDelay.QuarterMinute -> "15 seconds"
            FullScreenDelay.HalfMinute -> "30 seconds"
            FullScreenDelay.OneMinute -> "1 minute"
        }
