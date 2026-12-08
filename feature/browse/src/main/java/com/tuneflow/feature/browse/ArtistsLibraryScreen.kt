package com.tuneflow.feature.browse

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tuneflow.core.design.LocalCompactScreen
import com.tuneflow.core.design.TuneFlowActionSurface
import com.tuneflow.core.design.TuneFlowArtwork
import com.tuneflow.core.design.TuneFlowIcons
import com.tuneflow.core.design.TuneFlowShapes
import com.tuneflow.core.design.TuneFlowSpacing
import com.tuneflow.core.design.tr
import com.tuneflow.core.design.trCount
import com.tuneflow.core.network.ArtistSummary
import com.tuneflow.core.network.TrackSummary
import kotlinx.coroutines.launch

/**
 * The artists of the library, each with a picture and the number of its albums.
 * Choosing an artist plays all of their songs; the round button on the picture shuffles them.
 * Sorted by number of albums, choosing an artist opens their page, to pick an album or shuffle.
 */
@Composable
fun ArtistsLibraryScreen(
    viewModel: HomeCategoryViewModel,
    onPlayTracks: (List<TrackSummary>, Int) -> Unit,
    onShuffleTracks: (List<TrackSummary>) -> Unit,
    onOpenArtist: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.load(HomeCategoryKind.Artists) }
    var sort by rememberSaveable { mutableStateOf(ArtistSort.NameAscending) }
    val artists = if (state.category == HomeCategoryKind.Artists) state.artists else emptyList()
    val sorted = remember(artists, sort) { sortArtists(artists, sort) }
    val gridState = rememberLazyGridState()
    val scope = rememberCoroutineScope()
    val opensPage = sort == ArtistSort.AlbumsDescending || sort == ArtistSort.AlbumsAscending
    when {
        artists.isNotEmpty() ->
            Column(modifier = modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xs)) {
                ArtistSortRow(sort) {
                    sort = it
                    scope.launch { gridState.scrollToItem(0) }
                }
                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Adaptive(minSize = artistsTileSize()),
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.s),
                    verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.s),
                    // Room for a focused tile to grow without being cut.
                    contentPadding =
                        PaddingValues(
                            start = TuneFlowSpacing.xs,
                            top = TuneFlowSpacing.xs,
                            end = TuneFlowSpacing.xs,
                            bottom = 32.dp,
                        ),
                ) {
                    items(sorted, key = { it.id }) { artist ->
                        ArtistLibraryTile(
                            artist = artist,
                            isCollecting = state.collectingArtistId == artist.id,
                            failed = state.failedArtistId == artist.id,
                            busy = state.collectingArtistId != null,
                            onPlay =
                                if (opensPage) {
                                    { onOpenArtist(artist.id) }
                                } else {
                                    { viewModel.collectArtistTracks(artist.id) { onPlayTracks(it, 0) } }
                                },
                            onShuffle = { viewModel.collectArtistTracks(artist.id, onShuffleTracks) },
                        )
                    }
                }
            }
        state.isLoading || state.category != HomeCategoryKind.Artists ->
            Text(
                text = tr("Loading…"),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = modifier.padding(TuneFlowSpacing.xs),
            )
        else ->
            Text(
                text = state.error ?: tr("No artists found."),
                style = MaterialTheme.typography.bodyLarge,
                color = if (state.error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = modifier.padding(TuneFlowSpacing.xs),
            )
    }
}

/** The choice of the order, a row of buttons that slides under the finger. */
@Composable
private fun ArtistSortRow(
    current: ArtistSort,
    onSelect: (ArtistSort) -> Unit,
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xs),
        contentPadding = PaddingValues(horizontal = TuneFlowSpacing.xs),
    ) {
        items(ArtistSort.entries) { option ->
            TuneFlowActionSurface(
                onClick = { onSelect(option) },
                selected = option == current,
                modifier = Modifier.semantics { role = Role.RadioButton },
            ) {
                Text(
                    text = tr(option.label),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun artistsTileSize(): Dp = if (LocalCompactScreen.current) 150.dp else 190.dp

@Composable
private fun ArtistLibraryTile(
    artist: ArtistSummary,
    isCollecting: Boolean,
    failed: Boolean,
    busy: Boolean,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
) {
    val albumCount = trCount(artist.albumCount, "{0} album", "{0} albums")
    Column(verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xs)) {
        Box {
            FocusScaleCard(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .semantics(mergeDescendants = true) {
                            role = Role.Button
                            contentDescription = tr("Artist: {0}, {1}", artist.name, albumCount)
                        },
                onClick = { if (!busy) onPlay() },
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xs),
                ) {
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f)
                                .clip(TuneFlowShapes.card)
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.82f)),
                    ) {
                        TuneFlowArtwork(
                            model = artist.artUrl,
                            contentDescription = null,
                            width = 190.dp,
                            height = 190.dp,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                            placeholderText = artist.name,
                        )
                        Text(
                            text = albumCount,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier =
                                Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(TuneFlowSpacing.xs)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.88f))
                                    .padding(horizontal = TuneFlowSpacing.xs, vertical = 3.dp),
                        )
                    }
                    Text(
                        text = artist.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            ArtistShuffleChip(
                artistName = artist.name,
                loading = isCollecting,
                onClick = { if (!busy) onShuffle() },
                modifier = Modifier.align(Alignment.TopStart).padding(TuneFlowSpacing.s),
            )
        }
        if (failed) {
            Text(
                text = tr("Could not load all of this artist's songs."),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

/** A small round button over the picture: shuffles all the songs of the artist. */
@Composable
private fun ArtistShuffleChip(
    artistName: String,
    loading: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TuneFlowActionSurface(
        onClick = onClick,
        shape = TuneFlowShapes.iconButton,
        contentPadding = PaddingValues(0.dp),
        modifier =
            modifier.size(44.dp).semantics {
                role = Role.Button
                contentDescription = tr("Shuffle") + " " + artistName
            },
    ) {
        if (loading) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
        } else {
            Icon(
                imageVector = TuneFlowIcons.Shuffle,
                contentDescription = null,
                modifier = Modifier.size(22.dp),
                tint = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
