@file:Suppress("MatchingDeclarationName")

package com.tuneflow.feature.browse.downloads

import android.net.Uri
import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tuneflow.core.design.TuneFlowActionSurface
import com.tuneflow.core.design.TuneFlowArtwork
import com.tuneflow.core.design.TuneFlowIcons
import com.tuneflow.core.design.TuneFlowShapes
import com.tuneflow.core.design.TuneFlowSpacing
import com.tuneflow.core.design.tr
import com.tuneflow.core.design.trCount
import com.tuneflow.core.network.TrackSummary
import com.tuneflow.feature.browse.formatTrackDuration

/** The downloaded tracks of an album, in the order of the album. */
internal data class DownloadedAlbum(
    val id: String,
    val title: String,
    val artist: String,
    val entries: List<DownloadEntry>,
)

internal fun downloadedAlbums(
    entries: List<DownloadEntry>,
    account: String,
): List<DownloadedAlbum> =
    entries
        .filter { it.account == account }
        .groupBy { it.albumId ?: it.album }
        .map { (id, tracks) ->
            val artists = tracks.map { it.artist }.distinct()
            DownloadedAlbum(
                id = id,
                title = tracks.first().album,
                artist = artists.singleOrNull().orEmpty(),
                entries = tracks.sortedBy { it.order },
            )
        }
        .sortedBy { it.title.lowercase() }

private fun DownloadEntry.toTrack(cover: String?): TrackSummary =
    TrackSummary(
        id = trackId,
        title = title,
        artist = artist,
        album = album,
        durationSec = durationSec,
        coverArtId = coverArtId,
        artUrl = cover,
        contentType = contentType,
        suffix = suffix,
        isFavorite = isFavorite,
        albumId = albumId,
        artistId = artistId,
    )

/** What is kept on the device; it opens and plays without the server. */
@Composable
@Suppress("CyclomaticComplexMethod", "ReturnCount")
fun DownloadsScreen(
    onPlayTracks: (tracks: List<TrackSummary>, index: Int) -> Unit,
    onShuffleTracks: (tracks: List<TrackSummary>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalDownloads.current ?: return
    val downloads = context.downloads
    val entries by downloads.index.entries.collectAsStateWithLifecycle()
    val wifiOnly by downloads.wifiOnly.collectAsStateWithLifecycle()
    val account = downloadAccount(context.session)
    val albums = remember(entries, account) { downloadedAlbums(entries, account) }
    val all = albums.flatMap { it.entries }

    fun cover(entry: DownloadEntry): String? = downloads.index.coverFile(entry)?.takeIf { it.isFile }?.let { Uri.fromFile(it).toString() }

    /** Plays the tracks of the album that have arrived, from the one chosen. */
    fun play(
        album: DownloadedAlbum,
        from: DownloadEntry?,
    ) {
        val ready = album.entries.filter { it.state == DownloadState.Done }
        if (ready.isEmpty()) return
        val index = ready.indexOfFirst { it.key == from?.key }.coerceAtLeast(0)
        onPlayTracks(ready.map { it.toTrack(cover(it)) }, index)
    }

    /** Shuffles the tracks of [from] that have arrived. */
    fun shuffle(from: List<DownloadEntry>) {
        val ready = from.filter { it.state == DownloadState.Done }
        if (ready.isNotEmpty()) onShuffleTracks(ready.map { it.toTrack(cover(it)) })
    }

    if (all.isEmpty()) {
        Text(
            text = tr("Nothing downloaded yet. Tap ↓ beside a track or on an album."),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = modifier.padding(top = TuneFlowSpacing.s),
        )
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xs),
        contentPadding = PaddingValues(bottom = 32.dp),
    ) {
        item(key = "summary") {
            val size = Formatter.formatShortFileSize(LocalContext.current, all.sumOf { it.sizeBytes })
            Column(verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xs)) {
                Text(
                    text = trCount(all.size, "{0} track", "{0} tracks") + " • " + size,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (all.any { it.state == DownloadState.Queued }) {
                    Text(
                        text =
                            if (wifiOnly) {
                                tr("Waiting tracks are downloaded on Wi-Fi.")
                            } else {
                                tr("Waiting tracks are downloaded when the network allows.")
                            },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xs)) {
                    if (all.any { it.state == DownloadState.Done }) {
                        ShuffleButton(label = tr("Shuffle all"), onClick = { shuffle(all) })
                    }
                    RemoveButton(label = tr("Remove all"), description = tr("Remove all downloads")) {
                        downloads.remove(all.map { it.key }.toSet())
                    }
                }
            }
        }
        albums.forEach { album ->
            item(key = "album ${album.id}") {
                AlbumHeader(
                    album = album,
                    cover = cover(album.entries.first()),
                    onPlay = { play(album, null) },
                    onShuffle = { shuffle(album.entries) },
                    onRemove = { downloads.remove(album.entries.map { it.key }.toSet()) },
                )
            }
            items(album.entries, key = { it.key }) { entry ->
                DownloadedTrackRow(
                    entry = entry,
                    onClick = {
                        if (entry.state == DownloadState.Failed) downloads.retry(entry.key) else play(album, entry)
                    },
                    onRemove = { downloads.remove(setOf(entry.key)) },
                )
            }
        }
    }
}

@Composable
private fun AlbumHeader(
    album: DownloadedAlbum,
    cover: String?,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    onRemove: () -> Unit,
) {
    val size = Formatter.formatShortFileSize(LocalContext.current, album.entries.sumOf { it.sizeBytes })
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = TuneFlowSpacing.xs),
        verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xs),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.s),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TuneFlowArtwork(
                model = cover,
                contentDescription = null,
                width = 64.dp,
                height = 64.dp,
                modifier = Modifier.size(64.dp).clip(TuneFlowShapes.artwork),
                placeholderText = album.title,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = album.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = listOf(album.artist, size).filter { it.isNotEmpty() }.joinToString(" • "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xs)) {
            if (album.entries.any { it.state == DownloadState.Done }) {
                TuneFlowActionSurface(
                    onClick = onPlay,
                    accent = true,
                    modifier = Modifier.semantics { role = Role.Button },
                    contentPadding = PaddingValues(horizontal = TuneFlowSpacing.m, vertical = TuneFlowSpacing.s),
                ) {
                    Text(
                        text = "▶ " + tr("Play"),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                }
                ShuffleButton(label = tr("Shuffle"), onClick = onShuffle)
            }
            RemoveButton(label = tr("Remove"), description = tr("Remove {0}", album.title), onRemove = onRemove)
        }
    }
}

@Composable
private fun DownloadedTrackRow(
    entry: DownloadEntry,
    onClick: () -> Unit,
    onRemove: () -> Unit,
) {
    val status =
        when (entry.state) {
            DownloadState.Queued -> tr("Waiting")
            DownloadState.Downloading -> tr("Downloading…")
            DownloadState.Failed -> tr("Failed. Tap to try again.")
            DownloadState.Done -> entry.artist
        }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TuneFlowActionSurface(
            onClick = onClick,
            modifier =
                Modifier
                    .weight(1f)
                    .heightIn(min = 56.dp)
                    .semantics(mergeDescendants = true) { role = Role.Button },
            shape = TuneFlowShapes.row,
            contentPadding = PaddingValues(horizontal = TuneFlowSpacing.s, vertical = TuneFlowSpacing.xs),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.s),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = entry.title,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = status,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = formatTrackDuration(entry.durationSec),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        TuneFlowActionSurface(
            onClick = onRemove,
            modifier =
                Modifier.size(48.dp).semantics {
                    role = Role.Button
                    contentDescription = tr("Remove {0}", entry.title)
                },
            contentPadding = PaddingValues(0.dp),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = TuneFlowIcons.Close,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun ShuffleButton(
    label: String,
    onClick: () -> Unit,
) {
    TuneFlowActionSurface(
        onClick = onClick,
        modifier = Modifier.semantics { role = Role.Button },
        contentPadding = PaddingValues(horizontal = TuneFlowSpacing.m, vertical = TuneFlowSpacing.s),
    ) {
        Text(
            text = "⤮ $label",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

/** Removing several tracks takes a second tap. */
@Composable
private fun RemoveButton(
    label: String,
    description: String,
    onRemove: () -> Unit,
) {
    var asked by remember { mutableStateOf(false) }
    val shown = if (asked) tr("Tap again to confirm") else label
    TuneFlowActionSurface(
        onClick = { if (asked) onRemove() else asked = true },
        selected = asked,
        modifier =
            Modifier.semantics {
                role = Role.Button
                contentDescription = if (asked) shown else description
            },
        contentPadding = PaddingValues(horizontal = TuneFlowSpacing.m, vertical = TuneFlowSpacing.s),
    ) {
        Text(
            text = shown,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
