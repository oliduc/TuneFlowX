package com.tuneflow.tv

import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.tuneflow.core.network.COMPRESSED_DOWNLOAD_KBPS
import com.tuneflow.core.player.PlaybackCache
import com.tuneflow.feature.browse.downloads.Downloads

/** The quality of the downloads and the network they may use; applied at once. */
@Composable
internal fun DownloadSettingsSection(
    downloads: Downloads,
    onFocus: () -> Unit,
) {
    val compressed by downloads.compressed.collectAsStateWithLifecycle()
    val wifiOnly by downloads.wifiOnly.collectAsStateWithLifecycle()

    PlaybackCacheRow()
    ChoiceRow(
        title = tr("Download quality"),
        explanation = tr("Applies to the next downloads."),
        options = listOf(false to tr("Original"), true to "MP3 $COMPRESSED_DOWNLOAD_KBPS"),
        current = compressed,
        onSelect = downloads::setCompressed,
        onFocus = onFocus,
    )
    val keepFavorites by downloads.keepFavorites.collectAsStateWithLifecycle()
    ChoiceRow(
        title = tr("Keep my favourites downloaded"),
        explanation = tr("Starred tracks are downloaded by themselves, and removed when the star is."),
        options = listOf(false to tr("Off"), true to tr("On")),
        current = keepFavorites,
        onSelect = downloads::setKeepFavorites,
        onFocus = onFocus,
    )
    ChoiceRow(
        title = tr("Download on Wi-Fi only"),
        explanation = null,
        options = listOf(false to tr("Off"), true to tr("On")),
        current = wifiOnly,
        onSelect = downloads::setWifiOnly,
        onFocus = onFocus,
    )
}

/** What has been played is kept on the device up to a limit; this empties it. */
@Composable
private fun PlaybackCacheRow() {
    val context = LocalContext.current
    var used by remember { mutableLongStateOf(PlaybackCache.usedBytes(context)) }
    Text(
        text = tr("Playback cache"),
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
    )
    Text(
        text = tr("Music already played is kept, up to 500 MB, and plays again without the server."),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    TuneFlowActionSurface(
        onClick = {
            PlaybackCache.clear(context)
            used = PlaybackCache.usedBytes(context)
        },
        shape = TuneFlowShapes.row,
        contentPadding = PaddingValues(horizontal = TuneFlowSpacing.m, vertical = TuneFlowSpacing.xs),
        modifier = Modifier.semantics { role = Role.Button },
    ) {
        Text(
            text = tr("Clear the cache ({0})", Formatter.formatShortFileSize(context, used)),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun ChoiceRow(
    title: String,
    explanation: String?,
    options: List<Pair<Boolean, String>>,
    current: Boolean,
    onSelect: (Boolean) -> Unit,
    onFocus: () -> Unit,
) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
    )
    if (explanation != null) {
        Text(
            text = explanation,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    Row(horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xs)) {
        options.forEach { (value, label) ->
            val isSelected = value == current
            TuneFlowActionSurface(
                onClick = { if (!isSelected) onSelect(value) },
                selected = isSelected,
                shape = TuneFlowShapes.row,
                contentPadding = PaddingValues(horizontal = TuneFlowSpacing.m, vertical = TuneFlowSpacing.xs),
                onFocusedChange = { if (it) onFocus() },
                modifier =
                    Modifier.semantics(mergeDescendants = true) {
                        role = Role.RadioButton
                        selected = isSelected
                        contentDescription = "$title : $label"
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
