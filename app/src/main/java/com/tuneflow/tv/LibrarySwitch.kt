package com.tuneflow.tv

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tuneflow.core.design.TuneFlowActionSurface
import com.tuneflow.core.design.TuneFlowSpacing
import com.tuneflow.core.design.compactOr
import com.tuneflow.core.design.tr
import com.tuneflow.feature.browse.downloads.LocalDownloads

/** A page of the library: the choice between its views, above the view shown. */
@Composable
internal fun LibraryPage(
    selected: LibraryTab,
    onSelect: (LibraryTab) -> Unit,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(compactOr(6.dp, 10.dp)),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xs)) {
            val canDownload = LocalDownloads.current != null
            LibraryTab.entries.filter { canDownload || it != LibraryTab.Downloads }.forEach { tab ->
                val label =
                    tr(
                        when (tab) {
                            LibraryTab.Albums -> "Albums"
                            LibraryTab.Artists -> "Artists"
                            LibraryTab.Playlists -> "Playlists"
                            LibraryTab.Downloads -> "Downloads"
                        },
                    )
                val isSelected = tab == selected
                TuneFlowActionSurface(
                    onClick = { if (!isSelected) onSelect(tab) },
                    modifier =
                        Modifier.semantics {
                            role = Role.Tab
                            this.selected = isSelected
                            contentDescription =
                                tr("{0} view. ", label) + if (isSelected) tr("Selected.") else ""
                        },
                    selected = isSelected,
                    contentPadding = PaddingValues(horizontal = compactOr(14.dp, 22.dp), vertical = compactOr(8.dp, 10.dp)),
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) { content() }
    }
}
