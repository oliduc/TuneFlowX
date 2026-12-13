package com.tuneflow.tv

import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tuneflow.core.design.LocalCompactScreen
import com.tuneflow.core.design.LocalPortraitScreen
import com.tuneflow.core.design.TuneFlowActionSurface
import com.tuneflow.core.design.TuneFlowArtwork
import com.tuneflow.core.design.TuneFlowChromeColors
import com.tuneflow.core.design.TuneFlowImmersiveColors
import com.tuneflow.core.design.TuneFlowShapes
import com.tuneflow.core.design.TuneFlowSpacing
import com.tuneflow.core.design.compactOr
import com.tuneflow.core.design.fingerTarget
import com.tuneflow.core.design.focusOutline
import com.tuneflow.core.design.tr
import com.tuneflow.core.design.trMessage
import com.tuneflow.core.network.PlaylistFavoriteStore
import com.tuneflow.core.network.TrackFavoriteStore
import com.tuneflow.core.player.PlaybackQueue
import com.tuneflow.core.player.QueueItem
import com.tuneflow.feature.playback.Lyrics
import com.tuneflow.feature.playback.LyricsRenderer
import com.tuneflow.feature.playback.LyricsUiState
import com.tuneflow.feature.playback.songProgress
import com.tuneflow.feature.video.NativeVideoPlayerSurface
import com.tuneflow.feature.video.VideoUiState
import com.tuneflow.feature.video.VideoViewModel
import com.tuneflow.feature.video.activeSession
import com.tuneflow.feature.video.activeTrackDetails
import com.tuneflow.feature.video.hasVisiblePlayer
import com.tuneflow.feature.video.isFullscreen
import com.tuneflow.feature.video.isVideoSessionActive
import kotlin.math.roundToInt
import android.view.KeyEvent as AndroidKeyEvent

internal const val NOW_PLAYING_WIDGET_HEIGHT_DP = 224
private const val NOW_PLAYING_COMPACT_HEIGHT_DP = 108

@Composable
@Suppress("CyclomaticComplexMethod")
internal fun TuneFlowShellLayout(
    currentSection: NavSection,
    currentDestination: ShellDestination,
    navigationDepth: Int,
    premiumFeaturesEnabled: Boolean,
    showNowPlaying: Boolean,
    username: String,
    currentTimeText: String,
    appVersionName: String,
    playbackQueue: PlaybackQueue,
    playbackPositionMs: Long,
    screensaverActive: Boolean,
    lyricsState: LyricsUiState,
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
    videoViewModel: VideoViewModel,
    videoState: VideoUiState,
    videoOverlayHost: FrameLayout,
    preselectedPlaylistId: String?,
    focusRestoreTarget: com.tuneflow.feature.browse.BrowseFocusTarget?,
    streamModeLabel: String,
    autoFocusNowPlayingTransport: Boolean,
    onSectionSelected: (NavSection) -> Unit,
    onNowPlaying: () -> Unit,
    onCycleStreamMode: () -> Unit,
    onNowPlayingAutoFocusConsumed: () -> Unit,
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
    showExitPrompt: Boolean,
    favoriteErrorMessage: String?,
    onOpenAbout: () -> Unit,
) {
    val videoSurfacePlayer by videoViewModel.surfacePlayer.collectAsState()
    var videoViewportBounds by remember { mutableStateOf<IntRect?>(null) }
    var videoRailViewportBounds by remember { mutableStateOf<IntRect?>(null) }
    var rootSize by remember { mutableStateOf(IntSize.Zero) }
    val density = LocalDensity.current
    BackHandler(enabled = videoState.isFullscreen) {
        videoViewModel.exitFullscreen()
    }

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .onSizeChanged { rootSize = it }
                .onPreviewKeyEvent { event ->
                    event.type == KeyEventType.KeyDown &&
                        handleVideoModeMediaKey(
                            event.nativeKeyEvent.keyCode,
                            videoViewModel,
                        )
                }
                .background(MaterialTheme.colorScheme.background),
    ) {
        // The same screen in both layouts: turning the phone moves it without starting it over.
        val page: @Composable () -> Unit = {
            ShellContent(
                currentDestination = currentDestination,
                navigationDepth = navigationDepth,
                premiumFeaturesEnabled = premiumFeaturesEnabled,
                preselectedPlaylistId = preselectedPlaylistId,
                focusRestoreTarget = focusRestoreTarget,
                playbackQueue = playbackQueue,
                playbackPositionMs = playbackPositionMs,
                homeViewModel = homeViewModel,
                favoriteStore = favoriteStore,
                playlistFavoriteStore = playlistFavoriteStore,
                recentPlaylistIds = recentPlaylistIds,
                albumsViewModel = albumsViewModel,
                homeCategoryViewModel = homeCategoryViewModel,
                albumDetailViewModel = albumDetailViewModel,
                artistDetailViewModel = artistDetailViewModel,
                playlistsViewModel = playlistsViewModel,
                searchViewModel = searchViewModel,
                playbackViewModel = playbackViewModel,
                videoViewModel = videoViewModel,
                streamModeLabel = streamModeLabel,
                onCycleStreamMode = onCycleStreamMode,
                autoFocusNowPlayingTransport = autoFocusNowPlayingTransport,
                onNowPlayingAutoFocusConsumed = onNowPlayingAutoFocusConsumed,
                onVideoViewportBoundsChanged = { videoViewportBounds = it },
                onFocusRestoreConsumed = onFocusRestoreConsumed,
                onOpenAlbum = onOpenAlbum,
                onOpenArtist = onOpenArtist,
                onOpenSection = onOpenSection,
                onOpenLibrary = onOpenLibrary,
                onOpenHomeCategory = onOpenHomeCategory,
                onOpenPlaylist = onOpenPlaylist,
                onPreselectedPlaylistConsumed = onPreselectedPlaylistConsumed,
                onOpenNowPlaying = onOpenNowPlaying,
                onPlayTracks = onPlayTracks,
                onShuffleTracks = onShuffleTracks,
                onPlayPlaylistTracks = onPlayPlaylistTracks,
                onShufflePlaylistTracks = onShufflePlaylistTracks,
            )
        }
        val latestPage by rememberUpdatedState(page)
        val movablePage = remember { movableContentOf { latestPage() } }
        val portrait = LocalPortraitScreen.current

        TuneFlowSafeArea {
            if (portrait) {
                TuneFlowScaledContent(scaleFactor = TUNEFLOW_PORTRAIT_SCALE) {
                    val playback by playbackViewModel.uiState.collectAsStateWithLifecycle()
                    PortraitShell(
                        currentSection = currentSection,
                        playbackQueue = playbackQueue,
                        playbackPositionMs =
                            (videoState as? VideoUiState.Playing)?.positionMs ?: playbackPositionMs,
                        isPlaying = playback.isPlaying,
                        showNowPlaying = showNowPlaying,
                        videoVisible = videoState.hasVisiblePlayer,
                        onVideoViewportBoundsChanged = { videoRailViewportBounds = it },
                        onSectionSelected = onSectionSelected,
                        onNowPlaying = onNowPlaying,
                        onTogglePlayPause = playbackViewModel::togglePlayPause,
                        onNext = playbackViewModel::next,
                        username = username,
                        currentTimeText = currentTimeText,
                        appVersionName = appVersionName,
                        onOpenAbout = onOpenAbout,
                        page = movablePage,
                    )
                }
            } else {
                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .clip(TuneFlowShapes.surface)
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .border(
                                width = 1.dp,
                                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.18f),
                                shape = TuneFlowShapes.surface,
                            ),
                ) {
                    TuneFlowScaledContent(scaleFactor = TUNEFLOW_SCREEN_SCALE) {
                        Row(
                            modifier = Modifier.fillMaxSize().padding(compactOr(8.dp, 22.dp)),
                        ) {
                            TuneFlowChromeColors {
                                NavRail(
                                    currentSection = currentSection,
                                    playbackQueue = playbackQueue,
                                    playbackPositionMs =
                                        (videoState as? VideoUiState.Playing)?.positionMs ?: playbackPositionMs,
                                    videoVisible = videoState.hasVisiblePlayer,
                                    onVideoViewportBoundsChanged = { videoRailViewportBounds = it },
                                    onSectionSelected = onSectionSelected,
                                    onNowPlaying = onNowPlaying,
                                    isNowPlayingActive = showNowPlaying,
                                    username = username,
                                    currentTimeText = currentTimeText,
                                    appVersionName = appVersionName,
                                    onOpenAbout = onOpenAbout,
                                )
                            }

                            Spacer(Modifier.width(TuneFlowSpacing.l))

                            Box(
                                modifier =
                                    Modifier
                                        .weight(1f)
                                        .fillMaxHeight(),
                            ) {
                                movablePage()
                            }
                        }
                    }
                }
            }
        }

        ExitPromptBanner(
            visible = showExitPrompt,
            modifier =
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 28.dp),
        )

        FavoriteFeedbackBanner(
            message = favoriteErrorMessage?.let { trMessage(it) },
            modifier =
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = if (showExitPrompt) 84.dp else 28.dp),
        )

        if (screensaverActive) {
            TuneFlowImmersiveColors {
                // A touch outside the buttons closes the view and never reaches the screen behind.
                val dismiss = LocalFullScreenControls.current?.onDismiss
                Box(
                    modifier =
                        Modifier.fillMaxSize().clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { dismiss?.invoke() },
                ) {
                    PlaybackScreensaverOverlay(
                        playbackQueue = playbackQueue,
                        playbackPositionMs = playbackPositionMs,
                        lyricsState = lyricsState,
                        premiumFeaturesEnabled = premiumFeaturesEnabled,
                        currentTimeText = currentTimeText,
                    )
                }
            }
        }

        val playerContainerBounds =
            if (videoState.isFullscreen) {
                IntRect(0, 0, rootSize.width, rootSize.height)
            } else if (currentDestination == ShellDestination.NowPlaying) {
                videoViewportBounds ?: videoRailViewportBounds
            } else {
                videoRailViewportBounds
            }
        val playerBounds = playerContainerBounds?.let(::fitYouTubePlayerBounds)
        FullscreenVideoBackdrop(visible = videoState.isFullscreen)
        if (videoState.hasVisiblePlayer && playerBounds != null && playerBounds.width > 0 && playerBounds.height > 0) {
            val playerModifier =
                with(density) {
                    Modifier
                        .offset { IntOffset(playerBounds.left, playerBounds.top) }
                        .size(playerBounds.width.toDp(), playerBounds.height.toDp())
                }
            Box(
                modifier =
                    playerModifier
                        .background(Color.Black),
            )
            key(videoState.activeSession) {
                TuneFlowImmersiveColors {
                    NativeVideoPlayerSurface(
                        player = videoSurfacePlayer,
                        trackDetails = requireNotNull(videoState.activeTrackDetails),
                        host = videoOverlayHost,
                        bounds = playerBounds,
                        requestFocus = videoState.isFullscreen,
                        onKeyEvent = { event ->
                            handleVideoOverlayMediaKey(event, videoViewModel)
                        },
                        onExitFullscreen = videoViewModel::exitFullscreen,
                        onChooseAnother = videoViewModel::chooseAnother,
                        onStop = videoViewModel::stopVideo,
                    )
                }
            }
        }
    }
}

@Composable
private fun FullscreenVideoBackdrop(visible: Boolean) {
    if (visible) Box(modifier = Modifier.fillMaxSize().background(Color.Black))
}

internal fun fitYouTubePlayerBounds(container: IntRect): IntRect {
    if (container.width <= 0 || container.height <= 0) return container
    val widthAtContainerHeight =
        (container.height.toLong() * YOUTUBE_PLAYER_ASPECT_WIDTH / YOUTUBE_PLAYER_ASPECT_HEIGHT).toInt()
    val fittedWidth: Int
    val fittedHeight: Int
    if (widthAtContainerHeight <= container.width) {
        fittedWidth = widthAtContainerHeight
        fittedHeight = container.height
    } else {
        fittedWidth = container.width
        fittedHeight =
            (container.width.toLong() * YOUTUBE_PLAYER_ASPECT_HEIGHT / YOUTUBE_PLAYER_ASPECT_WIDTH).toInt()
    }
    val left = container.left + (container.width - fittedWidth) / 2
    val top = container.top + (container.height - fittedHeight) / 2
    return IntRect(
        left = left,
        top = top,
        right = left + fittedWidth,
        bottom = top + fittedHeight,
    )
}

private const val YOUTUBE_PLAYER_ASPECT_WIDTH = 16L
private const val YOUTUBE_PLAYER_ASPECT_HEIGHT = 9L

private fun handleVideoOverlayMediaKey(
    event: AndroidKeyEvent,
    videoViewModel: VideoViewModel,
): Boolean {
    if (event.action != AndroidKeyEvent.ACTION_DOWN || isYouTubeProviderKey(event.keyCode)) return false
    return handleVideoModeMediaKey(event.keyCode, videoViewModel)
}

internal fun handleVideoModeMediaKey(
    keyCode: Int,
    videoViewModel: VideoViewModel,
): Boolean {
    if (!videoViewModel.uiState.value.isVideoSessionActive) return false
    return when (keyCode) {
        AndroidKeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
        AndroidKeyEvent.KEYCODE_HEADSETHOOK,
        -> videoViewModel.togglePlayPause()
        AndroidKeyEvent.KEYCODE_MEDIA_PLAY -> videoViewModel.play()
        AndroidKeyEvent.KEYCODE_MEDIA_PAUSE -> videoViewModel.pause()
        AndroidKeyEvent.KEYCODE_MEDIA_STOP -> {
            videoViewModel.stopVideo()
            true
        }
        AndroidKeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> videoViewModel.seekBy(10_000L)
        AndroidKeyEvent.KEYCODE_MEDIA_REWIND -> videoViewModel.seekBy(-10_000L)
        AndroidKeyEvent.KEYCODE_MEDIA_NEXT -> {
            videoViewModel.nextTrack()
        }
        AndroidKeyEvent.KEYCODE_MEDIA_PREVIOUS -> {
            videoViewModel.previousTrack()
        }
        else -> false
    }
}

internal fun isYouTubeProviderKey(keyCode: Int): Boolean =
    keyCode == AndroidKeyEvent.KEYCODE_DPAD_CENTER ||
        keyCode == AndroidKeyEvent.KEYCODE_ENTER ||
        keyCode == AndroidKeyEvent.KEYCODE_NUMPAD_ENTER ||
        keyCode == AndroidKeyEvent.KEYCODE_DPAD_LEFT ||
        keyCode == AndroidKeyEvent.KEYCODE_DPAD_RIGHT ||
        keyCode == AndroidKeyEvent.KEYCODE_DPAD_UP ||
        keyCode == AndroidKeyEvent.KEYCODE_DPAD_DOWN ||
        keyCode == AndroidKeyEvent.KEYCODE_BACK

@Composable
internal fun NavRail(
    currentSection: NavSection,
    playbackQueue: PlaybackQueue,
    playbackPositionMs: Long,
    videoVisible: Boolean,
    onVideoViewportBoundsChanged: (IntRect?) -> Unit,
    onSectionSelected: (NavSection) -> Unit,
    onNowPlaying: () -> Unit,
    isNowPlayingActive: Boolean,
    username: String,
    currentTimeText: String,
    appVersionName: String,
    onOpenAbout: () -> Unit,
) {
    Column(
        modifier =
            Modifier
                .width(148.dp)
                .fillMaxHeight()
                .clip(TuneFlowShapes.container)
                .background(MaterialTheme.colorScheme.background)
                .padding(vertical = compactOr(6.dp, 20.dp), horizontal = 10.dp),
        verticalArrangement = Arrangement.spacedBy(compactOr(4.dp, 8.dp)),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ProfileHeader(
            username = username,
            currentTimeText = currentTimeText,
            appVersionName = appVersionName,
            onOpenAbout = onOpenAbout,
        )

        NavSection.entries.forEach { section ->
            NavRailItem(
                label = tr(section.title),
                icon = section.icon,
                selected = currentSection == section && !isNowPlayingActive,
                onClick = { onSectionSelected(section) },
            )
        }

        Spacer(modifier = Modifier.weight(1f))

        NowPlayingRailWidget(
            playbackQueue = playbackQueue,
            playbackPositionMs = playbackPositionMs,
            videoVisible = videoVisible,
            onVideoViewportBoundsChanged = onVideoViewportBoundsChanged,
            selected = isNowPlayingActive,
            onClick = onNowPlaying,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
internal fun ProfileHeader(
    username: String,
    currentTimeText: String,
    appVersionName: String,
    onOpenAbout: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    var longPressHandled by remember { mutableStateOf(false) }
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .fingerTarget()
                .clip(CircleShape)
                .background(
                    if (focused) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        Color.Transparent
                    },
                )
                .focusOutline(focused, CircleShape, restingColor = Color.Transparent)
                .onPreviewKeyEvent { event ->
                    when (
                        profileAboutKeyAction(
                            keyCode = event.nativeKeyEvent.keyCode,
                            action = event.nativeKeyEvent.action,
                            repeatCount = event.nativeKeyEvent.repeatCount,
                            longPressHandled = longPressHandled,
                        )
                    ) {
                        ProfileAboutKeyAction.Ignore -> false
                        ProfileAboutKeyAction.Consume -> true
                        ProfileAboutKeyAction.Reset -> {
                            val shouldOpenOnTap =
                                event.nativeKeyEvent.action == AndroidKeyEvent.ACTION_UP &&
                                    !longPressHandled &&
                                    (
                                        event.nativeKeyEvent.keyCode == AndroidKeyEvent.KEYCODE_DPAD_CENTER ||
                                            event.nativeKeyEvent.keyCode == AndroidKeyEvent.KEYCODE_ENTER ||
                                            event.nativeKeyEvent.keyCode == AndroidKeyEvent.KEYCODE_NUMPAD_ENTER
                                    )
                            longPressHandled = false
                            if (shouldOpenOnTap) {
                                onOpenAbout()
                            }
                            true
                        }
                        ProfileAboutKeyAction.OpenAbout -> {
                            longPressHandled = true
                            onOpenAbout()
                            true
                        }
                    }
                }
                .onFocusChanged { focusState -> focused = focusState.isFocused }
                .semantics {
                    role = Role.Button
                    contentDescription =
                        tr("User profile: {0}. ", username.ifBlank { "TuneFlowX" }) +
                        tr("App version {0}. Select or hold for app information and log out.", appVersionName)
                    onClick {
                        onOpenAbout()
                        true
                    }
                    onLongClick {
                        onOpenAbout()
                        true
                    }
                }
                .focusable()
                // Touch screens: the remote control is handled by the key events above.
                .pointerInput(onOpenAbout) {
                    detectTapGestures(onTap = { onOpenAbout() }, onLongPress = { onOpenAbout() })
                }
                .padding(TuneFlowSpacing.xs),
        horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xxs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (LocalCompactScreen.current) {
            SettingsBadge()
        } else {
            Box(
                modifier =
                    Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = username.ifBlank { "TuneFlowX" }.take(1).uppercase(),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        }
        Text(
            text = currentTimeText,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
    }
}

/** A round badge with the sliders of the settings, in place of the first letter of the user on a phone. */
@Composable
private fun SettingsBadge() {
    val accent = MaterialTheme.colorScheme.onPrimaryContainer
    Box(
        modifier =
            Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(22.dp)) {
            val stroke = 2.dp.toPx()
            val knobs = listOf(0.3f to 0.25f, 0.7f to 0.5f, 0.4f to 0.75f)
            knobs.forEach { (position, height) ->
                val y = size.height * height
                drawLine(accent, Offset(0f, y), Offset(size.width, y), strokeWidth = stroke, cap = StrokeCap.Round)
                drawCircle(accent, radius = 3.5.dp.toPx(), center = Offset(size.width * position, y))
            }
        }
    }
}

internal enum class ProfileAboutKeyAction {
    Ignore,
    Consume,
    Reset,
    OpenAbout,
}

internal fun profileAboutKeyAction(
    keyCode: Int,
    action: Int,
    repeatCount: Int,
    longPressHandled: Boolean,
): ProfileAboutKeyAction {
    val isSelectKey =
        keyCode == AndroidKeyEvent.KEYCODE_DPAD_CENTER ||
            keyCode == AndroidKeyEvent.KEYCODE_ENTER ||
            keyCode == AndroidKeyEvent.KEYCODE_NUMPAD_ENTER
    return when {
        !isSelectKey -> ProfileAboutKeyAction.Ignore
        action == AndroidKeyEvent.ACTION_UP -> ProfileAboutKeyAction.Reset
        action != AndroidKeyEvent.ACTION_DOWN -> ProfileAboutKeyAction.Consume
        repeatCount == 0 -> ProfileAboutKeyAction.Reset
        longPressHandled -> ProfileAboutKeyAction.Consume
        else -> ProfileAboutKeyAction.OpenAbout
    }
}

@Composable
private fun NavRailItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val active = selected || focused

    TuneFlowActionSurface(
        modifier =
            Modifier
                .fillMaxWidth()
                .semantics {
                    role = Role.Tab
                    this.selected = selected
                    contentDescription =
                        tr("{0} navigation tab. ", label) + if (selected) tr("Selected.") else ""
                },
        selected = selected,
        shape = if (LocalCompactScreen.current) CircleShape else RoundedCornerShape(24.dp),
        contentPadding =
            androidx.compose.foundation.layout.PaddingValues(
                // Narrow enough on the sides for "Bibliothèque" to fit on one line.
                horizontal = 10.dp,
                vertical = compactOr(10.dp, 16.dp),
            ),
        onFocusedChange = { focused = it },
        onClick = onClick,
    ) {
        val color =
            when {
                selected -> MaterialTheme.colorScheme.primary
                active -> MaterialTheme.colorScheme.onSurface
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }
        if (LocalCompactScreen.current) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
                color = color,
                maxLines = 1,
            )
        } else {
            // A television has the room: the icon above the label, as in a Material Design 3 navigation rail.
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(26.dp), tint = color)
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = color,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
@Suppress("CyclomaticComplexMethod")
internal fun NowPlayingRailWidget(
    playbackQueue: PlaybackQueue,
    playbackPositionMs: Long,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    interactive: Boolean = true,
    videoVisible: Boolean = false,
    onVideoViewportBoundsChanged: (IntRect?) -> Unit = {},
) {
    var focused by remember { mutableStateOf(false) }
    // The small menu of a phone has no room for the picture, except while a video plays in it.
    val compact = LocalCompactScreen.current && !videoVisible
    val active = interactive && (selected || focused)
    val currentItem = playbackQueue.currentItem
    val durationMs = currentItem?.durationMs ?: 0L
    val positionMs = playbackPositionMs.coerceAtLeast(0L)
    val progress =
        if (durationMs > 0L) {
            (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }

    Box(
        modifier =
            modifier
                .height(if (compact) NOW_PLAYING_COMPACT_HEIGHT_DP.dp else NOW_PLAYING_WIDGET_HEIGHT_DP.dp)
                .then(
                    if (interactive) {
                        Modifier
                            .onFocusChanged { focusState -> focused = focusState.isFocused }
                            .focusable()
                    } else {
                        Modifier
                    },
                )
                .clip(TuneFlowShapes.card)
                .background(
                    if (active) {
                        MaterialTheme.colorScheme.surfaceVariant
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.22f)
                    },
                )
                .focusOutline(focused, TuneFlowShapes.card, restingColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.18f))
                .then(if (interactive) Modifier.clickable(onClick = onClick) else Modifier)
                .semantics(mergeDescendants = true) {
                    role = Role.Button
                    contentDescription =
                        if (currentItem != null) {
                            tr("Now Playing: {0} by {1}. Select to open player.", currentItem.title, currentItem.artist)
                        } else {
                            tr("Now Playing: Nothing playing.")
                        }
                    stateDescription =
                        if (currentItem?.isLive == true) {
                            tr("Live")
                        } else {
                            tr("{0} of {1}", railFormatTime(positionMs), railFormatTime(durationMs))
                        }
                }
                .padding(TuneFlowSpacing.s),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xxs),
        ) {
            Text(
                text = tr("Now Playing"),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = if (active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            if (!compact) {
                RailArtworkViewport(
                    currentItem = currentItem,
                    videoVisible = videoVisible,
                    onVideoViewportBoundsChanged = onVideoViewportBoundsChanged,
                )
            }

            RailMarqueeText(
                text = currentItem?.title ?: tr("Nothing playing"),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (!compact) {
                RailMarqueeText(
                    text =
                        listOfNotNull(
                            currentItem?.artist?.takeIf { it.isNotBlank() },
                            currentItem?.album?.takeIf { it.isNotBlank() },
                        ).joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            if (currentItem?.isLive == true) {
                Text(
                    text = tr("Live"),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                )
            } else {
                RailProgress(progress, positionMs, durationMs)
            }
        }
    }
}

@Composable
private fun RailProgress(
    progress: Float,
    positionMs: Long,
    durationMs: Long,
) {
    LinearProgressIndicator(
        progress = { progress },
        modifier =
            Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(TuneFlowShapes.progressTrack),
        trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f),
    )
    Text(
        text = "${railFormatTime(positionMs)} / ${railFormatTime(durationMs)}",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun PlaybackScreensaverOverlay(
    playbackQueue: PlaybackQueue,
    playbackPositionMs: Long,
    lyricsState: LyricsUiState,
    premiumFeaturesEnabled: Boolean,
    currentTimeText: String,
) {
    val radio = playbackQueue.currentItem?.takeIf { it.isLive }
    if (radio != null) {
        RadioAmbientOverlay(station = radio, currentTimeText = currentTimeText)
    } else {
        MusicScreensaverOverlay(playbackQueue, playbackPositionMs, lyricsState, premiumFeaturesEnabled, currentTimeText)
    }
}

@Composable
private fun MusicScreensaverOverlay(
    playbackQueue: PlaybackQueue,
    playbackPositionMs: Long,
    lyricsState: LyricsUiState,
    premiumFeaturesEnabled: Boolean,
    currentTimeText: String,
) {
    if (premiumFeaturesEnabled) {
        CinematicPlaybackScreensaverOverlay(
            playbackQueue = playbackQueue,
            playbackPositionMs = playbackPositionMs,
            lyricsState = lyricsState,
            currentTimeText = currentTimeText,
        )
        return
    }
    val currentItem = playbackQueue.currentItem ?: return
    val lyrics = resolveScreensaverLyrics(lyricsState, currentItem.id)
    val portrait = LocalPortraitScreen.current

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(Color.Black),
    ) {
        TuneFlowArtwork(
            model = currentItem.artUrl,
            contentDescription = null,
            width = 1280.dp,
            height = 720.dp,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
            alpha = 0.42f,
            placeholderText = currentItem.title,
            fallbackPainterResId = R.drawable.ic_tuneflow_brand,
        )
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.58f)),
        )

        NowPlayingRailWidget(
            playbackQueue = playbackQueue,
            playbackPositionMs = playbackPositionMs,
            selected = false,
            onClick = {},
            modifier =
                Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = if (portrait) 24.dp else 44.dp, bottom = 40.dp)
                    .width(190.dp),
            interactive = false,
        )

        if (lyrics != null) {
            Column(
                modifier =
                    Modifier
                        .then(
                            if (portrait) {
                                // Above the widget of the track, across the whole width.
                                Modifier
                                    .align(Alignment.TopCenter)
                                    .padding(start = TuneFlowSpacing.m, top = 52.dp, end = TuneFlowSpacing.m, bottom = 300.dp)
                                    .fillMaxWidth()
                            } else {
                                Modifier
                                    .align(Alignment.CenterEnd)
                                    .padding(vertical = 52.dp, horizontal = 64.dp)
                                    .width(470.dp)
                            },
                        )
                        .fillMaxHeight()
                        .clip(TuneFlowShapes.panel)
                        .background(Color.Black.copy(alpha = 0.34f))
                        .padding(TuneFlowSpacing.l),
                verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.m),
            ) {
                Text(
                    text = tr("Lyrics"),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                LyricsRenderer(
                    lyrics = lyrics,
                    positionMs = playbackPositionMs,
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    autoFollow = true,
                    interactive = false,
                    songProgress = songProgress(playbackPositionMs, currentItem.durationMs),
                )
            }
        }
    }
}

internal fun resolveScreensaverLyrics(
    lyricsState: LyricsUiState,
    currentTrackId: String,
): Lyrics? =
    (lyricsState as? LyricsUiState.Available)
        ?.takeIf { it.trackId == currentTrackId }
        ?.lyrics

private fun railFormatTime(ms: Long): String {
    if (ms <= 0L) return "00:00"
    val totalSec = ms / 1000
    val hours = totalSec / 3600
    val minutes = (totalSec % 3600) / 60
    val seconds = totalSec % 60
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%02d:%02d".format(minutes, seconds)
    }
}

@Composable
private fun RailArtworkViewport(
    currentItem: QueueItem?,
    videoVisible: Boolean,
    onVideoViewportBoundsChanged: (IntRect?) -> Unit,
) {
    LaunchedEffect(videoVisible) {
        if (!videoVisible) onVideoViewportBoundsChanged(null)
    }
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(84.dp)
                .onGloballyPositioned { coordinates ->
                    if (videoVisible) {
                        val bounds = coordinates.boundsInRoot()
                        onVideoViewportBoundsChanged(
                            IntRect(
                                left = bounds.left.roundToInt(),
                                top = bounds.top.roundToInt(),
                                right = bounds.right.roundToInt(),
                                bottom = bounds.bottom.roundToInt(),
                            ),
                        )
                    }
                }
                .clip(TuneFlowShapes.artwork)
                .background(
                    if (videoVisible) Color.Black else MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                ),
        contentAlignment = Alignment.Center,
    ) {
        if (!videoVisible) {
            TuneFlowArtwork(
                model = rememberItemPicture(currentItem),
                contentDescription = null,
                width = 128.dp,
                height = 92.dp,
                modifier = Modifier.fillMaxSize(),
                // The picture of a radio is its logo, shown whole.
                contentScale = if (currentItem?.isLive == true) ContentScale.Fit else ContentScale.Crop,
                placeholderText = currentItem?.title ?: tr("Nothing playing"),
                fallbackPainterResId = R.drawable.ic_tuneflow_brand,
            )
        }
    }
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
private fun RailMarqueeText(
    text: String,
    style: androidx.compose.ui.text.TextStyle,
    color: androidx.compose.ui.graphics.Color,
) {
    if (text.isBlank()) return

    Box(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = text,
            style = style,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Clip,
            softWrap = false,
            modifier = Modifier.basicMarquee().fillMaxWidth(),
        )
    }
}
