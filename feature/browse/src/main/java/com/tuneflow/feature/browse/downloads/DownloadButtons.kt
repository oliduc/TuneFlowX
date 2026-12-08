@file:Suppress("MatchingDeclarationName")

package com.tuneflow.feature.browse.downloads

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tuneflow.core.design.TuneFlowActionSurface
import com.tuneflow.core.design.TuneFlowIcons
import com.tuneflow.core.design.TuneFlowSpacing
import com.tuneflow.core.design.tr
import com.tuneflow.core.network.SessionData
import com.tuneflow.core.network.TrackSummary

/** The downloads and the account they are made for. */
data class DownloadContext(
    val downloads: Downloads,
    val session: SessionData,
)

/** Absent where nothing is downloaded, as on a television: the buttons are then not shown. */
val LocalDownloads = staticCompositionLocalOf<DownloadContext?> { null }

/** Beside a track: downloads it, cancels what is waiting, tries again what failed. */
@Composable
@Suppress("CyclomaticComplexMethod")
internal fun TrackDownloadButton(
    track: TrackSummary,
    order: Int,
    modifier: Modifier = Modifier,
) {
    val context = LocalDownloads.current ?: return
    val entries by context.downloads.index.entries.collectAsStateWithLifecycle()
    val key = downloadKey(downloadAccount(context.session), track.id)
    val state = entries.firstOrNull { it.key == key }?.state
    val description =
        when (state) {
            null -> tr("Download {0}", track.title)
            DownloadState.Queued, DownloadState.Downloading -> tr("Cancel the download of {0}", track.title)
            DownloadState.Done -> tr("{0} is downloaded", track.title)
            DownloadState.Failed -> tr("Try again to download {0}", track.title)
        }
    TuneFlowActionSurface(
        onClick = {
            when (state) {
                null -> context.downloads.download(context.session, listOf(track), order)
                DownloadState.Queued, DownloadState.Downloading -> context.downloads.remove(setOf(key))
                // Removed from the page of the downloads only, so that a stray tap loses nothing.
                DownloadState.Done -> Unit
                DownloadState.Failed -> context.downloads.retry(key)
            }
        },
        modifier =
            modifier.size(48.dp).semantics {
                role = Role.Button
                contentDescription = description
            },
        selected = state == DownloadState.Done,
        contentPadding = PaddingValues(0.dp),
        contentAlignment = Alignment.Center,
    ) {
        val tint =
            if (state == DownloadState.Done) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurface
            }
        when (state) {
            DownloadState.Queued, DownloadState.Downloading ->
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = tint)
            else ->
                Icon(
                    imageVector =
                        when (state) {
                            DownloadState.Done -> TuneFlowIcons.Check
                            DownloadState.Failed -> TuneFlowIcons.Refresh
                            else -> TuneFlowIcons.Download
                        },
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                    tint = tint,
                )
        }
    }
}

/** On the page of an album: downloads all its tracks and tells how far it is. */
@Composable
@Suppress("CyclomaticComplexMethod")
internal fun AlbumDownloadButton(tracks: List<TrackSummary>) {
    val context = LocalDownloads.current ?: return
    val entries by context.downloads.index.entries.collectAsStateWithLifecycle()
    val account = downloadAccount(context.session)
    val keys = tracks.map { downloadKey(account, it.id) }.toSet()
    val known = entries.filter { it.key in keys }
    val done = known.count { it.state == DownloadState.Done }
    val waiting = known.any { it.state == DownloadState.Queued || it.state == DownloadState.Downloading }
    val label =
        when {
            tracks.isNotEmpty() && done == keys.size -> "✓ " + tr("Downloaded")
            waiting -> "… " + tr("{0} of {1}", done, keys.size)
            known.any { it.state == DownloadState.Failed } -> "! " + tr("Try again")
            else -> "↓ " + tr("Download")
        }
    TuneFlowActionSurface(
        onClick = { context.downloads.download(context.session, tracks) },
        modifier = Modifier.semantics { role = Role.Button },
        contentPadding = PaddingValues(horizontal = TuneFlowSpacing.m, vertical = TuneFlowSpacing.m),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
    }
}
