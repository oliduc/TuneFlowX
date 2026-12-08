package com.tuneflow.tv

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tuneflow.core.design.LocalTuneFlowMotion
import com.tuneflow.core.design.LocalTuneFlowThemeZones
import com.tuneflow.core.design.TuneFlowImmersiveColors
import com.tuneflow.core.design.TuneFlowShapes
import com.tuneflow.core.network.PlaylistFavoriteStore
import com.tuneflow.core.network.TrackFavoriteStore
import com.tuneflow.core.player.PlaybackQueue
import com.tuneflow.feature.browse.AlbumDetailScreen
import com.tuneflow.feature.browse.AlbumsScreen
import com.tuneflow.feature.browse.ArtistDetailScreen
import com.tuneflow.feature.browse.ArtistsLibraryScreen
import com.tuneflow.feature.browse.HomeCategoryScreen
import com.tuneflow.feature.browse.PlaylistsScreen
import com.tuneflow.feature.browse.SearchScreen
import com.tuneflow.feature.browse.downloads.DownloadsScreen
import com.tuneflow.feature.playback.NowPlayingScreen

@Composable
@Suppress("CyclomaticComplexMethod")
internal fun ShellContent(
    currentDestination: ShellDestination,
    navigationDepth: Int,
    premiumFeaturesEnabled: Boolean,
    preselectedPlaylistId: String?,
    focusRestoreTarget: com.tuneflow.feature.browse.BrowseFocusTarget?,
    playbackQueue: PlaybackQueue,
    playbackPositionMs: Long,
    homeViewModel: HomeViewModel,
    favoriteStore: TrackFavoriteStore,
    playlistFavoriteStore: PlaylistFavoriteStore,
    recentPlaylistIds: List<String>,
    albumsViewModel: com.tuneflow.feature.browse.AlbumsViewModel,
    homeCategoryViewModel: com.tuneflow.feature.browse.HomeCategoryViewModel,
    albumDetailViewModel: com.tuneflow.feature.browse.AlbumDetailViewModel,
    artistDetailViewModel: com.tuneflow.feature.browse.ArtistDetailViewModel,
    playlistsViewModel: com.tuneflow.feature.browse.PlaylistsViewModel,
    searchViewModel: com.tuneflow.feature.browse.SearchViewModel,
    playbackViewModel: com.tuneflow.feature.playback.PlaybackViewModel,
    videoViewModel: com.tuneflow.feature.video.VideoViewModel,
    streamModeLabel: String,
    onCycleStreamMode: () -> Unit,
    autoFocusNowPlayingTransport: Boolean,
    onNowPlayingAutoFocusConsumed: () -> Unit,
    onVideoViewportBoundsChanged: (IntRect?) -> Unit,
    onFocusRestoreConsumed: () -> Unit,
    onOpenAlbum: (String) -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenSection: (NavSection) -> Unit,
    onOpenLibrary: (LibraryTab) -> Unit,
    onOpenHomeCategory: (com.tuneflow.feature.browse.HomeCategoryKind) -> Unit,
    onOpenPlaylist: (String?) -> Unit,
    onPreselectedPlaylistConsumed: () -> Unit,
    onOpenNowPlaying: () -> Unit,
    onPlayTracks: (List<com.tuneflow.core.network.TrackSummary>, Int) -> Unit,
    onShuffleTracks: (List<com.tuneflow.core.network.TrackSummary>) -> Unit,
    onPlayPlaylistTracks: (String, String, List<com.tuneflow.core.network.TrackSummary>, Int) -> Unit,
    onShufflePlaylistTracks: (String, String, List<com.tuneflow.core.network.TrackSummary>) -> Unit,
) {
    val motion = LocalTuneFlowMotion.current
    val transitionState = ShellContentTransitionState(currentDestination, navigationDepth)
    AnimatedContent(
        targetState = transitionState,
        transitionSpec = {
            shellContentTransform(
                direction = resolveShellMotionDirection(initialState, targetState),
                motionEnabled = motion.enabled,
                forwardDurationMs = motion.screenForwardDurationMs,
                backDurationMs = motion.screenBackDurationMs,
                nowPlayingOpenDurationMs = motion.nowPlayingOpenDurationMs,
                nowPlayingCloseDurationMs = motion.nowPlayingCloseDurationMs,
            )
        },
        contentKey = { it.destination },
        label = "shell-content",
    ) { targetState ->
        when (val targetScreen = targetState.destination) {
            ShellDestination.NowPlaying -> {
                TuneFlowImmersiveColors {
                    val pageModifier = Modifier.clip(TuneFlowShapes.container)
                    // A deep-colored player needs a margin to stand out from a light page.
                    val pagePadding = if (LocalTuneFlowThemeZones.current.immersive != null) 16.dp else 0.dp
                    if (playbackQueue.currentItem?.isLive == true) {
                        RadioPlayerScreen(
                            viewModel = playbackViewModel,
                            autoFocusTransport = autoFocusNowPlayingTransport,
                            onAutoFocusConsumed = onNowPlayingAutoFocusConsumed,
                            modifier = pageModifier.background(MaterialTheme.colorScheme.background).padding(pagePadding),
                        )
                    } else {
                        NowPlayingScreen(
                            viewModel = playbackViewModel,
                            videoViewModel = videoViewModel,
                            favoriteStore = favoriteStore,
                            lyricsPositionMs = playbackPositionMs,
                            streamModeLabel = streamModeLabel,
                            onCycleStreamMode = onCycleStreamMode,
                            autoFocusTransport = autoFocusNowPlayingTransport,
                            onAutoFocusConsumed = onNowPlayingAutoFocusConsumed,
                            onOpenAlbum = onOpenAlbum,
                            onOpenArtist = onOpenArtist,
                            onVideoViewportBoundsChanged = onVideoViewportBoundsChanged,
                            cinematicModeEnabled = premiumFeaturesEnabled,
                            modifier = pageModifier,
                            contentPadding = pagePadding,
                        )
                    }
                }
            }
            is ShellDestination.Album -> {
                val playback by playbackViewModel.uiState.collectAsStateWithLifecycle()
                val albumQueue = playbackQueue.takeIf { it.sourcePlaylistId == null }
                AlbumDetailScreen(
                    albumId = targetScreen.albumId,
                    viewModel = albumDetailViewModel,
                    favoriteStore = favoriteStore,
                    onPlayAlbum = onPlayTracks,
                    onShuffleAlbum = onShuffleTracks,
                    queuedTrackIds = albumQueue?.items.orEmpty().map { it.id }.toSet(),
                    isPlaying = playback.isPlaying,
                    onTogglePlayPause = playbackViewModel::togglePlayPause,
                )
            }
            is ShellDestination.Artist -> {
                ArtistDetailScreen(
                    artistId = targetScreen.artistId,
                    viewModel = artistDetailViewModel,
                    focusRestoreTarget = focusRestoreTarget,
                    onFocusRestoreConsumed = onFocusRestoreConsumed,
                    onOpenAlbum = onOpenAlbum,
                    favoriteStore = favoriteStore,
                    onPlayTracks = onPlayTracks,
                    onShuffleTracks = onShuffleTracks,
                )
            }
            ShellDestination.Home -> {
                HomeScreen(
                    viewModel = homeViewModel,
                    favoriteStore = favoriteStore,
                    playbackQueue = playbackQueue,
                    focusRestoreTarget = focusRestoreTarget,
                    onFocusRestoreConsumed = onFocusRestoreConsumed,
                    onOpenAlbum = onOpenAlbum,
                    onOpenArtist = onOpenArtist,
                    onOpenHomeCategory = onOpenHomeCategory,
                    onOpenAlbums = { onOpenLibrary(LibraryTab.Albums) },
                    onOpenPlaylists = onOpenPlaylist,
                    onOpenSearch = { onOpenSection(NavSection.Search) },
                    onOpenNowPlaying = onOpenNowPlaying,
                    onPlayTracks = onPlayTracks,
                    onShuffleLibrary = {
                        homeViewModel.shuffleLibrary(onTracksLoaded = onShuffleTracks)
                    },
                )
            }
            is ShellDestination.HomeCategory -> {
                HomeCategoryScreen(
                    category = targetScreen.category,
                    viewModel = homeCategoryViewModel,
                    favoriteStore = favoriteStore,
                    focusRestoreTarget = focusRestoreTarget,
                    onFocusRestoreConsumed = onFocusRestoreConsumed,
                    onOpenArtist = onOpenArtist,
                    onOpenAlbum = onOpenAlbum,
                    onOpenPlaylist = onOpenPlaylist,
                    onPlayTracks = onPlayTracks,
                )
            }
            ShellDestination.Albums -> {
                LibraryPage(selected = LibraryTab.Albums, onSelect = onOpenLibrary) {
                    AlbumsScreen(
                        viewModel = albumsViewModel,
                        focusRestoreTarget = focusRestoreTarget,
                        onFocusRestoreConsumed = onFocusRestoreConsumed,
                        onAlbumSelected = onOpenAlbum,
                    )
                }
            }
            ShellDestination.Artists -> {
                LibraryPage(selected = LibraryTab.Artists, onSelect = onOpenLibrary) {
                    ArtistsLibraryScreen(
                        viewModel = homeCategoryViewModel,
                        onPlayTracks = onPlayTracks,
                        onShuffleTracks = onShuffleTracks,
                        onOpenArtist = onOpenArtist,
                    )
                }
            }
            ShellDestination.Playlists -> {
                val playbackState by playbackViewModel.uiState.collectAsStateWithLifecycle()
                LibraryPage(selected = LibraryTab.Playlists, onSelect = onOpenLibrary) {
                    PlaylistsScreen(
                        viewModel = playlistsViewModel,
                        favoriteStore = favoriteStore,
                        playlistFavoriteStore = playlistFavoriteStore,
                        recentPlaylistIds = recentPlaylistIds,
                        preselectedPlaylistId = preselectedPlaylistId,
                        onPreselectedPlaylistConsumed = onPreselectedPlaylistConsumed,
                        currentTrackId = playbackQueue.currentItem?.id,
                        currentPlaylistId = playbackQueue.sourcePlaylistId,
                        currentPlaylistName = playbackQueue.sourcePlaylistName,
                        isPlaying = playbackState.isPlaying,
                        onPlayTracks = onPlayPlaylistTracks,
                        onShuffleTracks = onShufflePlaylistTracks,
                    )
                }
            }
            ShellDestination.Downloads -> {
                LibraryPage(selected = LibraryTab.Downloads, onSelect = onOpenLibrary) {
                    DownloadsScreen(onPlayTracks = onPlayTracks, onShuffleTracks = onShuffleTracks)
                }
            }
            ShellDestination.Radio -> {
                RadioScreen(playingId = playbackQueue.currentItem?.takeIf { it.isLive }?.id)
            }
            ShellDestination.Search -> {
                SearchScreen(
                    viewModel = searchViewModel,
                    favoriteStore = favoriteStore,
                    focusRestoreTarget = focusRestoreTarget,
                    onFocusRestoreConsumed = onFocusRestoreConsumed,
                    onOpenArtist = onOpenArtist,
                    onOpenAlbum = onOpenAlbum,
                    onPlayTracks = onPlayTracks,
                )
            }
        }
    }
}

internal data class ShellContentTransitionState(
    val destination: ShellDestination,
    val depth: Int,
)

internal enum class ShellMotionDirection {
    Forward,
    Back,
    OpenNowPlaying,
    CloseNowPlaying,
    Fade,
}

internal fun resolveShellMotionDirection(
    initial: ShellContentTransitionState,
    target: ShellContentTransitionState,
): ShellMotionDirection =
    when {
        target.destination == ShellDestination.NowPlaying && initial.destination != ShellDestination.NowPlaying ->
            ShellMotionDirection.OpenNowPlaying
        initial.destination == ShellDestination.NowPlaying && target.destination != ShellDestination.NowPlaying ->
            ShellMotionDirection.CloseNowPlaying
        target.depth > initial.depth -> ShellMotionDirection.Forward
        target.depth < initial.depth -> ShellMotionDirection.Back
        else -> ShellMotionDirection.Fade
    }

private fun shellContentTransform(
    direction: ShellMotionDirection,
    motionEnabled: Boolean,
    forwardDurationMs: Int,
    backDurationMs: Int,
    nowPlayingOpenDurationMs: Int,
    nowPlayingCloseDurationMs: Int,
): ContentTransform {
    if (!motionEnabled) return fadeIn(snap()) togetherWith fadeOut(snap())

    val transform =
        when (direction) {
            ShellMotionDirection.Forward ->
                slideInHorizontally(tween(forwardDurationMs, easing = FastOutSlowInEasing)) { it / 6 } +
                    fadeIn(tween(forwardDurationMs)) togetherWith
                    (
                        slideOutHorizontally(tween(forwardDurationMs, easing = FastOutSlowInEasing)) { -it / 10 } +
                            fadeOut(tween(forwardDurationMs / 2))
                    )
            ShellMotionDirection.Back ->
                slideInHorizontally(tween(backDurationMs, easing = LinearOutSlowInEasing)) { -it / 6 } +
                    fadeIn(tween(backDurationMs)) togetherWith
                    (
                        slideOutHorizontally(tween(backDurationMs, easing = LinearOutSlowInEasing)) { it / 10 } +
                            fadeOut(tween(backDurationMs / 2))
                    )
            ShellMotionDirection.OpenNowPlaying ->
                slideInVertically(tween(nowPlayingOpenDurationMs, easing = FastOutSlowInEasing)) { it / 5 } +
                    fadeIn(tween(nowPlayingOpenDurationMs)) togetherWith
                    fadeOut(tween(nowPlayingOpenDurationMs / 2))
            ShellMotionDirection.CloseNowPlaying ->
                fadeIn(tween(nowPlayingCloseDurationMs)) togetherWith
                    (
                        slideOutVertically(tween(nowPlayingCloseDurationMs, easing = LinearOutSlowInEasing)) { it / 5 } +
                            fadeOut(tween(nowPlayingCloseDurationMs))
                    )
            ShellMotionDirection.Fade ->
                fadeIn(tween(backDurationMs)) togetherWith fadeOut(tween(backDurationMs))
        }
    return transform
}
