@file:Suppress("TooManyFunctions")

package com.tuneflow.feature.browse

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tuneflow.core.design.CurrentlyPlayingIndicator
import com.tuneflow.core.design.HorizontalFocusDirection
import com.tuneflow.core.design.InitialFocusEffect
import com.tuneflow.core.design.LocalCompactScreen
import com.tuneflow.core.design.LocalPortraitScreen
import com.tuneflow.core.design.LocalTuneFlowMotion
import com.tuneflow.core.design.TrackFavoriteButton
import com.tuneflow.core.design.TrackRowFocusTarget
import com.tuneflow.core.design.TuneFlowActionSurface
import com.tuneflow.core.design.TuneFlowArtwork
import com.tuneflow.core.design.TuneFlowButtonPadding
import com.tuneflow.core.design.TuneFlowFocusColor
import com.tuneflow.core.design.TuneFlowIcons
import com.tuneflow.core.design.TuneFlowShapes
import com.tuneflow.core.design.TuneFlowSpacing
import com.tuneflow.core.design.TuneFlowTrackRow
import com.tuneflow.core.design.animateTuneFlowFocusScale
import com.tuneflow.core.design.focusOutline
import com.tuneflow.core.design.focusRing
import com.tuneflow.core.design.shimmerEffect
import com.tuneflow.core.design.tr
import com.tuneflow.core.design.trCount
import com.tuneflow.core.design.trMessage
import com.tuneflow.core.design.trackRowFocusDestination
import com.tuneflow.core.network.AlbumSummary
import com.tuneflow.core.network.ArtistDetail
import com.tuneflow.core.network.ArtistSummary
import com.tuneflow.core.network.FavoriteToggleResult
import com.tuneflow.core.network.PlaylistFavoriteStore
import com.tuneflow.core.network.PlaylistSummary
import com.tuneflow.core.network.TrackFavoriteState
import com.tuneflow.core.network.TrackFavoriteStore
import com.tuneflow.core.network.TrackSummary
import com.tuneflow.feature.browse.downloads.AlbumDownloadButton
import com.tuneflow.feature.browse.downloads.TrackDownloadButton
import kotlinx.coroutines.launch

@Composable
@Suppress("CyclomaticComplexMethod")
fun AlbumsScreen(
    viewModel: AlbumsViewModel,
    focusRestoreTarget: BrowseFocusTarget? = null,
    onFocusRestoreConsumed: () -> Unit = {},
    onAlbumSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    val firstAlbumFocusRequester = remember { FocusRequester() }
    val restoredAlbumFocusRequester = remember { FocusRequester() }
    val albumGridState = rememberSaveable(saver = LazyGridState.Saver) { LazyGridState() }
    val restoredAlbumId = focusRestoreTarget?.takeIf { it.kind == BrowseFocusTargetKind.Album }?.id

    InitialFocusEffect(
        focusRequester = firstAlbumFocusRequester,
        targetAvailable = state.items.isNotEmpty(),
        restorationPending = restoredAlbumId != null,
    )

    LaunchedEffect(
        restoredAlbumId,
        state.items,
        state.isLoading,
        state.isLoadingMore,
        state.hasMore,
        state.error,
    ) {
        if (restoredAlbumId == null) return@LaunchedEffect
        val targetIndex = state.items.indexOfFirst { it.id == restoredAlbumId }
        if (targetIndex >= 0) {
            albumGridState.scrollToItem(targetIndex)
            withFrameNanos { }
            runCatching { restoredAlbumFocusRequester.requestFocus() }
            onFocusRestoreConsumed()
        } else if (!state.isLoading && !state.isLoadingMore && state.hasMore && state.error == null) {
            viewModel.loadMore()
        } else if (!state.isLoading && !state.isLoadingMore) {
            if (state.items.isNotEmpty()) {
                withFrameNanos { }
                runCatching { firstAlbumFocusRequester.requestFocus() }
            }
            onFocusRestoreConsumed()
        }
    }

    Column(modifier = modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.m)) {
        SectionTitle(title = tr("Albums"))
        // Kept outside the content states so the focused choice survives a reload.
        AlbumSortBar(
            selected = state.sort,
            onSelected = { sort ->
                if (sort != state.sort) {
                    scope.launch { albumGridState.scrollToItem(0) }
                    viewModel.selectSort(sort)
                }
            },
        )

        when {
            state.isLoading -> {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = albumCellSize()),
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.s),
                    verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.m),
                    contentPadding = PaddingValues(bottom = 32.dp),
                ) {
                    items(10) {
                        AlbumCardSkeleton(fillCell = LocalPortraitScreen.current)
                    }
                }
            }

            state.error != null && state.items.isEmpty() -> {
                ErrorState(message = state.error.orEmpty())
            }

            else -> {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = albumCellSize()),
                    state = albumGridState,
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.s),
                    verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.m),
                    contentPadding = PaddingValues(bottom = 32.dp),
                ) {
                    itemsIndexed(state.items, key = { _, album -> album.id }) { index, album ->
                        PremiumAlbumCard(
                            album = album,
                            showYear = state.sort.showsYear,
                            fillCell = LocalPortraitScreen.current,
                            onClick = { onAlbumSelected(album.id) },
                            modifier =
                                Modifier.then(
                                    if (album.id == restoredAlbumId) {
                                        Modifier.focusRequester(restoredAlbumFocusRequester)
                                    } else if (index == 0) {
                                        Modifier.focusRequester(firstAlbumFocusRequester)
                                    } else {
                                        Modifier
                                    },
                                ),
                        )
                    }

                    if (state.hasMore) {
                        item {
                            LaunchedEffect(state.items.size) {
                                viewModel.loadMore()
                            }
                            AlbumGridLoadingMoreCard()
                        }
                    }
                }
            }
        }
    }
}

/** Held upright, a phone shows two albums across. */
@Composable
private fun albumCellSize(): Dp = if (LocalPortraitScreen.current) 150.dp else 196.dp

@Composable
internal fun SortCheckIcon() {
    Icon(
        imageVector = TuneFlowIcons.Check,
        contentDescription = null,
        modifier = Modifier.size(FilterChipDefaults.IconSize),
    )
}

@Composable
private fun AlbumSortBar(
    selected: AlbumSort,
    onSelected: (AlbumSort) -> Unit,
) {
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xs),
        // Leaves room for the focus zoom.
        contentPadding = PaddingValues(horizontal = TuneFlowSpacing.xs, vertical = TuneFlowSpacing.xxs),
    ) {
        items(AlbumSort.entries, key = { it.name }) { sort ->
            val isSelected = sort == selected
            FilterChip(
                selected = isSelected,
                onClick = { onSelected(sort) },
                label = { Text(text = tr(sort.label), maxLines = 1) },
                leadingIcon = if (isSelected) ({ SortCheckIcon() }) else null,
                modifier =
                    Modifier
                        .focusRing(FilterChipDefaults.shape)
                        .semantics(mergeDescendants = true) {
                            contentDescription = tr("Sort albums by {0}", tr(sort.label))
                            this.selected = isSelected
                        },
            )
        }
    }
}

@Composable
fun AlbumDetailScreen(
    albumId: String,
    viewModel: AlbumDetailViewModel,
    favoriteStore: TrackFavoriteStore,
    onPlayAlbum: (tracks: List<TrackSummary>, index: Int) -> Unit,
    onShuffleAlbum: (tracks: List<TrackSummary>) -> Unit,
    /** Tracks of the queue in the player, empty when it comes from a playlist. */
    queuedTrackIds: Set<String>,
    isPlaying: Boolean,
    onTogglePlayPause: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val favoriteStates by favoriteStore.states.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val playAlbumFocusRequester = remember { FocusRequester() }

    LaunchedEffect(albumId) {
        viewModel.load(albumId)
    }

    InitialFocusEffect(
        focusRequester = playAlbumFocusRequester,
        targetAvailable = !state.isLoading && state.album != null,
        resetKey = albumId,
    )

    when {
        state.isLoading -> AlbumDetailSkeleton(modifier = modifier)
        state.error != null -> ErrorState(modifier = modifier, message = state.error.orEmpty())
        state.album == null -> ErrorState(modifier = modifier, message = tr("No album data"))
        else -> {
            val album = state.album!!
            val artwork: @Composable (Modifier) -> Unit = { artworkModifier ->
                TuneFlowArtwork(
                    model = album.artUrl,
                    contentDescription = null,
                    width = 260.dp,
                    height = 248.dp,
                    modifier = artworkModifier.clip(TuneFlowShapes.artwork),
                    contentScale = ContentScale.Crop,
                    placeholderText = album.title,
                    animateNoCover = true,
                    fullPlaceholderText = true,
                )
            }
            val titles: @Composable () -> Unit = {
                Text(
                    text = album.title,
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = album.artist,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            val actionsAndTracks: @Composable ColumnScope.() -> Unit = {
                Row(horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.s)) {
                    val isQueued = queuedTrackIds == album.tracks.map { it.id }.toSet()
                    val showsPause = isQueued && isPlaying
                    BrowseActionButton(
                        // The queued album pauses and resumes where it is; another one starts.
                        onClick = { if (isQueued) onTogglePlayPause() else onPlayAlbum(album.tracks, 0) },
                        contentDescription = if (showsPause) tr("Pause album") else tr("Play album"),
                        modifier = Modifier.focusRequester(playAlbumFocusRequester),
                    ) {
                        if (showsPause) BrowsePauseIcon() else BrowsePlayIcon()
                    }
                    BrowseActionButton(
                        onClick = { onShuffleAlbum(album.tracks) },
                        contentDescription = tr("Shuffle album"),
                    ) {
                        BrowseShuffleIcon()
                    }
                    AlbumDownloadButton(album.tracks)
                }
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xs),
                    contentPadding = PaddingValues(bottom = 32.dp),
                ) {
                    itemsIndexed(album.tracks, key = { _, track -> track.id }) { index, track ->
                        PremiumListRow(
                            trackId = track.id,
                            downloadable = track,
                            downloadOrder = index,
                            title = track.title,
                            subtitle = track.artist,
                            trailing = formatTrackDuration(track.durationSec),
                            favoriteState = favoriteStates[track.id] ?: TrackFavoriteState(isFavorite = false),
                            onToggleFavorite = { scope.launch { favoriteStore.toggle(track.id) } },
                            onClick = { onPlayAlbum(album.tracks, index) },
                            showDivider = index != album.tracks.lastIndex,
                            modifier =
                                Modifier.boundaryLockedVerticalItem(
                                    index = index,
                                    lastIndex = album.tracks.lastIndex,
                                ),
                        )
                    }
                }
            }

            if (LocalPortraitScreen.current) {
                // Held upright: a small cover beside the titles, and the tracks across the whole width.
                Column(
                    modifier = modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.s),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.s),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        artwork(Modifier.size(140.dp))
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xxs),
                        ) {
                            titles()
                        }
                    }
                    actionsAndTracks()
                }
            } else {
                Row(
                    modifier = modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.l),
                ) {
                    Box(
                        modifier =
                            Modifier
                                .width(292.dp)
                                .fillMaxSize()
                                .clip(TuneFlowShapes.container)
                                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.66f))
                                .padding(TuneFlowSpacing.m),
                    ) {
                        artwork(Modifier.fillMaxWidth().height(248.dp).align(Alignment.TopCenter))
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.m),
                    ) {
                        titles()
                        actionsAndTracks()
                    }
                }
            }
        }
    }
}

@Composable
@Suppress("CyclomaticComplexMethod")
fun ArtistDetailScreen(
    artistId: String,
    viewModel: ArtistDetailViewModel,
    focusRestoreTarget: BrowseFocusTarget? = null,
    onFocusRestoreConsumed: () -> Unit = {},
    onOpenAlbum: (String) -> Unit,
    favoriteStore: TrackFavoriteStore,
    onPlayTracks: (tracks: List<TrackSummary>, index: Int) -> Unit,
    onShuffleTracks: (tracks: List<TrackSummary>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val firstArtistAlbumFocusRequester = remember { FocusRequester() }
    val restoredArtistAlbumFocusRequester = remember { FocusRequester() }
    val artistAlbumGridState = rememberSaveable(saver = LazyGridState.Saver) { LazyGridState() }
    val restoredAlbumId = focusRestoreTarget?.takeIf { it.kind == BrowseFocusTargetKind.Album }?.id

    LaunchedEffect(artistId) {
        viewModel.load(artistId)
    }
    DisposableEffect(artistId) {
        onDispose { viewModel.cancelCollecting() }
    }

    InitialFocusEffect(
        focusRequester = firstArtistAlbumFocusRequester,
        targetAvailable = state.artist?.albums?.isNotEmpty() == true,
        restorationPending = restoredAlbumId != null,
        resetKey = artistId,
    )

    LaunchedEffect(restoredAlbumId, state.artist?.albums) {
        if (restoredAlbumId == null) return@LaunchedEffect
        val targetIndex = state.artist?.albums?.indexOfFirst { it.id == restoredAlbumId } ?: -1
        if (targetIndex >= 0) {
            artistAlbumGridState.scrollToItem(targetIndex)
            withFrameNanos { }
            runCatching { restoredArtistAlbumFocusRequester.requestFocus() }
            onFocusRestoreConsumed()
        } else if (!state.isLoading && state.artist != null) {
            if (state.artist?.albums?.isNotEmpty() == true) {
                withFrameNanos { }
                runCatching { firstArtistAlbumFocusRequester.requestFocus() }
            }
            onFocusRestoreConsumed()
        }
    }

    when {
        state.isLoading -> ArtistDetailSkeleton(modifier = modifier)
        state.error != null -> ErrorState(modifier = modifier, message = state.error.orEmpty())
        state.artist == null -> ErrorState(modifier = modifier, message = tr("No artist data"))
        state.artist?.albums?.isEmpty() == true ->
            ArtistTracks(
                artist = state.artist!!,
                tracks = state.tracks,
                favoriteStore = favoriteStore,
                onPlayTracks = onPlayTracks,
                onShuffleTracks = onShuffleTracks,
                modifier = modifier,
            )
        else -> {
            val artist = state.artist!!
            Column(
                modifier = modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.s),
            ) {
                ArtistCompactHeader(
                    artist = artist,
                    detail = trCount(artist.albumCount, "{0} album", "{0} albums"),
                )
                ArtistShuffleRow(
                    isCollecting = state.isCollectingTracks,
                    failed = state.shuffleFailed,
                    onShuffle = { viewModel.collectAllTracks(onShuffleTracks) },
                )
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = artistTileSize()),
                    state = artistAlbumGridState,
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
                    itemsIndexed(artist.albums, key = { _, album -> album.id }) { index, album ->
                        ArtistAlbumTile(
                            album = album,
                            onClick = { onOpenAlbum(album.id) },
                            modifier =
                                if (album.id == restoredAlbumId) {
                                    Modifier.focusRequester(restoredArtistAlbumFocusRequester)
                                } else if (index == 0) {
                                    Modifier.focusRequester(firstArtistAlbumFocusRequester)
                                } else {
                                    Modifier
                                },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ArtistShuffleRow(
    isCollecting: Boolean,
    failed: Boolean,
    onShuffle: () -> Unit,
) {
    val label = if (isCollecting) tr("Loading…") else tr("Shuffle")
    val button: @Composable (Modifier) -> Unit = { modifier ->
        BrowseActionButton(onClick = onShuffle, modifier = modifier, contentDescription = label) {
            LabeledIcon(label = label) { BrowseShuffleIcon() }
        }
    }
    val failure: @Composable () -> Unit = {
        if (failed) {
            Text(
                text = tr("Could not load all of this artist's songs."),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
    if (LocalCompactScreen.current) {
        // On a phone, the button is as large as the card of the artist above it.
        Column(verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xs)) {
            button(Modifier.fillMaxWidth().height(ARTIST_CARD_HEIGHT))
            failure()
        }
    } else {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.s),
        ) {
            button(Modifier)
            failure()
        }
    }
}

@Composable
private fun artistTileSize(): Dp = if (LocalCompactScreen.current) 120.dp else 168.dp

/** A cover with the title below; until a cover shows, the tile itself carries the title. */
@Composable
private fun ArtistAlbumTile(
    album: AlbumSummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var coverShown by remember(album.artUrl) { mutableStateOf(false) }
    val year = album.year?.toString().orEmpty()
    FocusScaleCard(
        modifier =
            modifier
                .fillMaxWidth()
                .semantics(mergeDescendants = true) {
                    role = Role.Button
                    contentDescription = tr("Album: {0} by {1}", album.title, album.artist)
                },
        onClick = onClick,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xxs)) {
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(TuneFlowShapes.artwork)
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.82f)),
            ) {
                TuneFlowArtwork(
                    model = album.artUrl,
                    contentDescription = null,
                    width = artistTileSize(),
                    height = artistTileSize(),
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    placeholderText = album.title,
                    fullPlaceholderText = true,
                    onImageShown = { coverShown = true },
                )
            }
            Text(
                text = if (coverShown) album.title else year,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = if (coverShown) year else "",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

/** The page of an artist who only appears on tracks: those tracks take the place of the albums. */
@Composable
private fun ArtistTracks(
    artist: ArtistDetail,
    tracks: List<TrackSummary>,
    favoriteStore: TrackFavoriteStore,
    onPlayTracks: (tracks: List<TrackSummary>, index: Int) -> Unit,
    onShuffleTracks: (tracks: List<TrackSummary>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val favoriteStates by favoriteStore.states.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val firstButton = remember { FocusRequester() }
    val back = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher

    InitialFocusEffect(focusRequester = firstButton, targetAvailable = true, resetKey = artist.id)

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.s),
    ) {
        ArtistCompactHeader(
            artist = artist,
            detail = if (tracks.isEmpty()) null else trCount(tracks.size, "{0} track", "{0} tracks"),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.s)) {
            if (tracks.isEmpty()) {
                BrowseActionButton(
                    onClick = { back?.onBackPressed() },
                    contentDescription = tr("Back"),
                    modifier = Modifier.focusRequester(firstButton),
                ) {
                    Text(tr("Back"))
                }
            } else {
                BrowseActionButton(
                    onClick = { onPlayTracks(tracks, 0) },
                    contentDescription = tr("Play"),
                    modifier = Modifier.focusRequester(firstButton),
                ) {
                    LabeledIcon(label = tr("Play")) { BrowsePlayIcon() }
                }
                BrowseActionButton(
                    onClick = { onShuffleTracks(tracks) },
                    contentDescription = tr("Shuffle"),
                ) {
                    LabeledIcon(label = tr("Shuffle")) { BrowseShuffleIcon() }
                }
            }
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xs),
            contentPadding = PaddingValues(bottom = 32.dp),
        ) {
            itemsIndexed(tracks, key = { _, track -> track.id }) { index, track ->
                PremiumListRow(
                    trackId = track.id,
                    downloadable = track,
                    downloadOrder = index,
                    title = track.title,
                    subtitle = track.album,
                    trailing = formatTrackDuration(track.durationSec),
                    favoriteState = favoriteStates[track.id] ?: TrackFavoriteState(isFavorite = false),
                    onToggleFavorite = { scope.launch { favoriteStore.toggle(track.id) } },
                    onClick = { onPlayTracks(tracks, index) },
                    showDivider = index != tracks.lastIndex,
                    modifier = Modifier.boundaryLockedVerticalItem(index = index, lastIndex = tracks.lastIndex),
                )
            }
        }
    }
}

/** The picture of the artist and the space around it. */
private val ARTIST_CARD_HEIGHT = 100.dp

@Composable
private fun ArtistCompactHeader(
    artist: ArtistDetail,
    detail: String?,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(TuneFlowShapes.container)
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.66f))
                .padding(TuneFlowSpacing.m),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.m),
    ) {
        Box(
            modifier =
                Modifier
                    .size(72.dp)
                    .clip(TuneFlowShapes.avatar)
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.66f)),
        ) {
            TuneFlowArtwork(
                model = artist.artUrl,
                contentDescription = null,
                width = 72.dp,
                height = 72.dp,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                placeholderText = artist.name,
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xxs)) {
            Text(
                text = artist.name,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (detail != null) {
                Text(
                    text = detail,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun LabeledIcon(
    label: String,
    icon: @Composable () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xs),
    ) {
        icon()
        Text(label)
    }
}

@Composable
@Suppress("CyclomaticComplexMethod")
fun PlaylistsScreen(
    viewModel: PlaylistsViewModel,
    favoriteStore: TrackFavoriteStore,
    playlistFavoriteStore: PlaylistFavoriteStore,
    recentPlaylistIds: List<String> = emptyList(),
    preselectedPlaylistId: String? = null,
    onPreselectedPlaylistConsumed: () -> Unit = {},
    currentTrackId: String? = null,
    currentPlaylistId: String? = null,
    currentPlaylistName: String? = null,
    isPlaying: Boolean = false,
    onPlayTracks: (playlistId: String, playlistName: String, tracks: List<TrackSummary>, index: Int) -> Unit,
    onShuffleTracks: (playlistId: String, playlistName: String, tracks: List<TrackSummary>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val favoriteStates by favoriteStore.states.collectAsStateWithLifecycle()
    val favoritePlaylistIds by
        playlistFavoriteStore.favoritePlaylistIds.collectAsStateWithLifecycle(initialValue = emptySet())
    val scope = rememberCoroutineScope()
    val playlistSearchFocusRequester = remember { FocusRequester() }
    val playPlaylistFocusRequester = remember { FocusRequester() }
    val playlistReturnFocusRequester = remember { FocusRequester() }
    val playlistListState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }
    var query by rememberSaveable { mutableStateOf("") }
    var editingQuery by remember { mutableStateOf(false) }
    var favoritesOnly by rememberSaveable { mutableStateOf(false) }
    var requestSearchFocus by rememberSaveable { mutableStateOf(preselectedPlaylistId == null) }
    var detailActionFocusRequested by rememberSaveable(state.selected?.id) { mutableStateOf(false) }
    var returnFocusPlaylistId by rememberSaveable { mutableStateOf<String?>(null) }
    var restorePlaylistFocus by rememberSaveable { mutableStateOf(false) }
    val resolvedCurrentPlaylistId =
        resolveCurrentPlaylistId(
            playlists = state.playlists,
            currentPlaylistId = currentPlaylistId,
            currentPlaylistName = currentPlaylistName,
        )
    val displayedPlaylists =
        playlistRowsForDisplay(
            playlists = state.playlists,
            query = query,
            favoritePlaylistIds = favoritePlaylistIds,
            favoritesOnly = favoritesOnly,
            currentPlaylistId = resolvedCurrentPlaylistId,
            recentPlaylistIds = recentPlaylistIds,
        )

    LaunchedEffect(playlistListState, state.playlists.map { it.id }, state.isLoading, viewModel) {
        if (state.isLoading) return@LaunchedEffect
        snapshotFlow { playlistListState.layoutInfo.visibleItemsInfo.mapNotNull { it.key as? String } }
            .collect { viewModel.loadVisiblePlaylistArtwork(it) }
    }

    LaunchedEffect(preselectedPlaylistId) {
        if (preselectedPlaylistId != null) {
            returnFocusPlaylistId = preselectedPlaylistId
            viewModel.loadPlaylistDetail(preselectedPlaylistId)
            onPreselectedPlaylistConsumed()
        }
    }

    LaunchedEffect(displayedPlaylists.map { it.id }, state.selected?.id, preselectedPlaylistId) {
        val targetPlaylistId = state.selected?.id ?: preselectedPlaylistId ?: return@LaunchedEffect
        val targetIndex = displayedPlaylists.indexOfFirst { it.id == targetPlaylistId }
        if (targetIndex >= 0) {
            playlistListState.scrollToItem(targetIndex)
        }
    }

    val hasPlaylistDetailLayer = state.selectedPlaylistId != null
    val showDetail = state.selected != null

    LaunchedEffect(resolvedCurrentPlaylistId) {
        if (resolvedCurrentPlaylistId != null && !hasPlaylistDetailLayer && displayedPlaylists.isNotEmpty()) {
            playlistListState.scrollToItem(0)
        }
    }

    fun closePlaylistDetail() {
        restorePlaylistFocus = true
        viewModel.clearSelection()
    }

    BackHandler(enabled = hasPlaylistDetailLayer, onBack = ::closePlaylistDetail)

    LaunchedEffect(hasPlaylistDetailLayer, restorePlaylistFocus, displayedPlaylists) {
        if (!hasPlaylistDetailLayer && restorePlaylistFocus) {
            val targetIndex = displayedPlaylists.indexOfFirst { it.id == returnFocusPlaylistId }
            if (targetIndex >= 0) {
                playlistListState.scrollToItem(targetIndex)
                runCatching { playlistReturnFocusRequester.requestFocus() }
            } else {
                requestSearchFocus = true
            }
            restorePlaylistFocus = false
        }
    }

    LaunchedEffect(state.selected?.id) {
        if (state.selected != null) {
            detailActionFocusRequested = false
        }
    }

    LaunchedEffect(showDetail, state.selected?.tracks?.size) {
        if (showDetail && state.selected?.tracks?.isNotEmpty() == true && !detailActionFocusRequested) {
            playPlaylistFocusRequester.requestFocus()
            detailActionFocusRequested = true
        }
    }

    // Held upright, there is room for the list or for the tracks of one playlist, not for both.
    val portrait = LocalPortraitScreen.current
    val motion = LocalTuneFlowMotion.current
    val showList = !portrait || !showDetail
    val showPlaceholder = !showDetail && (!portrait || (state.error != null && state.playlists.isEmpty()))
    val listWidth by animateDpAsState(
        targetValue = if (showDetail) 272.dp else 312.dp,
        animationSpec = if (motion.enabled) tween(250) else snap(),
        label = "playlist-list-width",
    )

    Row(
        modifier = modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.m),
    ) {
        if (showList && !(portrait && showPlaceholder)) {
            Column(
                modifier =
                    Modifier
                        .then(if (portrait) Modifier.fillMaxWidth() else Modifier.width(listWidth))
                        .fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.s),
            ) {
                SectionTitle(title = tr("Playlists"))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SearchField(
                        value = query,
                        onValueChange = { query = it },
                        label = { Text(tr("Filter playlists")) },
                        placeholder = { Text(tr("Playlist name")) },
                        emptyDisplayText = tr("Playlist name"),
                        editing = editingQuery,
                        onEditingChange = { editingQuery = it },
                        requestFocusOnDisplay = requestSearchFocus,
                        onRequestFocusConsumed = { requestSearchFocus = false },
                        displayFocusRequesterOverride = playlistSearchFocusRequester,
                        modifier = Modifier.weight(1f),
                    )
                    PlaylistFavoriteButton(
                        isFavorite = favoritesOnly,
                        contentDescription =
                            if (favoritesOnly) {
                                tr("Show all playlists")
                            } else {
                                tr("Show favorite playlists")
                            },
                        onClick = { favoritesOnly = !favoritesOnly },
                        modifier = Modifier.size(64.dp),
                    )
                }

                if (state.isLoading && state.playlists.isEmpty()) {
                    PlaylistListSkeleton()
                } else {
                    LazyColumn(
                        state = playlistListState,
                        verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.s),
                        contentPadding = PaddingValues(bottom = 32.dp),
                    ) {
                        if (displayedPlaylists.isEmpty()) {
                            item {
                                Text(
                                    text =
                                        if (favoritesOnly) {
                                            tr("No favorite playlists match your filter.")
                                        } else {
                                            tr("No playlists match your filter.")
                                        },
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier =
                                        Modifier
                                            .padding(TuneFlowSpacing.xs)
                                            .semantics { liveRegion = LiveRegionMode.Polite },
                                )
                            }
                        }
                        itemsIndexed(displayedPlaylists, key = { _, playlist -> playlist.id }) { index, playlist ->
                            val isFavorite = playlist.id in favoritePlaylistIds
                            PremiumPlaylistRow(
                                playlist = playlist,
                                isCurrentlyPlaying = playlist.id == resolvedCurrentPlaylistId,
                                isPlaying = isPlaying,
                                isFavorite = isFavorite,
                                onToggleFavorite = {
                                    if (favoritesOnly && isFavorite) requestSearchFocus = true
                                    scope.launch { playlistFavoriteStore.toggle(playlist.id) }
                                },
                                onClick = {
                                    returnFocusPlaylistId = playlist.id
                                    viewModel.loadPlaylistDetail(playlist.id)
                                },
                                containerModifier =
                                    Modifier.boundaryLockedVerticalItem(
                                        index = index + 1,
                                        lastIndex = displayedPlaylists.size,
                                    ),
                                modifier =
                                    Modifier
                                        .then(
                                            if (playlist.id == returnFocusPlaylistId) {
                                                Modifier.focusRequester(playlistReturnFocusRequester)
                                            } else {
                                                Modifier
                                            },
                                        ),
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = showDetail,
            enter =
                if (motion.enabled) {
                    fadeIn() + slideInHorizontally(initialOffsetX = { it / 4 })
                } else {
                    fadeIn(animationSpec = snap())
                },
            exit =
                if (motion.enabled) {
                    fadeOut() + slideOutHorizontally(targetOffsetX = { it / 4 })
                } else {
                    fadeOut(animationSpec = snap())
                },
        ) {
            Column(
                modifier =
                    Modifier
                        .semantics { liveRegion = LiveRegionMode.Polite }
                        .weight(1f)
                        .fillMaxSize()
                        .clip(TuneFlowShapes.panel)
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.66f))
                        .padding(TuneFlowSpacing.m),
                verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.s),
            ) {
                val selected = state.selected ?: return@AnimatedVisibility
                val trackListState = rememberSaveable(selected.id, saver = LazyListState.Saver) { LazyListState() }
                val visibleTracks = remember(selected, state.visibleTrackCount) { state.visibleTracks }
                LaunchedEffect(trackListState, state.visibleTrackCount, state.hasMoreTracks) {
                    if (!state.hasMoreTracks) return@LaunchedEffect
                    snapshotFlow { trackListState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1 }
                        .collect { index ->
                            if (index >= state.visibleTrackCount - 10) viewModel.loadMoreTracks()
                        }
                }
                Text(
                    text = selected.name,
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text =
                        tr(
                            "{0} • {1}",
                            trCount(selected.tracks.size, "{0} track", "{0} tracks"),
                            formatTotalDuration(state.selectedDurationSec),
                        ),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.s)) {
                    BrowseActionButton(
                        onClick = { onPlayTracks(selected.id, selected.name, selected.tracks, 0) },
                        contentDescription = tr("Play playlist"),
                        modifier = Modifier.focusRequester(playPlaylistFocusRequester),
                    ) {
                        BrowsePlayIcon()
                    }
                    BrowseActionButton(
                        onClick = { onShuffleTracks(selected.id, selected.name, selected.tracks) },
                        contentDescription = tr("Shuffle playlist"),
                    ) {
                        BrowseShuffleIcon()
                    }
                    AlbumDownloadButton(selected.tracks)
                }
                LazyColumn(
                    state = trackListState,
                    verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xs),
                    contentPadding = PaddingValues(bottom = 32.dp),
                ) {
                    itemsIndexed(visibleTracks, key = { index, track -> "$index:${track.id}" }) { index, track ->
                        PremiumListRow(
                            trackId = track.id,
                            downloadable = track,
                            downloadOrder = index,
                            title = track.title,
                            subtitle = track.artist,
                            trailing = formatTrackDuration(track.durationSec),
                            favoriteState = favoriteStates[track.id] ?: TrackFavoriteState(isFavorite = false),
                            onToggleFavorite = { scope.launch { favoriteStore.toggle(track.id) } },
                            leadingContent = {
                                if (track.id == currentTrackId) {
                                    CurrentlyPlayingIndicator(isPlaying = isPlaying)
                                }
                            },
                            onClick = {
                                onPlayTracks(
                                    selected.id,
                                    selected.name,
                                    selected.tracks,
                                    index,
                                )
                            },
                            showDivider = index != selected.tracks.lastIndex,
                            modifier =
                                Modifier.boundaryLockedVerticalItem(
                                    index = index,
                                    lastIndex = selected.tracks.lastIndex,
                                ),
                        )
                    }
                }
            }
        }

        if (showPlaceholder) {
            Column(
                modifier =
                    Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .clip(TuneFlowShapes.panel)
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.66f))
                        .padding(TuneFlowSpacing.m),
                verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.s),
            ) {
                if (state.error != null) {
                    ErrorState(message = state.error.orEmpty())
                } else {
                    Text(
                        text = tr("Select a playlist to inspect tracks and start playback."),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
@Suppress("CyclomaticComplexMethod")
fun SearchScreen(
    viewModel: SearchViewModel,
    favoriteStore: TrackFavoriteStore,
    focusRestoreTarget: BrowseFocusTarget? = null,
    onFocusRestoreConsumed: () -> Unit = {},
    onOpenArtist: (String) -> Unit,
    onOpenAlbum: (String) -> Unit,
    onPlayTracks: (tracks: List<TrackSummary>, index: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val favoriteStates by favoriteStore.states.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf(state.query) }
    var editingQuery by remember { mutableStateOf(false) }
    val searchFocusRequester = remember { FocusRequester() }
    val restoredResultFocusRequester = remember { FocusRequester() }
    val searchResultsListState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }
    val searchArtistRowState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }
    val searchAlbumRowState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }

    LaunchedEffect(state.query) {
        query = state.query
    }

    InitialFocusEffect(
        focusRequester = searchFocusRequester,
        targetAvailable = true,
        restorationPending = focusRestoreTarget != null,
    )

    LaunchedEffect(focusRestoreTarget, state.result, state.suggestions, state.recentQueries, query) {
        val target = focusRestoreTarget ?: return@LaunchedEffect
        val sectionIndex = searchFocusSectionIndex(state, query, target)
        if (sectionIndex == null) {
            if (state.isLoading) return@LaunchedEffect
            withFrameNanos { }
            runCatching { searchFocusRequester.requestFocus() }
            onFocusRestoreConsumed()
            return@LaunchedEffect
        }
        searchResultsListState.scrollToItem(sectionIndex)
        when (target.kind) {
            BrowseFocusTargetKind.Artist -> {
                val targetIndex = state.result.artists.indexOfFirst { it.id == target.id }
                if (targetIndex >= 0) searchArtistRowState.scrollToItem(targetIndex)
            }
            BrowseFocusTargetKind.Album -> {
                val targetIndex = state.result.albums.indexOfFirst { it.id == target.id }
                if (targetIndex >= 0) searchAlbumRowState.scrollToItem(targetIndex)
            }
            BrowseFocusTargetKind.HomeCategory -> return@LaunchedEffect
            BrowseFocusTargetKind.Playlist -> return@LaunchedEffect
        }
        withFrameNanos { }
        runCatching { restoredResultFocusRequester.requestFocus() }
        onFocusRestoreConsumed()
    }

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.m),
    ) {
        SectionTitle(title = tr("Search"))

        SearchField(
            value = query,
            onValueChange = {
                query = it
                viewModel.onQueryChanged(it)
            },
            label = { Text(tr("Search your library")) },
            placeholder = { Text(tr("Artist, album, or track")) },
            editing = editingQuery,
            onEditingChange = { editingQuery = it },
            displayFocusRequesterOverride = searchFocusRequester,
        )

        if (state.isLoading) {
            SearchResultsSkeleton()
        }
        if (state.error != null) {
            Text(
                text = trMessage(state.error.orEmpty()),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive },
            )
        }

        LazyColumn(
            state = searchResultsListState,
            verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.l),
            contentPadding = PaddingValues(bottom = 48.dp),
        ) {
            if (query.isBlank() && state.recentQueries.isNotEmpty()) {
                item { SectionTitle(title = tr("Recent Queries")) }
                item {
                    // As many lines as needed: nothing to slide sideways, on a phone or a television.
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.s),
                        verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.s),
                    ) {
                        state.recentQueries.forEach { recentQuery ->
                            key(recentQuery) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xxs),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    PremiumChip(
                                        label = recentQuery,
                                        onClick = { viewModel.applySuggestedQuery(recentQuery) },
                                    )
                                    RemoveRecentQueryButton(
                                        query = recentQuery,
                                        onClick = { viewModel.removeRecentQuery(recentQuery) },
                                    )
                                }
                            }
                        }
                        TuneFlowActionSurface(
                            onClick = viewModel::clearRecentQueries,
                            shape = CircleShape,
                            modifier = Modifier.semantics { role = Role.Button },
                        ) {
                            Text(
                                text = tr("Clear all"),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            if (query.isNotBlank() && state.suggestions.isNotEmpty()) {
                item { SectionTitle(title = tr("Suggestions")) }
                item {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.s),
                        verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.s),
                    ) {
                        state.suggestions.forEach { suggestion ->
                            key(suggestion) {
                                PremiumChip(
                                    label = suggestion,
                                    onClick = { viewModel.applySuggestedQuery(suggestion) },
                                )
                            }
                        }
                    }
                }
            }

            if (state.result.artists.isNotEmpty()) {
                item { SectionTitle(title = tr("Artists")) }
                item {
                    LazyRow(
                        state = searchArtistRowState,
                        horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.s),
                    ) {
                        items(state.result.artists, key = { it.id }) { artist ->
                            SearchArtistCard(
                                artist = artist,
                                onClick = { onOpenArtist(artist.id) },
                                modifier =
                                    if (
                                        focusRestoreTarget?.kind == BrowseFocusTargetKind.Artist &&
                                        focusRestoreTarget.id == artist.id
                                    ) {
                                        Modifier.focusRequester(restoredResultFocusRequester)
                                    } else {
                                        Modifier
                                    },
                            )
                        }
                    }
                }
            }

            if (state.result.albums.isNotEmpty()) {
                item { SectionTitle(title = tr("Albums")) }
                item {
                    LazyRow(
                        state = searchAlbumRowState,
                        horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.s),
                    ) {
                        itemsIndexed(state.result.albums, key = { _, album -> album.id }) { _, album ->
                            PremiumAlbumCard(
                                album = album,
                                onClick = { onOpenAlbum(album.id) },
                                modifier =
                                    if (
                                        focusRestoreTarget?.kind == BrowseFocusTargetKind.Album &&
                                        focusRestoreTarget.id == album.id
                                    ) {
                                        Modifier.focusRequester(restoredResultFocusRequester)
                                    } else {
                                        Modifier
                                    },
                            )
                        }
                    }
                }
            }

            if (state.result.tracks.isNotEmpty()) {
                item { SectionTitle(title = tr("Tracks")) }
                itemsIndexed(state.result.tracks, key = { _, track -> track.id }) { index, track ->
                    PremiumListRow(
                        trackId = track.id,
                        downloadable = track,
                        downloadOrder = index,
                        title = track.title,
                        subtitle = "${track.artist} • ${track.album}",
                        trailing = formatTrackDuration(track.durationSec),
                        favoriteState = favoriteStates[track.id] ?: TrackFavoriteState(isFavorite = false),
                        onToggleFavorite = { scope.launch { favoriteStore.toggle(track.id) } },
                        onClick = { onPlayTracks(state.result.tracks, index) },
                        showDivider = index != state.result.tracks.lastIndex,
                        modifier =
                            Modifier.boundaryLockedVerticalItem(
                                index = index,
                                lastIndex = state.result.tracks.lastIndex,
                            ),
                    )
                }
            }
        }
    }
}

private fun searchFocusSectionIndex(
    state: SearchUiState,
    query: String,
    target: BrowseFocusTarget,
): Int? {
    var itemIndex = 0
    if (query.isBlank() && state.recentQueries.isNotEmpty()) itemIndex += 2
    if (query.isNotBlank() && state.suggestions.isNotEmpty()) itemIndex += 2
    val focusSections = mutableListOf<SearchFocusSection>()
    if (state.result.artists.isNotEmpty()) {
        focusSections +=
            SearchFocusSection(
                kind = BrowseFocusTargetKind.Artist,
                itemIds = state.result.artists.mapTo(mutableSetOf()) { it.id },
                rowIndex = itemIndex + 1,
            )
        itemIndex += 2
    }
    if (state.result.albums.isNotEmpty()) {
        focusSections +=
            SearchFocusSection(
                kind = BrowseFocusTargetKind.Album,
                itemIds = state.result.albums.mapTo(mutableSetOf()) { it.id },
                rowIndex = itemIndex + 1,
            )
    }
    return focusSections.firstOrNull { it.kind == target.kind && target.id in it.itemIds }?.rowIndex
}

private data class SearchFocusSection(
    val kind: BrowseFocusTargetKind,
    val itemIds: Set<String>,
    val rowIndex: Int,
)

@Composable
fun HomeCategoryScreen(
    category: HomeCategoryKind,
    viewModel: HomeCategoryViewModel,
    favoriteStore: TrackFavoriteStore,
    focusRestoreTarget: BrowseFocusTarget? = null,
    onFocusRestoreConsumed: () -> Unit = {},
    onOpenArtist: (String) -> Unit,
    onOpenAlbum: (String) -> Unit,
    onOpenPlaylist: (String?) -> Unit,
    onPlayTracks: (tracks: List<TrackSummary>, index: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val favoriteStates by favoriteStore.states.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var editingQuery by remember { mutableStateOf(false) }
    val categoryFocusTarget = focusRestoreTarget?.takeIf { it.matches(category) }
    val searchFocusRequester = remember(category) { FocusRequester() }

    LaunchedEffect(category) {
        viewModel.load(category)
    }

    LaunchedEffect(state.query) {
        query = state.query
    }

    InitialFocusEffect(
        focusRequester = searchFocusRequester,
        targetAvailable = true,
        restorationPending = focusRestoreTarget != null,
        resetKey = category,
    )

    LaunchedEffect(focusRestoreTarget, categoryFocusTarget, state) {
        if (focusRestoreTarget == null) return@LaunchedEffect
        if (categoryFocusTarget != null && state.isLoading) return@LaunchedEffect
        if (categoryFocusTarget != null && state.containsFocusTarget(categoryFocusTarget)) return@LaunchedEffect
        withFrameNanos { }
        runCatching { searchFocusRequester.requestFocus() }
        onFocusRestoreConsumed()
    }

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.m),
    ) {
        SectionTitle(title = tr(state.title))

        SearchField(
            value = query,
            onValueChange = {
                query = it
                viewModel.onQueryChanged(it)
            },
            label = { Text(tr("Search {0}", tr(state.title).lowercase())) },
            placeholder = { Text(searchPlaceholderFor(category)) },
            editing = editingQuery,
            onEditingChange = { editingQuery = it },
            displayFocusRequesterOverride = searchFocusRequester,
        )

        when {
            state.isLoading -> SearchResultsSkeleton()
            state.error != null -> ErrorState(message = state.error.orEmpty())
            else -> {
                HomeCategoryResults(
                    state = state,
                    focusRestoreTarget = categoryFocusTarget,
                    onFocusRestoreConsumed = onFocusRestoreConsumed,
                    onOpenArtist = onOpenArtist,
                    onOpenAlbum = onOpenAlbum,
                    onOpenPlaylist = onOpenPlaylist,
                    onPlayTracks = onPlayTracks,
                    favoriteStates = favoriteStates,
                    onToggleFavorite = { trackId, onResult ->
                        scope.launch { onResult(favoriteStore.toggle(trackId)) }
                    },
                )
            }
        }
    }
}

@Composable
private fun HomeCategoryResults(
    state: HomeCategoryUiState,
    focusRestoreTarget: BrowseFocusTarget?,
    onFocusRestoreConsumed: () -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenAlbum: (String) -> Unit,
    onOpenPlaylist: (String?) -> Unit,
    onPlayTracks: (tracks: List<TrackSummary>, index: Int) -> Unit,
    favoriteStates: Map<String, TrackFavoriteState>,
    onToggleFavorite: (String, (FavoriteToggleResult) -> Unit) -> Unit,
) {
    when (state.category) {
        HomeCategoryKind.Favorites ->
            FavoritesCategoryResults(
                state = state,
                focusRestoreTarget = focusRestoreTarget,
                onFocusRestoreConsumed = onFocusRestoreConsumed,
                onOpenAlbum = onOpenAlbum,
                onPlayTracks = onPlayTracks,
                favoriteStates = favoriteStates,
                onToggleFavorite = onToggleFavorite,
            )
        HomeCategoryKind.Artists ->
            ArtistCategoryResults(
                artists = state.filteredArtists,
                focusRestoreTarget = focusRestoreTarget,
                onFocusRestoreConsumed = onFocusRestoreConsumed,
                onOpenArtist = onOpenArtist,
            )
        HomeCategoryKind.Albums,
        HomeCategoryKind.RecentlyPlayed,
        HomeCategoryKind.RecentlyAdded,
        ->
            AlbumCategoryResults(
                albums = state.filteredAlbums,
                focusRestoreTarget = focusRestoreTarget,
                onFocusRestoreConsumed = onFocusRestoreConsumed,
                onOpenAlbum = onOpenAlbum,
            )
        HomeCategoryKind.Playlists ->
            PlaylistCategoryResults(
                playlists = state.filteredPlaylists,
                focusRestoreTarget = focusRestoreTarget,
                onFocusRestoreConsumed = onFocusRestoreConsumed,
                onOpenPlaylist = onOpenPlaylist,
            )
    }
}

@Composable
@Suppress("CyclomaticComplexMethod")
private fun FavoritesCategoryResults(
    state: HomeCategoryUiState,
    focusRestoreTarget: BrowseFocusTarget?,
    onFocusRestoreConsumed: () -> Unit,
    onOpenAlbum: (String) -> Unit,
    onPlayTracks: (tracks: List<TrackSummary>, index: Int) -> Unit,
    favoriteStates: Map<String, TrackFavoriteState>,
    onToggleFavorite: (String, (FavoriteToggleResult) -> Unit) -> Unit,
) {
    val albums = state.filteredFavorites.albums
    val tracks =
        state.filteredFavorites.tracks.filter { track ->
            val favoriteState = favoriteStates[track.id] ?: TrackFavoriteState(isFavorite = false)
            favoriteState.isFavorite || favoriteState.isPending
        }
    val restoredAlbumFocusRequester = remember { FocusRequester() }
    val removalFocusRequester = remember { FocusRequester() }
    val listState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }
    var focusAfterRemovalId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(focusRestoreTarget, albums) {
        val targetIndex = albums.indexOfFirst { it.id == focusRestoreTarget?.id }
        if (targetIndex >= 0) {
            listState.scrollToItem(targetIndex + 1)
            withFrameNanos { }
            runCatching { restoredAlbumFocusRequester.requestFocus() }
            onFocusRestoreConsumed()
        }
    }

    LaunchedEffect(focusAfterRemovalId, tracks.map { it.id }) {
        val targetId = focusAfterRemovalId ?: return@LaunchedEffect
        if (tracks.any { it.id == targetId }) {
            withFrameNanos { }
            runCatching { removalFocusRequester.requestFocus() }
        }
    }

    if (albums.isEmpty() && tracks.isEmpty()) {
        EmptyCategoryResults(message = tr("No favorites match your search."))
        return
    }

    LazyColumn(
        state = listState,
        verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.m),
        contentPadding = PaddingValues(bottom = 48.dp),
    ) {
        if (albums.isNotEmpty()) {
            item { SectionTitle(title = tr("Albums")) }
            itemsIndexed(albums, key = { _, album -> album.id }) { index, album ->
                PremiumAlbumRow(
                    album = album,
                    onClick = { onOpenAlbum(album.id) },
                    modifier =
                        Modifier.boundaryLockedVerticalItem(
                            index = index,
                            lastIndex = if (tracks.isEmpty()) albums.lastIndex else Int.MAX_VALUE,
                        ).then(
                            if (album.id == focusRestoreTarget?.id) {
                                Modifier.focusRequester(restoredAlbumFocusRequester)
                            } else {
                                Modifier
                            },
                        ),
                )
            }
        }

        if (tracks.isNotEmpty()) {
            item { SectionTitle(title = tr("Tracks")) }
            itemsIndexed(tracks, key = { _, track -> track.id }) { index, track ->
                val favoriteState = favoriteStates[track.id] ?: TrackFavoriteState(isFavorite = false)
                PremiumListRow(
                    trackId = track.id,
                    downloadable = track,
                    downloadOrder = index,
                    title = track.title,
                    subtitle = "${track.artist} • ${track.album}",
                    trailing = formatTrackDuration(track.durationSec),
                    favoriteState = favoriteState,
                    onToggleFavorite = {
                        val nextFocusId = focusAfterFavoriteRemoval(tracks, track.id)
                        onToggleFavorite(track.id) { result ->
                            if (favoriteState.isFavorite && result == FavoriteToggleResult.Success) {
                                focusAfterRemovalId = nextFocusId
                            }
                        }
                    },
                    onClick = { onPlayTracks(tracks, index) },
                    showDivider = index != tracks.lastIndex,
                    rowFocusRequester =
                        removalFocusRequester.takeIf { track.id == focusAfterRemovalId },
                    modifier =
                        Modifier.boundaryLockedVerticalItem(
                            index = if (albums.isNotEmpty()) albums.size + index else index,
                            lastIndex = albums.size + tracks.lastIndex,
                        ),
                )
            }
        }
    }
}

@Composable
private fun ArtistCategoryResults(
    artists: List<ArtistSummary>,
    focusRestoreTarget: BrowseFocusTarget?,
    onFocusRestoreConsumed: () -> Unit,
    onOpenArtist: (String) -> Unit,
) {
    val restoredArtistFocusRequester = remember { FocusRequester() }
    val listState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }

    LaunchedEffect(focusRestoreTarget, artists) {
        val targetIndex = artists.indexOfFirst { it.id == focusRestoreTarget?.id }
        if (targetIndex >= 0) {
            listState.scrollToItem(targetIndex)
            withFrameNanos { }
            runCatching { restoredArtistFocusRequester.requestFocus() }
            onFocusRestoreConsumed()
        }
    }

    if (artists.isEmpty()) {
        EmptyCategoryResults(message = tr("No artists match your search."))
        return
    }

    LazyColumn(
        state = listState,
        verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.s),
        contentPadding = PaddingValues(bottom = 48.dp),
    ) {
        itemsIndexed(artists, key = { _, artist -> artist.id }) { index, artist ->
            PremiumArtistRow(
                artist = artist,
                onClick = { onOpenArtist(artist.id) },
                modifier =
                    Modifier.boundaryLockedVerticalItem(
                        index = index,
                        lastIndex = artists.lastIndex,
                    ).then(
                        if (artist.id == focusRestoreTarget?.id) {
                            Modifier.focusRequester(restoredArtistFocusRequester)
                        } else {
                            Modifier
                        },
                    ),
            )
        }
    }
}

@Composable
private fun AlbumCategoryResults(
    albums: List<AlbumSummary>,
    focusRestoreTarget: BrowseFocusTarget?,
    onFocusRestoreConsumed: () -> Unit,
    onOpenAlbum: (String) -> Unit,
) {
    val restoredAlbumFocusRequester = remember { FocusRequester() }
    val listState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }

    LaunchedEffect(focusRestoreTarget, albums) {
        val targetIndex = albums.indexOfFirst { it.id == focusRestoreTarget?.id }
        if (targetIndex >= 0) {
            listState.scrollToItem(targetIndex)
            withFrameNanos { }
            runCatching { restoredAlbumFocusRequester.requestFocus() }
            onFocusRestoreConsumed()
        }
    }

    if (albums.isEmpty()) {
        EmptyCategoryResults(message = tr("No albums match your search."))
        return
    }

    LazyColumn(
        state = listState,
        verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.s),
        contentPadding = PaddingValues(bottom = 48.dp),
    ) {
        itemsIndexed(albums, key = { _, album -> album.id }) { index, album ->
            PremiumAlbumRow(
                album = album,
                onClick = { onOpenAlbum(album.id) },
                modifier =
                    Modifier.boundaryLockedVerticalItem(
                        index = index,
                        lastIndex = albums.lastIndex,
                    ).then(
                        if (album.id == focusRestoreTarget?.id) {
                            Modifier.focusRequester(restoredAlbumFocusRequester)
                        } else {
                            Modifier
                        },
                    ),
            )
        }
    }
}

@Composable
private fun PlaylistCategoryResults(
    playlists: List<PlaylistSummary>,
    focusRestoreTarget: BrowseFocusTarget?,
    onFocusRestoreConsumed: () -> Unit,
    onOpenPlaylist: (String?) -> Unit,
) {
    val restoredPlaylistFocusRequester = remember { FocusRequester() }
    val listState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }

    LaunchedEffect(focusRestoreTarget, playlists) {
        val targetIndex = playlists.indexOfFirst { it.id == focusRestoreTarget?.id }
        if (targetIndex >= 0) {
            listState.scrollToItem(targetIndex)
            withFrameNanos { }
            runCatching { restoredPlaylistFocusRequester.requestFocus() }
            onFocusRestoreConsumed()
        }
    }

    if (playlists.isEmpty()) {
        EmptyCategoryResults(message = tr("No playlists match your search."))
        return
    }

    LazyColumn(
        state = listState,
        verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.s),
        contentPadding = PaddingValues(bottom = 48.dp),
    ) {
        itemsIndexed(playlists, key = { _, playlist -> playlist.id }) { index, playlist ->
            PremiumPlaylistRow(
                playlist = playlist,
                onClick = { onOpenPlaylist(playlist.id) },
                modifier =
                    Modifier.boundaryLockedVerticalItem(
                        index = index,
                        lastIndex = playlists.lastIndex,
                    ).then(
                        if (playlist.id == focusRestoreTarget?.id) {
                            Modifier.focusRequester(restoredPlaylistFocusRequester)
                        } else {
                            Modifier
                        },
                    ),
            )
        }
    }
}

@Composable
private fun EmptyCategoryResults(message: String) {
    Box(
        modifier =
            Modifier
                .semantics { liveRegion = LiveRegionMode.Polite }
                .fillMaxWidth()
                .clip(TuneFlowShapes.panel)
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.66f))
                .padding(TuneFlowSpacing.m),
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun searchPlaceholderFor(category: HomeCategoryKind): String {
    return when (category) {
        HomeCategoryKind.Favorites -> tr("Album, artist, or track")
        HomeCategoryKind.Artists -> tr("Artist name")
        HomeCategoryKind.Albums,
        HomeCategoryKind.RecentlyPlayed,
        HomeCategoryKind.RecentlyAdded,
        -> tr("Album or artist")
        HomeCategoryKind.Playlists -> tr("Playlist name")
    }
}

private fun BrowseFocusTarget.matches(category: HomeCategoryKind): Boolean =
    when (category) {
        HomeCategoryKind.Favorites,
        HomeCategoryKind.Albums,
        HomeCategoryKind.RecentlyPlayed,
        HomeCategoryKind.RecentlyAdded,
        -> kind == BrowseFocusTargetKind.Album
        HomeCategoryKind.Artists -> kind == BrowseFocusTargetKind.Artist
        HomeCategoryKind.Playlists -> kind == BrowseFocusTargetKind.Playlist
    }

private fun HomeCategoryUiState.containsFocusTarget(target: BrowseFocusTarget): Boolean =
    when (category) {
        HomeCategoryKind.Favorites -> filteredFavorites.albums.any { it.id == target.id }
        HomeCategoryKind.Artists -> filteredArtists.any { it.id == target.id }
        HomeCategoryKind.Albums,
        HomeCategoryKind.RecentlyPlayed,
        HomeCategoryKind.RecentlyAdded,
        -> filteredAlbums.any { it.id == target.id }
        HomeCategoryKind.Playlists -> filteredPlaylists.any { it.id == target.id }
    }

@Composable
private fun PremiumArtistRow(
    artist: ArtistSummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FocusScaleCard(
        modifier =
            modifier
                .fillMaxWidth()
                .semantics(mergeDescendants = true) {
                    role = Role.Button
                    contentDescription =
                        tr("Artist: {0}, {1}", artist.name, trCount(artist.albumCount, "{0} album", "{0} albums"))
                },
        shape = TuneFlowShapes.row,
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.s),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier =
                    Modifier
                        .size(width = 92.dp, height = 68.dp)
                        .clip(TuneFlowShapes.artwork)
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.66f)),
            ) {
                TuneFlowArtwork(
                    model = artist.artUrl,
                    contentDescription = null,
                    width = 92.dp,
                    height = 68.dp,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    placeholderText = artist.name,
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xxs),
            ) {
                Text(
                    text = artist.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = trCount(artist.albumCount, "{0} album", "{0} albums"),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun PremiumAlbumRow(
    album: AlbumSummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FocusScaleCard(
        modifier =
            modifier
                .fillMaxWidth()
                .semantics(mergeDescendants = true) {
                    role = Role.Button
                    contentDescription = tr("Album: {0} by {1}", album.title, album.artist)
                },
        shape = TuneFlowShapes.row,
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.s),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier =
                    Modifier
                        .size(68.dp)
                        .clip(TuneFlowShapes.artwork)
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.66f)),
            ) {
                TuneFlowArtwork(
                    model = album.artUrl,
                    contentDescription = null,
                    width = 68.dp,
                    height = 68.dp,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    placeholderText = album.title,
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xxs),
            ) {
                Text(
                    text = album.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = album.artist,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun PremiumPlaylistRow(
    playlist: PlaylistSummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerModifier: Modifier = Modifier,
    isCurrentlyPlaying: Boolean = false,
    isPlaying: Boolean = false,
    isFavorite: Boolean? = null,
    onToggleFavorite: () -> Unit = {},
) {
    val rowBodyFocusRequester = remember(playlist.id) { FocusRequester() }
    val favoriteFocusRequester = remember(playlist.id) { FocusRequester() }

    Row(
        modifier = containerModifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FocusScaleCard(
            modifier =
                Modifier
                    .weight(1f)
                    .focusRequester(rowBodyFocusRequester)
                    .then(modifier)
                    .semantics(mergeDescendants = true) {
                        role = Role.Button
                        contentDescription =
                            tr(
                                "Playlist: {0}, {1}, {2}",
                                playlist.name,
                                trCount(playlist.songCount, "{0} track", "{0} tracks"),
                                formatTotalDuration(playlist.durationSec),
                            )
                    }
                    .onPreviewKeyEvent { event ->
                        if (
                            isFavorite != null &&
                            event.type == KeyEventType.KeyDown &&
                            event.key == Key.DirectionRight
                        ) {
                            favoriteFocusRequester.requestFocus()
                            true
                        } else {
                            false
                        }
                    },
            shape = TuneFlowShapes.row,
            onClick = onClick,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.s),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PlaylistArtworkGrid(
                    artUrls = playlist.artUrls,
                    label = playlist.name,
                    modifier =
                        Modifier
                            .size(58.dp)
                            .clip(TuneFlowShapes.artwork),
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xxs),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xs),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (isCurrentlyPlaying) CurrentlyPlayingIndicator(isPlaying = isPlaying)
                        Text(
                            text = playlist.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text =
                            tr(
                                "{0} • {1}",
                                trCount(playlist.songCount, "{0} track", "{0} tracks"),
                                formatTotalDuration(playlist.durationSec),
                            ),
                        style = MaterialTheme.typography.bodyMedium,
                        color =
                            if (isCurrentlyPlaying) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                    )
                }
            }
        }

        isFavorite?.let {
            PlaylistFavoriteButton(
                isFavorite = it,
                contentDescription =
                    if (it) {
                        tr("Remove {0} from favorites", playlist.name)
                    } else {
                        tr("Add {0} to favorites", playlist.name)
                    },
                onClick = onToggleFavorite,
                modifier =
                    Modifier
                        .size(48.dp)
                        .focusRequester(favoriteFocusRequester)
                        .onPreviewKeyEvent { event ->
                            if (
                                event.type == KeyEventType.KeyDown &&
                                event.key == Key.DirectionLeft
                            ) {
                                rowBodyFocusRequester.requestFocus()
                                true
                            } else {
                                false
                            }
                        },
            )
        }
    }
}

@Composable
private fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    label: @Composable () -> Unit,
    placeholder: @Composable () -> Unit,
    editing: Boolean,
    onEditingChange: (Boolean) -> Unit,
    requestFocusOnDisplay: Boolean = false,
    onRequestFocusConsumed: () -> Unit = {},
    displayFocusRequesterOverride: FocusRequester? = null,
    emptyDisplayText: String = tr("Artist, album, or track"),
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val editFocusRequester = remember { FocusRequester() }
    val defaultDisplayFocusRequester = remember { FocusRequester() }
    val displayFocusRequester = displayFocusRequesterOverride ?: defaultDisplayFocusRequester
    var focused by remember { mutableStateOf(false) }
    var restoreDisplayFocus by remember { mutableStateOf(false) }
    var pendingExitDirection by remember { mutableStateOf<FocusDirection?>(null) }

    fun stopEditing(direction: FocusDirection? = null) {
        keyboardController?.hide()
        focusManager.clearFocus(force = true)
        pendingExitDirection = direction
        restoreDisplayFocus = true
        onEditingChange(false)
    }

    SearchFieldFocusEffect(
        editing = editing,
        restoreDisplayFocus = restoreDisplayFocus,
        editFocusRequester = editFocusRequester,
        displayFocusRequester = displayFocusRequester,
        keyboardController = keyboardController,
        focusManager = focusManager,
        pendingExitDirection = pendingExitDirection,
        onRestoreConsumed = {
            pendingExitDirection = null
            restoreDisplayFocus = false
        },
    )

    LaunchedEffect(requestFocusOnDisplay, editing) {
        if (requestFocusOnDisplay && !editing) {
            displayFocusRequester.requestFocus()
            onRequestFocusConsumed()
        }
    }

    if (editing) {
        EditingSearchField(
            value = value,
            onValueChange = onValueChange,
            label = label,
            placeholder = placeholder,
            focusRequester = editFocusRequester,
            onKeyExit = ::stopEditing,
            modifier = modifier,
        )
    } else {
        SearchDisplayField(
            value = value,
            label = label,
            focused = focused,
            focusRequester = displayFocusRequester,
            onFocusedChange = { focused = it },
            onClick = { onEditingChange(true) },
            emptyDisplayText = emptyDisplayText,
            modifier = modifier,
        )
    }
}

@Composable
private fun SearchFieldFocusEffect(
    editing: Boolean,
    restoreDisplayFocus: Boolean,
    editFocusRequester: FocusRequester,
    displayFocusRequester: FocusRequester,
    keyboardController: androidx.compose.ui.platform.SoftwareKeyboardController?,
    focusManager: androidx.compose.ui.focus.FocusManager,
    pendingExitDirection: FocusDirection?,
    onRestoreConsumed: () -> Unit,
) {
    LaunchedEffect(editing, restoreDisplayFocus, pendingExitDirection) {
        when {
            editing -> {
                editFocusRequester.requestFocus()
                keyboardController?.show()
            }
            restoreDisplayFocus -> {
                displayFocusRequester.requestFocus()
                pendingExitDirection?.let { focusManager.moveFocus(it) }
                onRestoreConsumed()
            }
        }
    }
}

@Composable
private fun EditingSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    label: @Composable () -> Unit,
    placeholder: @Composable () -> Unit,
    focusRequester: FocusRequester,
    onKeyExit: (FocusDirection?) -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = label,
        placeholder = placeholder,
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
        keyboardOptions = KeyboardOptions.Default,
        visualTransformation = VisualTransformation.None,
        shape = TuneFlowShapes.field,
        modifier =
            modifier
                .fillMaxWidth()
                .focusRequester(focusRequester)
                .onPreviewKeyEvent {
                    if (it.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false

                    when {
                        it.key == Key.Back -> {
                            onKeyExit(null)
                            true
                        }
                        searchFieldFocusDirection(it.key) != null -> {
                            onKeyExit(searchFieldFocusDirection(it.key))
                            true
                        }
                        else -> false
                    }
                },
        colors = searchFieldColors(),
    )
}

@Composable
private fun SearchDisplayField(
    value: String,
    label: @Composable () -> Unit,
    focused: Boolean,
    focusRequester: FocusRequester,
    onFocusedChange: (Boolean) -> Unit,
    onClick: () -> Unit,
    emptyDisplayText: String,
    modifier: Modifier = Modifier,
) {
    val scale =
        animateTuneFlowFocusScale(
            focused = focused,
            focusedScale = LocalTuneFlowMotion.current.fieldFocusScale,
            label = "search-display-focus",
        )
    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .focusRequester(focusRequester)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .clip(TuneFlowShapes.field)
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.34f))
                .focusOutline(focused, TuneFlowShapes.field, restingColor = MaterialTheme.colorScheme.outline)
                .onFocusChanged { onFocusedChange(it.hasFocus) }
                .focusable()
                .clickable(onClick = onClick)
                .padding(horizontal = TuneFlowSpacing.m, vertical = TuneFlowSpacing.s),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xxs)) {
            Box { label() }
            Text(
                text = if (value.isNotBlank()) value else emptyDisplayText,
                style = MaterialTheme.typography.bodyLarge,
                color =
                    if (value.isNotBlank()) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun Modifier.boundaryLockedVerticalItem(
    index: Int,
    lastIndex: Int,
): Modifier =
    onPreviewKeyEvent { event ->
        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false

        when {
            event.key == Key.DirectionUp && index == 0 -> true
            event.key == Key.DirectionDown && index == lastIndex -> true
            else -> false
        }
    }

private fun searchFieldFocusDirection(key: Key): FocusDirection? {
    return when (key) {
        Key.DirectionUp -> FocusDirection.Up
        Key.DirectionDown -> FocusDirection.Down
        Key.DirectionLeft -> FocusDirection.Left
        Key.DirectionRight -> FocusDirection.Right
        else -> null
    }
}

@Composable
private fun searchFieldColors() =
    OutlinedTextFieldDefaults.colors(
        focusedBorderColor = TuneFlowFocusColor,
        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
        focusedLabelColor = MaterialTheme.colorScheme.primary,
        unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
        focusedTextColor = MaterialTheme.colorScheme.onSurface,
        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.58f),
        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.34f),
    )

@Composable
private fun SearchArtistCard(
    artist: ArtistSummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FocusScaleCard(
        modifier =
            modifier
                .width(172.dp)
                .semantics(mergeDescendants = true) {
                    role = Role.Button
                    contentDescription = tr("Artist: {0}", artist.name)
                },
        onClick = onClick,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xs),
        ) {
            Box(
                modifier =
                    Modifier
                        .size(148.dp)
                        .clip(TuneFlowShapes.avatar)
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.82f)),
            ) {
                TuneFlowArtwork(
                    model = artist.artUrl,
                    contentDescription = null,
                    width = 148.dp,
                    height = 148.dp,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    placeholderText = artist.name,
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
}

@Composable
private fun PremiumAlbumCard(
    album: AlbumSummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showYear: Boolean = false,
    /** The card takes the width of its grid cell, with a square cover. */
    fillCell: Boolean = false,
) {
    val artworkSize = if (LocalPortraitScreen.current) 160.dp else 196.dp
    val year = album.year.takeIf { showYear }
    val subtitle = if (year != null) "${album.artist} · $year" else album.artist
    FocusScaleCard(
        modifier =
            modifier
                .then(if (fillCell) Modifier.fillMaxWidth() else Modifier.width(artworkSize))
                .semantics(mergeDescendants = true) {
                    role = Role.Button
                    contentDescription =
                        tr("Album: {0} by {1}", album.title, album.artist) + (year?.let { ", $it" } ?: "")
                },
        onClick = onClick,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.s)) {
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .then(if (fillCell) Modifier.aspectRatio(1f) else Modifier.height(artworkSize))
                        .clip(TuneFlowShapes.artwork)
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.82f)),
            ) {
                TuneFlowArtwork(
                    model = album.artUrl,
                    contentDescription = null,
                    width = 196.dp,
                    height = 196.dp,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    placeholderText = album.title,
                    fullPlaceholderText = true,
                )
            }
            Text(
                text = album.title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun PremiumListRow(
    trackId: String,
    title: String,
    subtitle: String,
    trailing: String? = null,
    leadingContent: (@Composable () -> Unit)? = null,
    favoriteState: TrackFavoriteState,
    onToggleFavorite: () -> Unit,
    onClick: () -> Unit,
    showDivider: Boolean,
    rowFocusRequester: FocusRequester? = null,
    modifier: Modifier = Modifier,
    /** Given where the track can be downloaded from its row. */
    downloadable: TrackSummary? = null,
    downloadOrder: Int = 0,
) {
    val rowBodyFocusRequester = remember(trackId) { FocusRequester() }
    val favoriteFocusRequester = remember(trackId) { FocusRequester() }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TuneFlowTrackRow(
            modifier =
                Modifier
                    .weight(1f)
                    .focusRequester(rowBodyFocusRequester)
                    .then(rowFocusRequester?.let { Modifier.focusRequester(it) } ?: Modifier)
                    .semantics(mergeDescendants = true) {
                        role = Role.Button
                        contentDescription =
                            tr("Track: {0} by {1}", title, subtitle) + if (trailing != null) ", $trailing" else ""
                    }
                    .onPreviewKeyEvent { event ->
                        if (
                            event.type == KeyEventType.KeyDown &&
                            event.key == Key.DirectionRight &&
                            trackRowFocusDestination(
                                TrackRowFocusTarget.RowBody,
                                HorizontalFocusDirection.Right,
                            ) == TrackRowFocusTarget.FavoriteButton
                        ) {
                            favoriteFocusRequester.requestFocus()
                            true
                        } else {
                            false
                        }
                    },
            showDivider = showDivider,
            onClick = onClick,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (leadingContent != null) {
                    leadingContent()
                    Spacer(modifier = Modifier.width(TuneFlowSpacing.xs))
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xxs),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (trailing != null) {
                    Spacer(modifier = Modifier.width(TuneFlowSpacing.m))
                    Text(
                        text = trailing,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        if (downloadable != null) {
            TrackDownloadButton(track = downloadable, order = downloadOrder)
        }
        TrackFavoriteButton(
            isFavorite = favoriteState.isFavorite,
            isPending = favoriteState.isPending,
            onClick = onToggleFavorite,
            modifier =
                Modifier
                    .focusRequester(favoriteFocusRequester)
                    .onPreviewKeyEvent { event ->
                        if (
                            event.type == KeyEventType.KeyDown &&
                            event.key == Key.DirectionLeft &&
                            trackRowFocusDestination(
                                TrackRowFocusTarget.FavoriteButton,
                                HorizontalFocusDirection.Left,
                            ) == TrackRowFocusTarget.RowBody
                        ) {
                            rowBodyFocusRequester.requestFocus()
                            true
                        } else {
                            false
                        }
                    },
        )
    }
}

internal fun focusAfterFavoriteRemoval(
    tracks: List<TrackSummary>,
    removedTrackId: String,
): String? {
    val removedIndex = tracks.indexOfFirst { it.id == removedTrackId }
    if (removedIndex < 0) return null
    return tracks.getOrNull(removedIndex + 1)?.id ?: tracks.getOrNull(removedIndex - 1)?.id
}

internal fun resolveCurrentPlaylistId(
    playlists: List<PlaylistSummary>,
    currentPlaylistId: String?,
    currentPlaylistName: String?,
): String? {
    val exactId = currentPlaylistId?.takeIf { id -> playlists.any { it.id == id } }
    val normalizedName = currentPlaylistName?.trim()?.takeIf(String::isNotEmpty)
    return exactId ?: normalizedName?.let { name ->
        playlists.firstOrNull { it.name.equals(name, ignoreCase = true) }?.id
    }
}

internal fun playlistRowsForDisplay(
    playlists: List<PlaylistSummary>,
    query: String,
    favoritePlaylistIds: Set<String>,
    favoritesOnly: Boolean,
    currentPlaylistId: String?,
    recentPlaylistIds: List<String> = emptyList(),
): List<PlaylistSummary> {
    val normalizedQuery = query.trim()
    val filtered =
        playlists.filter { playlist ->
            (!favoritesOnly || playlist.id in favoritePlaylistIds) &&
                (normalizedQuery.isEmpty() || playlist.name.contains(normalizedQuery, ignoreCase = true))
        }
    val orderedIds = (listOfNotNull(currentPlaylistId) + recentPlaylistIds).distinct()
    if (orderedIds.isEmpty()) return filtered

    val playlistsById = filtered.associateBy(PlaylistSummary::id)
    val used = orderedIds.mapNotNull(playlistsById::get)
    val usedIds = used.mapTo(mutableSetOf(), PlaylistSummary::id)
    return used + filtered.filterNot { it.id in usedIds }
}

@Composable
private fun PlaylistFavoriteButton(
    isFavorite: Boolean,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier.size(48.dp),
) {
    TuneFlowActionSurface(
        onClick = onClick,
        modifier =
            modifier.semantics {
                role = Role.Button
                this.contentDescription = contentDescription
                stateDescription = if (isFavorite) tr("Selected") else tr("Not selected")
            },
        selected = isFavorite,
        contentPadding = PaddingValues(0.dp),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = if (isFavorite) TuneFlowIcons.Star else TuneFlowIcons.StarOutline,
            contentDescription = null,
            modifier = Modifier.size(26.dp),
            tint =
                if (isFavorite) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
        )
    }
}

/** A small round cross beside a recent search: forgets that one search. */
@Composable
private fun RemoveRecentQueryButton(
    query: String,
    onClick: () -> Unit,
) {
    TuneFlowActionSurface(
        onClick = onClick,
        shape = CircleShape,
        contentPadding = PaddingValues(TuneFlowSpacing.xs),
        modifier =
            Modifier.semantics {
                role = Role.Button
                contentDescription = tr("Remove {0} from recent searches", query)
            },
    ) {
        Icon(
            imageVector = TuneFlowIcons.Close,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun PremiumChip(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FocusScaleCard(
        modifier =
            modifier
                .width(172.dp)
                .semantics {
                    role = Role.Button
                    contentDescription = label
                },
        shape = TuneFlowShapes.badge,
        onClick = onClick,
    ) {
        Box(modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp), contentAlignment = Alignment.CenterStart) {
            Text(
                text = label,
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun PlaylistArtworkGrid(
    artUrls: List<String>,
    label: String,
    modifier: Modifier = Modifier,
) {
    val collage =
        when {
            artUrls.isEmpty() -> List(4) { null }
            artUrls.size >= 4 -> artUrls.take(4)
            else -> List(4) { index -> artUrls[index % artUrls.size] }
        }

    Column(
        modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        for (rowIndex in 0 until 2) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                for (columnIndex in 0 until 2) {
                    val artUrl = collage[rowIndex * 2 + columnIndex]
                    Box(
                        modifier =
                            Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        TuneFlowArtwork(
                            model = artUrl,
                            contentDescription = null,
                            width = 58.dp,
                            height = 58.dp,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                            placeholderText = label,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.headlineSmall,
        color = MaterialTheme.colorScheme.onSurface,
    )
}

@Composable
private fun BrowseActionButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    content: @Composable () -> Unit,
) {
    TuneFlowActionSurface(
        modifier =
            modifier.semantics {
                role = Role.Button
                if (contentDescription != null) {
                    this.contentDescription = contentDescription
                }
            },
        accent = true,
        contentPadding = TuneFlowButtonPadding.standard,
        onClick = onClick,
    ) {
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.material3.LocalContentColor provides MaterialTheme.colorScheme.onPrimary,
        ) {
            content()
        }
    }
}

@Composable
private fun BrowsePlayIcon(modifier: Modifier = Modifier) {
    BrowseActionIcon(
        icon = TuneFlowIcons.Play,
        contentDescription = tr("Play"),
        modifier = modifier,
    )
}

@Composable
private fun BrowsePauseIcon(modifier: Modifier = Modifier) {
    BrowseActionIcon(
        icon = TuneFlowIcons.Pause,
        contentDescription = tr("Pause"),
        modifier = modifier,
    )
}

@Composable
private fun BrowseShuffleIcon(modifier: Modifier = Modifier) {
    BrowseActionIcon(
        icon = TuneFlowIcons.Shuffle,
        contentDescription = tr("Shuffle"),
        modifier = modifier,
    )
}

@Composable
private fun BrowseActionIcon(
    icon: ImageVector,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    Icon(
        imageVector = icon,
        contentDescription = contentDescription,
        modifier = modifier.size(28.dp),
    )
}

@Composable
private fun AlbumGridLoadingMoreCard() {
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(240.dp)
                .clip(TuneFlowShapes.card)
                .shimmerEffect(),
    )
}

@Composable
private fun AlbumCardSkeleton(fillCell: Boolean = false) {
    Column(
        modifier = if (fillCell) Modifier.fillMaxWidth() else Modifier.width(196.dp),
        verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.s),
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .then(if (fillCell) Modifier.aspectRatio(1f) else Modifier.height(196.dp))
                    .clip(TuneFlowShapes.artwork)
                    .shimmerEffect(),
        )
        Box(
            modifier =
                Modifier
                    .fillMaxWidth(0.8f)
                    .height(16.dp)
                    .clip(TuneFlowShapes.field)
                    .shimmerEffect(),
        )
        Box(
            modifier =
                Modifier
                    .fillMaxWidth(0.5f)
                    .height(14.dp)
                    .clip(TuneFlowShapes.field)
                    .shimmerEffect(),
        )
    }
}

@Composable
private fun DetailArtworkSkeleton(
    modifier: Modifier = Modifier,
    artworkWidth: androidx.compose.ui.unit.Dp,
    artworkHeight: androidx.compose.ui.unit.Dp,
) {
    Box(
        modifier =
            modifier
                .clip(TuneFlowShapes.container)
                .shimmerEffect(),
    ) {
        Box(
            modifier =
                Modifier
                    .width(artworkWidth)
                    .height(artworkHeight)
                    .clip(TuneFlowShapes.artwork)
                    .shimmerEffect()
                    .align(Alignment.TopCenter),
        )
    }
}

@Composable
private fun TextLineSkeleton(
    widthFraction: Float,
    height: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier =
            modifier
                .fillMaxWidth(widthFraction)
                .height(height)
                .clip(TuneFlowShapes.field)
                .shimmerEffect(),
    )
}

@Composable
private fun ActionButtonSkeleton() {
    Box(
        modifier =
            Modifier
                .width(72.dp)
                .height(48.dp)
                .clip(TuneFlowShapes.button)
                .shimmerEffect(),
    )
}

@Composable
private fun ListRowSkeleton() {
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(72.dp)
                .clip(TuneFlowShapes.row)
                .shimmerEffect(),
    )
}

@Composable
private fun ChipSkeleton() {
    Box(
        modifier =
            Modifier
                .width(172.dp)
                .height(56.dp)
                .clip(TuneFlowShapes.badge)
                .shimmerEffect(),
    )
}

@Composable
private fun AlbumDetailSkeleton(modifier: Modifier = Modifier) {
    if (LocalPortraitScreen.current) {
        Column(
            modifier = modifier.fillMaxSize().semantics { liveRegion = LiveRegionMode.Polite },
            verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.s),
        ) {
            TextLineSkeleton(widthFraction = 0.7f, height = 34.dp)
            TextLineSkeleton(widthFraction = 0.5f, height = 28.dp)
            repeat(6) { ListRowSkeleton() }
        }
        return
    }
    Row(
        modifier =
            modifier
                .fillMaxSize()
                .semantics { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.l),
    ) {
        DetailArtworkSkeleton(
            modifier =
                Modifier
                    .width(292.dp)
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.66f), TuneFlowShapes.container)
                    .padding(TuneFlowSpacing.m),
            artworkWidth = 260.dp,
            artworkHeight = 248.dp,
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.m),
        ) {
            TextLineSkeleton(widthFraction = 0.52f, height = 34.dp)
            TextLineSkeleton(widthFraction = 0.34f, height = 28.dp)
            Row(horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.s)) {
                ActionButtonSkeleton()
                ActionButtonSkeleton()
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xs),
                contentPadding = PaddingValues(bottom = 32.dp),
            ) {
                items(8) {
                    ListRowSkeleton()
                }
            }
        }
    }
}

@Composable
private fun ArtistDetailSkeleton(modifier: Modifier = Modifier) {
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .semantics { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.s),
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(100.dp)
                    .clip(TuneFlowShapes.container)
                    .shimmerEffect(),
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.s)) {
            items(6) {
                Box(
                    modifier =
                        Modifier
                            .size(artistTileSize())
                            .clip(TuneFlowShapes.artwork)
                            .shimmerEffect(),
                )
            }
        }
    }
}

@Composable
private fun PlaylistListSkeleton() {
    LazyColumn(
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.s),
        contentPadding = PaddingValues(bottom = 32.dp),
    ) {
        items(8) {
            ListRowSkeleton()
        }
    }
}

@Composable
private fun SearchResultsSkeleton() {
    LazyColumn(
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.l),
        contentPadding = PaddingValues(bottom = 48.dp),
    ) {
        item { SectionTitle(title = tr("Suggestions")) }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.s)) {
                items(4) {
                    ChipSkeleton()
                }
            }
        }
        item { SectionTitle(title = tr("Albums")) }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.s)) {
                items(5) {
                    AlbumCardSkeleton()
                }
            }
        }
        item { SectionTitle(title = tr("Tracks")) }
        items(6) {
            ListRowSkeleton()
        }
    }
}

@Composable
private fun ErrorState(
    modifier: Modifier = Modifier,
    message: String,
) {
    Box(
        modifier =
            modifier
                .fillMaxSize()
                .semantics { liveRegion = LiveRegionMode.Assertive },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = trMessage(message),
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.titleMedium,
        )
    }
}
