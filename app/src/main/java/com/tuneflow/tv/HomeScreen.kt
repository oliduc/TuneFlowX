@file:Suppress("TooManyFunctions")

package com.tuneflow.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tuneflow.core.design.ArtworkPlaceholder
import com.tuneflow.core.design.InitialFocusEffect
import com.tuneflow.core.design.LocalCompactScreen
import com.tuneflow.core.design.LocalPortraitScreen
import com.tuneflow.core.design.TuneFlowActionSurface
import com.tuneflow.core.design.TuneFlowArtwork
import com.tuneflow.core.design.TuneFlowChromeColors
import com.tuneflow.core.design.TuneFlowFocusableCard
import com.tuneflow.core.design.TuneFlowShapes
import com.tuneflow.core.design.TuneFlowSpacing
import com.tuneflow.core.design.compactOr
import com.tuneflow.core.design.tr
import com.tuneflow.core.design.trCount
import com.tuneflow.core.design.trMessage
import com.tuneflow.core.network.AlbumSummary
import com.tuneflow.core.network.ArtistSummary
import com.tuneflow.core.network.FavoritesBundle
import com.tuneflow.core.network.PlaylistSummary
import com.tuneflow.core.network.TrackFavoriteState
import com.tuneflow.core.network.TrackFavoriteStore
import com.tuneflow.core.network.TrackSummary
import com.tuneflow.core.player.PlaybackQueue
import com.tuneflow.feature.browse.BrowseFocusTarget
import com.tuneflow.feature.browse.BrowseFocusTargetKind
import com.tuneflow.feature.browse.HomeCategoryKind
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import android.view.KeyEvent as AndroidKeyEvent

private val COMPACT_COVER = 124.dp
private const val LOAD_MORE_MARGIN = 3

@Composable
@Suppress("CyclomaticComplexMethod")
fun HomeScreen(
    viewModel: HomeViewModel,
    favoriteStore: TrackFavoriteStore,
    playbackQueue: PlaybackQueue,
    focusRestoreTarget: BrowseFocusTarget? = null,
    onFocusRestoreConsumed: () -> Unit = {},
    onOpenAlbum: (String) -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenHomeCategory: (HomeCategoryKind) -> Unit,
    onOpenAlbums: () -> Unit,
    onOpenPlaylists: (String?) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenNowPlaying: () -> Unit,
    onPlayTracks: (List<TrackSummary>, Int) -> Unit,
    onShuffleLibrary: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val favoriteStates by favoriteStore.states.collectAsStateWithLifecycle()
    val homeListState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }
    val favoritesRowState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }
    val recentlyPlayedRowState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }
    val recentlyAddedRowState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }
    val artistsRowState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }
    val albumsRowState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }
    val playlistsRowState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }
    val initialFocusRequester = remember { FocusRequester() }
    val restoredItemFocusRequester = remember { FocusRequester() }
    val visibleFavorites =
        state.favorites.copy(
            tracks =
                state.favorites.tracks.filter { track ->
                    val favoriteState = favoriteStates[track.id] ?: TrackFavoriteState(isFavorite = false)
                    favoriteState.isFavorite || favoriteState.isPending
                },
        )

    InitialFocusEffect(
        focusRequester = initialFocusRequester,
        targetAvailable = true,
        restorationPending = focusRestoreTarget != null,
    )

    LaunchedEffect(homeListState, viewModel, state.rails) {
        snapshotFlow { homeListState.layoutInfo.visibleItemsInfo.map { it.key } }
            .distinctUntilChanged()
            .collect { keys ->
                HomeCategoryKind.entries.forEach { category ->
                    val rowKey =
                        when (category) {
                            HomeCategoryKind.RecentlyPlayed -> "recently-played-row"
                            HomeCategoryKind.RecentlyAdded -> "recently-added-row"
                            else -> "${category.name.lowercase()}-row"
                        }
                    if (rowKey in keys) viewModel.loadRail(category)
                }
            }
    }

    val compact = LocalCompactScreen.current
    LaunchedEffect(focusRestoreTarget, state) {
        val target = focusRestoreTarget ?: return@LaunchedEffect
        val location = state.copy(favorites = visibleFavorites).focusLocation(target)
        if (location == null) {
            val categories =
                when (target.kind) {
                    BrowseFocusTargetKind.Album ->
                        listOf(
                            HomeCategoryKind.Favorites,
                            HomeCategoryKind.RecentlyPlayed,
                            HomeCategoryKind.RecentlyAdded,
                            HomeCategoryKind.Albums,
                        )
                    BrowseFocusTargetKind.Artist -> listOf(HomeCategoryKind.Artists)
                    BrowseFocusTargetKind.Playlist -> listOf(HomeCategoryKind.Playlists)
                    BrowseFocusTargetKind.HomeCategory -> emptyList()
                }
            val pending = categories.filter { !state.rail(it).isLoaded && state.rail(it).error == null }
            pending.forEach(viewModel::loadRail)
            if (pending.isNotEmpty()) return@LaunchedEffect
            runCatching { initialFocusRequester.requestFocus() }
            onFocusRestoreConsumed()
            return@LaunchedEffect
        }
        if (compact && target.kind == BrowseFocusTargetKind.HomeCategory) {
            // The "Show all" button is in the heading, and a touch screen needs no highlight on it.
            homeListState.scrollToItem(location.sectionRowIndex - 1)
            onFocusRestoreConsumed()
            return@LaunchedEffect
        }
        homeListState.scrollToItem(location.sectionRowIndex)
        val rowState =
            when (location.category) {
                HomeCategoryKind.Favorites -> favoritesRowState
                HomeCategoryKind.RecentlyPlayed -> recentlyPlayedRowState
                HomeCategoryKind.RecentlyAdded -> recentlyAddedRowState
                HomeCategoryKind.Artists -> artistsRowState
                HomeCategoryKind.Albums -> albumsRowState
                HomeCategoryKind.Playlists -> playlistsRowState
            }
        rowState.scrollToItem(location.rowItemIndex)
        withFrameNanos { }
        runCatching { restoredItemFocusRequester.requestFocus() }
        onFocusRestoreConsumed()
    }

    LaunchedEffect(state.shuffleError) {
        if (state.shuffleError != null) {
            delay(4000L)
            viewModel.clearShuffleError()
        }
    }

    LazyColumn(
        state = homeListState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(compactOr(6.dp, 18.dp)),
    ) {
        item(key = "hero") {
            TuneFlowChromeColors {
                HomeHero(
                    playbackQueue = playbackQueue,
                    onPrimaryAction = if (playbackQueue.items.isNotEmpty()) onOpenNowPlaying else onOpenSearch,
                    onSecondaryAction = onOpenAlbums,
                    onShuffleLibrary = onShuffleLibrary,
                    isShuffling = state.isShufflingLibrary,
                    primaryActionModifier = Modifier.focusRequester(initialFocusRequester),
                )
            }
        }

        if (state.shuffleError != null) {
            item(key = "shuffle-error") {
                FavoriteFeedbackBanner(
                    message = state.shuffleError?.let { trMessage(it) },
                    modifier = Modifier.padding(horizontal = TuneFlowSpacing.l),
                )
            }
        }

        item(key = "favorites-heading") {
            SectionHeading(tr("Favorites")) { onOpenHomeCategory(HomeCategoryKind.Favorites) }
        }
        item(key = "favorites-row") {
            FavoriteRail(
                favorites = visibleFavorites,
                listState = favoritesRowState,
                focusRestoreTarget = focusRestoreTarget,
                restoredItemFocusRequester = restoredItemFocusRequester,
                onOpenAlbum = onOpenAlbum,
                onPlayTrack = { track -> onPlayTracks(listOf(track), 0) },
                onShowAll = { onOpenHomeCategory(HomeCategoryKind.Favorites) },
                hasMore = state.rail(HomeCategoryKind.Favorites).hasMore,
                isLoading = state.rail(HomeCategoryKind.Favorites).isLoading,
                onLoadMore = { viewModel.loadMoreRail(HomeCategoryKind.Favorites) },
                showAllModifier =
                    showAllFocusModifier(
                        target = focusRestoreTarget,
                        category = HomeCategoryKind.Favorites,
                        focusRequester = restoredItemFocusRequester,
                    ),
            )
        }

        item(key = "favorites-status") {
            HomeRailFeedback(
                rail = state.rail(HomeCategoryKind.Favorites),
                isEmpty = visibleFavorites.albums.isEmpty() && visibleFavorites.tracks.isEmpty(),
                emptyMessage = tr("No favorite albums or tracks."),
            ) {
                viewModel.loadMoreRail(HomeCategoryKind.Favorites)
            }
        }

        item(key = "recently-played-heading") {
            SectionHeading(tr("Recently Played")) { onOpenHomeCategory(HomeCategoryKind.RecentlyPlayed) }
        }
        item(key = "recently-played-row") {
            HomeContentRow(
                items = state.recentlyPlayedAlbums,
                listState = recentlyPlayedRowState,
                key = { _, album -> "recent-played-${album.id}" },
                onShowAll = { onOpenHomeCategory(HomeCategoryKind.RecentlyPlayed) },
                hasMore = state.rail(HomeCategoryKind.RecentlyPlayed).hasMore,
                isLoading = state.rail(HomeCategoryKind.RecentlyPlayed).isLoading,
                onLoadMore = { viewModel.loadMoreRail(HomeCategoryKind.RecentlyPlayed) },
                showAllModifier =
                    showAllFocusModifier(
                        target = focusRestoreTarget,
                        category = HomeCategoryKind.RecentlyPlayed,
                        focusRequester = restoredItemFocusRequester,
                    ),
            ) { album ->
                HomeAlbumCard(
                    album = album,
                    onClick = { onOpenAlbum(album.id) },
                    modifier =
                        itemFocusModifier(
                            target = focusRestoreTarget,
                            kind = BrowseFocusTargetKind.Album,
                            id = album.id,
                            focusRequester = restoredItemFocusRequester,
                        ),
                )
            }
        }

        item(key = "recently-played-status") {
            HomeRailFeedback(
                rail = state.rail(HomeCategoryKind.RecentlyPlayed),
                isEmpty = state.recentlyPlayedAlbums.isEmpty(),
                emptyMessage = tr("No recently played albums."),
            ) { viewModel.loadMoreRail(HomeCategoryKind.RecentlyPlayed) }
        }

        item(key = "recently-added-heading") {
            SectionHeading(tr("Recently Added")) { onOpenHomeCategory(HomeCategoryKind.RecentlyAdded) }
        }
        item(key = "recently-added-row") {
            val albums = state.recentlyAddedAlbums.ifEmpty { state.recentAlbums }
            HomeContentRow(
                items = albums,
                listState = recentlyAddedRowState,
                key = { _, album -> "recent-added-${album.id}" },
                onShowAll = { onOpenHomeCategory(HomeCategoryKind.RecentlyAdded) },
                hasMore = state.rail(HomeCategoryKind.RecentlyAdded).hasMore || state.rail(HomeCategoryKind.Albums).hasMore,
                isLoading = state.rail(HomeCategoryKind.RecentlyAdded).isLoading || state.rail(HomeCategoryKind.Albums).isLoading,
                onLoadMore = {
                    if (state.rail(HomeCategoryKind.RecentlyAdded).hasMore) {
                        viewModel.loadMoreRail(HomeCategoryKind.RecentlyAdded)
                    } else {
                        viewModel.loadMoreRail(HomeCategoryKind.Albums)
                    }
                },
                showAllModifier =
                    showAllFocusModifier(
                        target = focusRestoreTarget,
                        category = HomeCategoryKind.RecentlyAdded,
                        focusRequester = restoredItemFocusRequester,
                    ),
            ) { album ->
                HomeAlbumCard(
                    album = album,
                    onClick = { onOpenAlbum(album.id) },
                    modifier =
                        itemFocusModifier(
                            target = focusRestoreTarget,
                            kind = BrowseFocusTargetKind.Album,
                            id = album.id,
                            focusRequester = restoredItemFocusRequester,
                        ),
                )
            }
        }

        item(key = "recently-added-status") {
            val albums = state.recentlyAddedAlbums.ifEmpty { state.recentAlbums }
            val railState =
                if (state.rail(HomeCategoryKind.RecentlyAdded).isLoaded) {
                    state.rail(HomeCategoryKind.RecentlyAdded)
                } else {
                    state.rail(HomeCategoryKind.Albums)
                }
            HomeRailFeedback(
                rail = railState,
                isEmpty = albums.isEmpty(),
                emptyMessage = tr("No recently added albums."),
            ) {
                if (state.rail(HomeCategoryKind.RecentlyAdded).error != null) {
                    viewModel.loadMoreRail(HomeCategoryKind.RecentlyAdded)
                } else {
                    viewModel.loadMoreRail(HomeCategoryKind.Albums)
                }
            }
        }

        item(key = "artists-heading") {
            SectionHeading(tr("Artists")) { onOpenHomeCategory(HomeCategoryKind.Artists) }
        }
        item(key = "artists-row") {
            HomeContentRow(
                items = state.artists,
                listState = artistsRowState,
                key = { _, artist -> artist.id },
                onShowAll = { onOpenHomeCategory(HomeCategoryKind.Artists) },
                hasMore = state.rail(HomeCategoryKind.Artists).hasMore,
                isLoading = state.rail(HomeCategoryKind.Artists).isLoading,
                onLoadMore = { viewModel.loadMoreRail(HomeCategoryKind.Artists) },
                showAllModifier =
                    showAllFocusModifier(
                        target = focusRestoreTarget,
                        category = HomeCategoryKind.Artists,
                        focusRequester = restoredItemFocusRequester,
                    ),
            ) { artist ->
                HomeArtistCard(
                    artist = artist,
                    onClick = { onOpenArtist(artist.id) },
                    modifier =
                        itemFocusModifier(
                            target = focusRestoreTarget,
                            kind = BrowseFocusTargetKind.Artist,
                            id = artist.id,
                            focusRequester = restoredItemFocusRequester,
                        ),
                )
            }
        }

        item(key = "artists-status") {
            HomeRailFeedback(
                rail = state.rail(HomeCategoryKind.Artists),
                isEmpty = state.artists.isEmpty(),
                emptyMessage = tr("No artists found."),
            ) { viewModel.loadMoreRail(HomeCategoryKind.Artists) }
        }
        item(key = "playlists-heading") {
            SectionHeading(tr("Playlists")) { onOpenHomeCategory(HomeCategoryKind.Playlists) }
        }
        item(key = "playlists-row") {
            HomeContentRow(
                items = state.playlists,
                listState = playlistsRowState,
                key = { _, playlist -> playlist.id },
                onShowAll = { onOpenHomeCategory(HomeCategoryKind.Playlists) },
                hasMore = state.rail(HomeCategoryKind.Playlists).hasMore,
                isLoading = state.rail(HomeCategoryKind.Playlists).isLoading,
                onLoadMore = { viewModel.loadMoreRail(HomeCategoryKind.Playlists) },
                showAllModifier =
                    showAllFocusModifier(
                        target = focusRestoreTarget,
                        category = HomeCategoryKind.Playlists,
                        focusRequester = restoredItemFocusRequester,
                    ),
            ) { playlist ->
                HomePlaylistCard(
                    playlist = playlist,
                    onClick = { onOpenPlaylists(playlist.id) },
                    modifier =
                        itemFocusModifier(
                            target = focusRestoreTarget,
                            kind = BrowseFocusTargetKind.Playlist,
                            id = playlist.id,
                            focusRequester = restoredItemFocusRequester,
                        ),
                )
            }
        }

        item(key = "playlists-status") {
            HomeRailFeedback(
                rail = state.rail(HomeCategoryKind.Playlists),
                isEmpty = state.playlists.isEmpty(),
                emptyMessage = tr("No playlists found."),
            ) { viewModel.loadMoreRail(HomeCategoryKind.Playlists) }
        }
        item(key = "quick-actions-heading") { SectionHeading(tr("Quick Actions")) }
        item(key = "quick-actions-row") {
            QuickActionsRow(onOpenSearch, onOpenAlbums, onOpenAllPlaylists = { onOpenPlaylists(null) })
        }
    }
}

/** On a phone the three cards share the width, so that none is cut at the edge of the screen. */
@Composable
private fun QuickActionsRow(
    onOpenSearch: () -> Unit,
    onOpenAlbums: () -> Unit,
    onOpenAllPlaylists: () -> Unit,
) {
    val compact = LocalCompactScreen.current
    val actions =
        listOf(
            tr("Search") to onOpenSearch,
            tr("Browse Albums") to onOpenAlbums,
            tr("All Playlists") to onOpenAllPlaylists,
        )
    Row(
        modifier = Modifier.fillMaxWidth().focusGroup(),
        horizontalArrangement = Arrangement.spacedBy(compactOr(8.dp, 18.dp)),
    ) {
        actions.forEach { (title, onClick) ->
            ActionCard(
                title = title,
                onClick = onClick,
                modifier =
                    Modifier
                        .then(if (compact) Modifier.weight(1f) else Modifier.width(208.dp))
                        .homeBottomBoundaryItem(),
            )
        }
    }
}

internal fun HomeUiState.focusLocation(target: BrowseFocusTarget): HomeFocusLocation? {
    val sections = focusSections()
    val sectionIndex = sections.indexOfFirst { it.matches(target) }
    if (sectionIndex < 0) return null
    val contentStartIndex = 1
    val section = sections[sectionIndex]
    return HomeFocusLocation(
        category = section.category,
        sectionRowIndex = contentStartIndex + sectionIndex * 3 + 1,
        rowItemIndex = section.focusItemIndex(target),
    )
}

internal data class HomeFocusLocation(
    val category: HomeCategoryKind,
    val sectionRowIndex: Int,
    val rowItemIndex: Int,
)

private data class HomeFocusSection(
    val category: HomeCategoryKind,
    val itemTargets: List<BrowseFocusTarget>,
    val contentItemCount: Int,
) {
    fun matches(target: BrowseFocusTarget): Boolean = target.matchesHomeCategory(category) || target in itemTargets

    fun focusItemIndex(target: BrowseFocusTarget): Int =
        if (target.matchesHomeCategory(category)) contentItemCount else itemTargets.indexOf(target).coerceAtLeast(0)
}

private fun HomeUiState.focusSections(): List<HomeFocusSection> {
    val addedAlbums = recentlyAddedAlbums.ifEmpty { recentAlbums }
    return listOf(
        HomeFocusSection(
            category = HomeCategoryKind.Favorites,
            itemTargets =
                favorites.albums
                    .map { BrowseFocusTarget(BrowseFocusTargetKind.Album, it.id) },
            contentItemCount =
                favorites.albums.size + favorites.tracks.size + if (rail(HomeCategoryKind.Favorites).hasMore) 1 else 0,
        ),
        HomeFocusSection(
            category = HomeCategoryKind.RecentlyPlayed,
            itemTargets =
                recentlyPlayedAlbums
                    .map { BrowseFocusTarget(BrowseFocusTargetKind.Album, it.id) },
            contentItemCount = recentlyPlayedAlbums.size + if (rail(HomeCategoryKind.RecentlyPlayed).hasMore) 1 else 0,
        ),
        HomeFocusSection(
            category = HomeCategoryKind.RecentlyAdded,
            itemTargets =
                addedAlbums
                    .map { BrowseFocusTarget(BrowseFocusTargetKind.Album, it.id) },
            contentItemCount =
                addedAlbums.size +
                    if (rail(HomeCategoryKind.RecentlyAdded).hasMore || rail(HomeCategoryKind.Albums).hasMore) 1 else 0,
        ),
        HomeFocusSection(
            category = HomeCategoryKind.Artists,
            itemTargets =
                artists
                    .map { BrowseFocusTarget(BrowseFocusTargetKind.Artist, it.id) },
            contentItemCount = artists.size + if (rail(HomeCategoryKind.Artists).hasMore) 1 else 0,
        ),
        HomeFocusSection(
            category = HomeCategoryKind.Playlists,
            itemTargets =
                playlists
                    .map { BrowseFocusTarget(BrowseFocusTargetKind.Playlist, it.id) },
            contentItemCount = playlists.size + if (rail(HomeCategoryKind.Playlists).hasMore) 1 else 0,
        ),
    )
}

private fun BrowseFocusTarget.matchesHomeCategory(category: HomeCategoryKind): Boolean =
    kind == BrowseFocusTargetKind.HomeCategory && (id == category.name || (category == HomeCategoryKind.RecentlyAdded && id == HomeCategoryKind.Albums.name))

private fun showAllFocusModifier(
    target: BrowseFocusTarget?,
    category: HomeCategoryKind,
    focusRequester: FocusRequester,
): Modifier =
    if (target?.matchesHomeCategory(category) == true) {
        Modifier.focusRequester(focusRequester)
    } else {
        Modifier
    }

private fun itemFocusModifier(
    target: BrowseFocusTarget?,
    kind: BrowseFocusTargetKind,
    id: String,
    focusRequester: FocusRequester,
): Modifier =
    if (target?.kind == kind && target.id == id) {
        Modifier.focusRequester(focusRequester)
    } else {
        Modifier
    }

@Composable
private fun <T> HomeContentRow(
    items: List<T>,
    listState: LazyListState,
    key: (Int, T) -> Any,
    onShowAll: () -> Unit,
    hasMore: Boolean = false,
    isLoading: Boolean = false,
    onLoadMore: () -> Unit = {},
    showAllModifier: Modifier = Modifier,
    itemContent: @Composable (T) -> Unit,
) {
    val showAllRequester = remember { FocusRequester() }
    var pagingInitiated by remember { mutableStateOf(false) }
    LaunchedEffect(items.size, hasMore, isLoading) {
        if (pagingInitiated && !isLoading) {
            if (!hasMore) {
                withFrameNanos { }
                runCatching { showAllRequester.requestFocus() }
            }
            pagingInitiated = false
        }
    }
    val compact = LocalCompactScreen.current
    if (compact) {
        LoadMoreNearEnd(listState, items.size, hasMore, onLoadMore)
    } else {
        ScrollToStartWhenFilled(listState, items.isEmpty())
    }
    LazyRow(
        state = listState,
        modifier = Modifier.heightIn(min = compactOr(0.dp, 300.dp)).focusGroup(),
        horizontalArrangement = Arrangement.spacedBy(compactOr(8.dp, 18.dp)),
    ) {
        itemsIndexed(items, key = key) { _, item ->
            itemContent(item)
        }
        // A phone loads the next page on its own and shows "Show all" in the heading.
        if (hasMore && !compact) {
            item(key = "load-more") {
                ShowAllCard(onClick = {
                    pagingInitiated = true
                    onLoadMore()
                }, label = tr("Load more"))
            }
        }
        if (!compact) {
            item(key = "show-all") {
                ShowAllCard(onClick = onShowAll, modifier = showAllModifier.focusRequester(showAllRequester))
            }
        }
    }
}

/**
 * A row filled after being shown empty would otherwise stay on the card that was there first,
 * at its far end.
 */
@Composable
private fun ScrollToStartWhenFilled(
    listState: LazyListState,
    empty: Boolean,
) {
    var awaitingItems by rememberSaveable { mutableStateOf(empty) }
    LaunchedEffect(empty) {
        if (awaitingItems && !empty) {
            // Scrolling measures the row at once, which is refused while the screen is being laid out.
            withFrameNanos { }
            listState.scrollToItem(0)
            awaitingItems = false
        }
    }
}

@Composable
private fun LoadMoreNearEnd(
    listState: LazyListState,
    itemCount: Int,
    hasMore: Boolean,
    onLoadMore: () -> Unit,
) {
    val nearEnd by remember(listState, itemCount) {
        derivedStateOf {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index
            lastVisible != null && lastVisible >= itemCount - LOAD_MORE_MARGIN
        }
    }
    // Not keyed on the loading state, so that a failed page is not asked for again and again.
    LaunchedEffect(nearEnd, itemCount, hasMore) {
        if (nearEnd && hasMore) onLoadMore()
    }
}

@Composable
private fun HomeRailFeedback(
    rail: HomeRailUiState,
    isEmpty: Boolean,
    emptyMessage: String = tr("No items in this rail."),
    onRetry: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .heightIn(min = 24.dp)
                .semantics {
                    liveRegion = if (rail.error != null) LiveRegionMode.Assertive else LiveRegionMode.Polite
                },
        horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (rail.error != null) {
            Text(trMessage(rail.error), color = MaterialTheme.colorScheme.error)
            HeroActionButton(label = tr("Retry"), onClick = onRetry)
        } else if (rail.isLoading) {
            Text(if (rail.isLoaded) tr("Loading more…") else tr("Loading…"), color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else if (rail.isLoaded && isEmpty) {
            Text(emptyMessage, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
@Suppress("CyclomaticComplexMethod")
internal fun HomeHero(
    playbackQueue: PlaybackQueue,
    onPrimaryAction: () -> Unit,
    onSecondaryAction: () -> Unit,
    onShuffleLibrary: () -> Unit,
    isShuffling: Boolean = false,
    primaryActionModifier: Modifier = Modifier,
) {
    val currentItem = playbackQueue.currentItem
    val compact = LocalCompactScreen.current
    val portrait = LocalPortraitScreen.current
    val heroHeight =
        when {
            // Held upright, the buttons take two lines under the titles.
            portrait -> 300.dp
            compact -> 220.dp
            else -> 246.dp
        }
    val artworkSize =
        when {
            portrait -> 104.dp
            compact -> 128.dp
            else -> 168.dp
        }

    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(heroHeight)
                .clip(TuneFlowShapes.container)
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.82f)),
    ) {
        if (currentItem?.artUrl != null) {
            TuneFlowArtwork(
                model = currentItem.artUrl,
                contentDescription = null,
                width = 1280.dp,
                height = heroHeight,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                alpha = 0.42f,
                placeholderText = currentItem.title,
            )
        }

        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            0f to MaterialTheme.colorScheme.background.copy(alpha = 0.86f),
                            1f to MaterialTheme.colorScheme.background.copy(alpha = 0.18f),
                        ),
                    ),
        )

        val titles: @Composable () -> Unit = {
            Text(
                text = if (currentItem != null) tr("Continue Listening") else tr("Welcome to TuneFlowX"),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = currentItem?.title ?: tr("Make time for music."),
                style = if (portrait) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text =
                    currentItem?.let { listOf(it.artist, it.album).filter(String::isNotBlank).joinToString(" • ") }
                        ?: tr("Find an old favorite or play something new."),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        val actions: @Composable () -> Unit = {
            // On a phone the mini player already opens the player: no second way to do the same.
            // Nothing is playing yet: music is started from the library or the albums, not from here.
            val showOpenPlayer = currentItem != null && !(compact || portrait)
            if (showOpenPlayer) {
                HeroActionButton(
                    label = tr("Open the player"),
                    onClick = onPrimaryAction,
                    modifier = primaryActionModifier,
                )
            }
            HeroActionButton(
                label = if (isShuffling) tr("Shuffling…") else tr("Shuffle Library"),
                enabled = !isShuffling,
                onClick = onShuffleLibrary,
                modifier = if (showOpenPlayer) Modifier else primaryActionModifier,
            )
            HeroActionButton(
                label = tr("Browse Albums"),
                onClick = onSecondaryAction,
            )
        }
        val artwork: @Composable () -> Unit = {
            Box(
                modifier =
                    Modifier
                        .size(artworkSize)
                        .clip(TuneFlowShapes.artwork)
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.78f)),
                contentAlignment = Alignment.Center,
            ) {
                if (currentItem != null) {
                    TuneFlowArtwork(
                        model = currentItem.artUrl,
                        contentDescription = null,
                        width = artworkSize,
                        height = artworkSize,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                        placeholderText = currentItem.title,
                        animateNoCover = true,
                        fallbackPainterResId = R.drawable.ic_tuneflow_brand,
                    )
                } else {
                    ArtworkPlaceholder(
                        fallbackPainterResId = R.drawable.ic_tuneflow_brand,
                    )
                }
            }
        }

        if (portrait) {
            Column(
                modifier = Modifier.fillMaxSize().padding(TuneFlowSpacing.m),
                verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.s, Alignment.CenterVertically),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.s),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    artwork()
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xxs)) {
                        titles()
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.s),
                    verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xs),
                ) {
                    actions()
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxSize().padding(if (compact) 16.dp else 24.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xs),
                ) {
                    titles()
                    Row(horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.m)) {
                        actions()
                    }
                }

                Spacer(Modifier.width(TuneFlowSpacing.m))

                artwork()
            }
        }
    }
}

@Composable
private fun HeroActionButton(
    label: String,
    accent: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TuneFlowActionSurface(
        modifier =
            modifier
                .widthIn(min = 160.dp)
                .semantics {
                    role = Role.Button
                    if (!enabled) {
                        stateDescription = tr("Disabled")
                    }
                },
        accent = accent,
        enabled = enabled,
        onClick = onClick,
    ) {
        Text(
            text = label,
            color =
                if (accent) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun FavoriteRail(
    favorites: FavoritesBundle,
    listState: LazyListState,
    focusRestoreTarget: BrowseFocusTarget?,
    restoredItemFocusRequester: FocusRequester,
    onOpenAlbum: (String) -> Unit,
    onPlayTrack: (TrackSummary) -> Unit,
    onShowAll: () -> Unit,
    hasMore: Boolean,
    isLoading: Boolean,
    onLoadMore: () -> Unit,
    showAllModifier: Modifier = Modifier,
) {
    val favoriteAlbums = favorites.albums
    val favoriteTracks = favorites.tracks
    val showAllRequester = remember { FocusRequester() }
    var pagingInitiated by remember { mutableStateOf(false) }
    LaunchedEffect(favoriteAlbums.size + favoriteTracks.size, hasMore, isLoading) {
        if (pagingInitiated && !isLoading) {
            if (!hasMore) {
                withFrameNanos { }
                runCatching { showAllRequester.requestFocus() }
            }
            pagingInitiated = false
        }
    }

    val compact = LocalCompactScreen.current
    if (compact) {
        LoadMoreNearEnd(listState, favoriteAlbums.size + favoriteTracks.size, hasMore, onLoadMore)
    } else {
        ScrollToStartWhenFilled(listState, favoriteAlbums.isEmpty() && favoriteTracks.isEmpty())
    }
    LazyRow(
        state = listState,
        modifier = Modifier.heightIn(min = compactOr(0.dp, 300.dp)).focusGroup(),
        horizontalArrangement = Arrangement.spacedBy(compactOr(8.dp, 18.dp)),
    ) {
        items(favoriteAlbums, key = { "album-${it.id}" }) { album ->
            HomeAlbumCard(
                album = album,
                onClick = { onOpenAlbum(album.id) },
                modifier =
                    itemFocusModifier(
                        target = focusRestoreTarget,
                        kind = BrowseFocusTargetKind.Album,
                        id = album.id,
                        focusRequester = restoredItemFocusRequester,
                    ),
            )
        }
        items(favoriteTracks, key = { "track-${it.id}" }) { track ->
            FavoriteTrackCard(track = track, onClick = { onPlayTrack(track) })
        }
        // A phone loads the next page on its own and shows "Show all" in the heading.
        if (hasMore && !compact) {
            item(key = "load-more") {
                ShowAllCard(onClick = {
                    pagingInitiated = true
                    onLoadMore()
                }, label = tr("Load more"))
            }
        }
        if (!compact) {
            item(key = "show-all") {
                ShowAllCard(onClick = onShowAll, modifier = showAllModifier.focusRequester(showAllRequester))
            }
        }
    }
}

@Composable
private fun FavoriteTrackCard(
    track: TrackSummary,
    onClick: () -> Unit,
) {
    val coverSize = compactOr(COMPACT_COVER, 196.dp)
    FocusCard(
        modifier =
            Modifier
                .width(coverSize)
                .semantics(mergeDescendants = true) {
                    role = Role.Button
                    contentDescription = tr("Track: {0} by {1}", track.title, track.artist)
                },
        onClick = onClick,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(compactOr(4.dp, 12.dp))) {
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(coverSize)
                        .clip(TuneFlowShapes.artwork)
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.92f)),
            ) {
                TuneFlowArtwork(
                    model = track.artUrl,
                    contentDescription = null,
                    width = coverSize,
                    height = coverSize,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    placeholderText = track.title,
                )
            }
            Text(
                text = track.title,
                style = cardTitleStyle(),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${track.artist} • ${track.album}",
                style = cardDetailStyle(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun HomeArtistCard(
    artist: ArtistSummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FocusCard(
        modifier =
            modifier
                .width(compactOr(COMPACT_COVER, 208.dp))
                .semantics(mergeDescendants = true) {
                    role = Role.Button
                    contentDescription =
                        tr("Artist: {0}, {1}", artist.name, trCount(artist.albumCount, "{0} album", "{0} albums"))
                },
        onClick = onClick,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(compactOr(4.dp, 12.dp))) {
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(compactOr(COMPACT_COVER, 172.dp))
                        .clip(TuneFlowShapes.artwork)
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.92f)),
            ) {
                TuneFlowArtwork(
                    model = artist.artUrl,
                    contentDescription = null,
                    width = compactOr(COMPACT_COVER, 208.dp),
                    height = compactOr(COMPACT_COVER, 172.dp),
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    placeholderText = artist.name,
                )
            }
            Text(
                text = artist.name,
                style = cardTitleStyle(),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = trCount(artist.albumCount, "{0} album", "{0} albums"),
                style = cardDetailStyle(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SectionHeading(
    title: String,
    onShowAll: (() -> Unit)? = null,
) {
    val compact = LocalCompactScreen.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        if (compact && onShowAll != null) {
            TuneFlowActionSurface(
                onClick = onShowAll,
                contentPadding = PaddingValues(horizontal = TuneFlowSpacing.s, vertical = TuneFlowSpacing.xs),
                modifier = Modifier.semantics { role = Role.Button },
            ) {
                Text(
                    text = "${tr("Show all")} ›",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun cardTitleStyle() = if (LocalCompactScreen.current) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleLarge

@Composable
private fun cardDetailStyle() = if (LocalCompactScreen.current) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyLarge

@Composable
private fun HomeAlbumCard(
    album: AlbumSummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val coverSize = compactOr(COMPACT_COVER, 196.dp)
    FocusCard(
        modifier =
            modifier
                .width(coverSize)
                .semantics(mergeDescendants = true) {
                    role = Role.Button
                    contentDescription = tr("Album: {0} by {1}", album.title, album.artist)
                },
        onClick = onClick,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(compactOr(4.dp, 12.dp))) {
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(coverSize)
                        .clip(TuneFlowShapes.artwork)
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.92f)),
            ) {
                TuneFlowArtwork(
                    model = album.artUrl,
                    contentDescription = null,
                    width = coverSize,
                    height = coverSize,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    placeholderText = album.title,
                    fullPlaceholderText = true,
                )
            }
            Text(
                text = album.title,
                style = cardTitleStyle(),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = album.artist,
                style = cardDetailStyle(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun HomePlaylistCard(
    playlist: PlaylistSummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FocusCard(
        modifier =
            modifier
                .width(compactOr(172.dp, 236.dp))
                .semantics(mergeDescendants = true) {
                    role = Role.Button
                    contentDescription =
                        tr("Playlist: {0}, {1}", playlist.name, trCount(playlist.songCount, "{0} track", "{0} tracks"))
                },
        onClick = onClick,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(compactOr(160.dp, 176.dp)),
            verticalArrangement = Arrangement.spacedBy(compactOr(4.dp, 12.dp)),
        ) {
            PlaylistArtCollage(playlist = playlist)
            Column(verticalArrangement = Arrangement.spacedBy(compactOr(2.dp, 8.dp))) {
                Text(
                    text = playlist.name,
                    style = cardTitleStyle(),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = if (LocalCompactScreen.current) 1 else 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = trCount(playlist.songCount, "{0} track", "{0} tracks"),
                    style = cardDetailStyle(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun PlaylistArtCollage(playlist: PlaylistSummary) {
    val artUrls =
        when {
            playlist.artUrls.isEmpty() -> List(4) { null }
            playlist.artUrls.size >= 4 -> playlist.artUrls.take(4)
            else -> List(4) { index -> playlist.artUrls[index % playlist.artUrls.size] }
        }

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(compactOr(108.dp, 120.dp))
                .clip(TuneFlowShapes.artwork)
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.92f)),
        verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xxs),
    ) {
        for (rowIndex in 0 until 2) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xxs),
            ) {
                for (columnIndex in 0 until 2) {
                    val artUrl = artUrls[rowIndex * 2 + columnIndex]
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
                            placeholderText = playlist.name,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionCard(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FocusCard(
        modifier =
            modifier
                .semantics {
                    role = Role.Button
                    contentDescription = title
                },
        onClick = onClick,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = compactOr(40.dp, 92.dp)),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = title,
                modifier = Modifier.fillMaxWidth(),
                style = cardTitleStyle(),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = if (LocalCompactScreen.current) TextAlign.Center else TextAlign.Start,
                // Two lines on every card, so that a longer title does not make one taller than the others.
                minLines = if (LocalCompactScreen.current) 2 else 1,
            )
        }
    }
}

@Composable
private fun ShowAllCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    label: String = tr("Show all"),
) {
    FocusCard(
        modifier =
            modifier
                .width(208.dp)
                .semantics {
                    role = Role.Button
                    contentDescription = label
                },
        onClick = onClick,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(92.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun FocusCard(
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    TuneFlowFocusableCard(
        modifier = modifier,
        onClick = onClick,
    ) {
        Column(content = content)
    }
}

private fun Modifier.homeBottomBoundaryItem(): Modifier =
    onPreviewKeyEvent { event ->
        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false

        event.nativeKeyEvent.keyCode == AndroidKeyEvent.KEYCODE_DPAD_DOWN
    }
