package com.tuneflow.tv

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.tuneflow.core.design.compactOr
import com.tuneflow.core.design.fingerTarget
import com.tuneflow.core.design.focusRing
import com.tuneflow.core.design.tr
import com.tuneflow.feature.browse.downloads.LocalDownloads

/** A page of the library: the choice between its views, above the view shown. */
@OptIn(ExperimentalMaterial3Api::class)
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
        val canDownload = LocalDownloads.current != null
        val tabs = LibraryTab.entries.filter { canDownload || it != LibraryTab.Downloads }
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            tabs.forEachIndexed { index, tab ->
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
                val shape = SegmentedButtonDefaults.itemShape(index, tabs.size)
                SegmentedButton(
                    selected = isSelected,
                    onClick = { if (!isSelected) onSelect(tab) },
                    shape = shape,
                    contentPadding = PaddingValues(horizontal = 4.dp),
                    modifier =
                        Modifier
                            .fingerTarget()
                            .focusRing(shape)
                            .semantics {
                                contentDescription =
                                    tr("{0} view. ", label) + if (isSelected) tr("Selected.") else ""
                            },
                ) {
                    Text(text = label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                }
            }
        }
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) { content() }
    }
}
