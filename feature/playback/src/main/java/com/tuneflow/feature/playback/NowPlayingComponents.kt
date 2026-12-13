package com.tuneflow.feature.playback

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.dp
import com.tuneflow.core.design.LocalCompactScreen
import com.tuneflow.core.design.LocalPortraitScreen
import com.tuneflow.core.design.LocalTuneFlowMotion
import com.tuneflow.core.design.TrackFavoriteButton
import com.tuneflow.core.design.TuneFlowActionSurface
import com.tuneflow.core.design.TuneFlowArtwork
import com.tuneflow.core.design.TuneFlowIcons
import com.tuneflow.core.design.TuneFlowShapes
import com.tuneflow.core.design.TuneFlowSpacing
import com.tuneflow.core.design.animateTuneFlowFocusScale
import com.tuneflow.core.design.fingerTarget
import com.tuneflow.core.design.focusOutline
import com.tuneflow.core.design.tr
import com.tuneflow.core.design.trMessage
import com.tuneflow.core.network.TrackFavoriteState
import com.tuneflow.core.player.PlaybackMode
import com.tuneflow.core.player.QueueItem
import com.tuneflow.feature.video.VideoActionButton
import com.tuneflow.feature.video.VideoControlIconButton
import com.tuneflow.feature.video.VideoErrorCard
import com.tuneflow.feature.video.VideoUiState
import com.tuneflow.feature.video.hasVisiblePlayer
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
import com.tuneflow.feature.video.R as VideoR

@Composable
internal fun VideoMiniViewport(onBoundsChanged: (IntRect) -> Unit) {
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .then(if (LocalPortraitScreen.current) Modifier.aspectRatio(16f / 9f) else Modifier.height(270.dp))
                .onGloballyPositioned { coordinates ->
                    val bounds = coordinates.boundsInRoot()
                    onBoundsChanged(
                        IntRect(
                            left = bounds.left.roundToInt(),
                            top = bounds.top.roundToInt(),
                            right = bounds.right.roundToInt(),
                            bottom = bounds.bottom.roundToInt(),
                        ),
                    )
                }
                .clip(TuneFlowShapes.container)
                .background(androidx.compose.ui.graphics.Color.Black)
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.30f),
                    shape = TuneFlowShapes.container,
                ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = tr("Loading YouTube..."),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
@Suppress("CyclomaticComplexMethod")
internal fun NowPlayingPrimaryColumn(
    item: QueueItem?,
    state: NowPlayingUiState,
    playlistName: String?,
    videoState: VideoUiState,
    artSize: Dp,
    artFrameHeight: Dp,
    streamModeLabel: String,
    activePanel: NowPlayingPanel,
    hasLyrics: Boolean,
    videoPreferred: Boolean,
    videoPreferenceEnabled: Boolean,
    showVideoPreference: Boolean,
    favoriteState: TrackFavoriteState,
    onCycleStreamMode: () -> Unit,
    onToggleQueue: () -> Unit,
    onToggleLyrics: () -> Unit,
    onVideoAction: () -> Unit,
    onToggleVideoPreference: () -> Unit,
    onToggleFavorite: () -> Unit,
    onEnterFullscreen: () -> Unit,
    onStopVideo: () -> Unit,
    onVideoViewportBoundsChanged: (IntRect?) -> Unit,
    onCyclePlaybackMode: () -> Unit,
    onRetry: () -> Unit,
    onSeek: (Long) -> Unit,
    onPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    compactTransport: Boolean,
    autoFocusTransport: Boolean,
    autoFocusStreamMode: Boolean,
    autoFocusQueue: Boolean,
    autoFocusLyrics: Boolean,
    autoFocusVideo: Boolean,
    onAutoFocusConsumed: () -> Unit,
    onStreamModeFocusConsumed: () -> Unit,
    onQueueFocusConsumed: () -> Unit,
    onLyricsFocusConsumed: () -> Unit,
    onVideoFocusConsumed: () -> Unit,
    modifier: Modifier = Modifier,
    links: TrackLinks = TrackLinks(),
) {
    LaunchedEffect(videoState.hasVisiblePlayer) {
        if (!videoState.hasVisiblePlayer) onVideoViewportBoundsChanged(null)
    }
    // A phone held sideways, with nothing open: the cover on the left as tall as the screen, every control beside it.
    val sideBySide =
        LocalCompactScreen.current && !LocalPortraitScreen.current &&
            !videoState.hasVisiblePlayer && activePanel == NowPlayingPanel.None
    val fillsWithCover =
        (LocalCompactScreen.current || LocalPortraitScreen.current) && !videoState.hasVisiblePlayer && !sideBySide
    val controls: @Composable ColumnScope.() -> Unit = {
        TrackMetadata(item = item, playlistName = playlistName)
        StreamControlRow(
            streamModeLabel = streamModeLabel,
            bitrateLabel = item?.streamBitrateLabel ?: "--",
            activePanel = activePanel,
            hasLyrics = hasLyrics,
            videoPreferred = videoPreferred,
            videoPreferenceEnabled = videoPreferenceEnabled,
            showVideoPreference = showVideoPreference,
            favoriteState = favoriteState,
            videoState = videoState,
            videoEnabled = item != null,
            onCycleStreamMode = onCycleStreamMode,
            autoFocusStreamMode = autoFocusStreamMode,
            onStreamModeFocusConsumed = onStreamModeFocusConsumed,
            onToggleQueue = onToggleQueue,
            links = links,
            onToggleLyrics = onToggleLyrics,
            onVideoAction = onVideoAction,
            onToggleVideoPreference = onToggleVideoPreference,
            onToggleFavorite = onToggleFavorite,
            playbackMode = state.playbackMode,
            onCyclePlaybackMode = onCyclePlaybackMode,
            autoFocusQueue = autoFocusQueue,
            autoFocusLyrics = autoFocusLyrics,
            autoFocusVideo = autoFocusVideo,
            onQueueFocusConsumed = onQueueFocusConsumed,
            onLyricsFocusConsumed = onLyricsFocusConsumed,
            onVideoFocusConsumed = onVideoFocusConsumed,
        )

        (videoState as? VideoUiState.Error)?.let { error ->
            VideoErrorCard(message = error.message, onRetry = onVideoAction)
        }
        (videoState as? VideoUiState.Unavailable)?.let { unavailable ->
            Text(
                text = trMessage(unavailable.message),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        state.audioStatusMessage(videoState)?.let {
            PlaybackStatusCard(
                message = it,
                onRetry = onRetry.takeIf { state.canRetry },
            )
        }

        if (!fillsWithCover) {
            Spacer(modifier = Modifier.weight(1f))
        }
        PlaybackProgress(
            positionMs = (videoState as? VideoUiState.Playing)?.positionMs ?: state.positionMs,
            durationMs = (videoState as? VideoUiState.Playing)?.durationMs ?: state.durationMs,
            onSeek = onSeek,
        )
        TransportControls(
            isPlaying = (videoState as? VideoUiState.Playing)?.isPlaying ?: state.isPlaying,
            videoActive = videoState.hasVisiblePlayer,
            videoFocusRequestId =
                when (videoState) {
                    is VideoUiState.Loading -> videoState.focusRequestId
                    is VideoUiState.Playing -> videoState.focusRequestId
                    else -> 0L
                },
            onPrevious = onPrevious,
            onTogglePlayPause = onTogglePlayPause,
            onNext = onNext,
            onEnterFullscreen = onEnterFullscreen,
            onStopVideo = onStopVideo,
            compact = compactTransport,
            autoFocusTransport = autoFocusTransport,
            onAutoFocusConsumed = onAutoFocusConsumed,
        )
    }
    if (sideBySide) {
        Row(
            modifier = modifier,
            horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.m),
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxHeight().aspectRatio(1f, matchHeightConstraintsFirst = true)) {
                ArtworkCard(
                    item = item,
                    artSize = (minOf(maxWidth, maxHeight) - TuneFlowSpacing.s * 2).coerceAtLeast(0.dp),
                    artFrameHeight = maxHeight,
                    alignment = Alignment.Center,
                )
            }
            Column(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.s),
                content = controls,
            )
        }
    } else {
        Column(
            modifier = modifier,
            verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.s),
        ) {
            NowPlayingVisual(
                videoVisible = videoState.hasVisiblePlayer,
                item = item,
                artSize = artSize,
                artFrameHeight = artFrameHeight,
                onVideoViewportBoundsChanged = onVideoViewportBoundsChanged,
            )
            controls()
        }
    }
}

/** The video when one is playing, otherwise the cover. */
@Composable
private fun ColumnScope.NowPlayingVisual(
    videoVisible: Boolean,
    item: QueueItem?,
    artSize: Dp,
    artFrameHeight: Dp,
    onVideoViewportBoundsChanged: (IntRect?) -> Unit,
) {
    when {
        videoVisible -> VideoMiniViewport(onBoundsChanged = onVideoViewportBoundsChanged)
        // Held upright, the cover is as large as the room left allows.
        LocalPortraitScreen.current ->
            BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                ArtworkCard(
                    item = item,
                    artSize = (minOf(maxWidth, maxHeight) - 20.dp).coerceAtLeast(0.dp),
                    artFrameHeight = maxHeight,
                    alignment = Alignment.Center,
                )
            }
        !LocalCompactScreen.current ->
            ArtworkCard(item = item, artSize = artSize, artFrameHeight = artFrameHeight)
        // On a phone the cover takes the room left once every control has its own.
        else ->
            BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                val frameHeight = minOf(artFrameHeight, maxHeight)
                ArtworkCard(
                    item = item,
                    artSize = minOf(artSize, (frameHeight - 20.dp).coerceAtLeast(0.dp)),
                    artFrameHeight = frameHeight,
                )
            }
    }
}

@Composable
internal fun ArtworkCard(
    item: QueueItem?,
    artSize: Dp,
    artFrameHeight: Dp,
    alignment: Alignment = Alignment.CenterStart,
) {
    val motion = LocalTuneFlowMotion.current
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(artFrameHeight)
                .clip(TuneFlowShapes.artwork)
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.82f))
                .animateContentSize()
                .padding(TuneFlowSpacing.s),
        contentAlignment = alignment,
    ) {
        AnimatedContent(
            targetState = item,
            transitionSpec = {
                if (motion.enabled) {
                    fadeIn(tween(320, easing = FastOutSlowInEasing)) togetherWith fadeOut(tween(180))
                } else {
                    fadeIn(snap()) togetherWith fadeOut(snap())
                }
            },
            contentKey = { it?.id },
            label = "now-playing-foreground-art",
        ) { targetItem ->
            Box(
                modifier =
                    Modifier
                        .size(artSize)
                        .clip(TuneFlowShapes.artwork)
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.78f)),
                contentAlignment = Alignment.Center,
            ) {
                TuneFlowArtwork(
                    model = targetItem?.artUrl,
                    contentDescription = targetItem?.title,
                    width = artSize,
                    height = artSize,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    placeholderText = targetItem?.title,
                    animateNoCover = true,
                    fallbackPainterResId = R.drawable.ic_tuneflow_brand,
                )
            }
        }
    }
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
internal fun TrackMetadata(
    item: QueueItem?,
    playlistName: String?,
) {
    val motion = LocalTuneFlowMotion.current
    AnimatedContent(
        targetState = item,
        transitionSpec = {
            if (motion.enabled) {
                fadeIn(tween(260, delayMillis = 80, easing = FastOutSlowInEasing)) togetherWith fadeOut(tween(140))
            } else {
                fadeIn(snap()) togetherWith fadeOut(snap())
            }
        },
        contentKey = { it?.id },
        label = "now-playing-metadata",
    ) { targetItem ->
        Column(verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xxs)) {
            Text(
                text = targetItem?.title ?: tr("Nothing playing"),
                style =
                    if (LocalCompactScreen.current) {
                        MaterialTheme.typography.headlineSmall
                    } else {
                        MaterialTheme.typography.headlineLarge
                    },
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = targetItem?.artist ?: "",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Clip,
                modifier = Modifier.fillMaxWidth().basicMarquee(),
            )
            Text(
                text = targetItem?.album ?: "",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            playlistContextLabel(playlistName)?.let { label ->
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

internal fun playlistContextLabel(playlistName: String?): String? =
    playlistName
        ?.trim()
        ?.takeIf(String::isNotEmpty)
        ?.let { tr("Playlist • {0}", it) }

@Composable
internal fun StreamBadge(label: String) {
    StreamMetaBadge(label = label)
}

@Composable
internal fun StreamModeButton(
    label: String,
    onClick: () -> Unit,
    requestFocus: Boolean = false,
    onRequestedFocusApplied: () -> Unit = {},
) {
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(requestFocus) {
        if (requestFocus) {
            focusRequester.requestFocus()
            onRequestedFocusApplied()
        }
    }

    TuneFlowActionSurface(
        onClick = onClick,
        modifier =
            Modifier
                .size(44.dp)
                .focusRequester(focusRequester)
                .semantics {
                    role = Role.Button
                    contentDescription = tr("Audio stream format: {0}. Select to switch format.", label)
                },
        shape = CircleShape,
        contentPadding = PaddingValues(0.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StreamControlRow(
    streamModeLabel: String,
    bitrateLabel: String,
    activePanel: NowPlayingPanel,
    hasLyrics: Boolean,
    videoState: VideoUiState,
    videoEnabled: Boolean,
    videoPreferred: Boolean,
    videoPreferenceEnabled: Boolean,
    showVideoPreference: Boolean,
    favoriteState: TrackFavoriteState,
    playbackMode: PlaybackMode,
    onCycleStreamMode: () -> Unit,
    autoFocusStreamMode: Boolean,
    onStreamModeFocusConsumed: () -> Unit,
    onToggleQueue: () -> Unit,
    onToggleLyrics: () -> Unit,
    onVideoAction: () -> Unit,
    onToggleVideoPreference: () -> Unit,
    onToggleFavorite: () -> Unit,
    onCyclePlaybackMode: () -> Unit,
    autoFocusQueue: Boolean,
    autoFocusLyrics: Boolean,
    autoFocusVideo: Boolean,
    onQueueFocusConsumed: () -> Unit,
    onLyricsFocusConsumed: () -> Unit,
    onVideoFocusConsumed: () -> Unit,
    links: TrackLinks = TrackLinks(),
) {
    val controls: @Composable () -> Unit = {
        StreamModeButton(
            label = streamModeLabel,
            onClick = onCycleStreamMode,
            requestFocus = autoFocusStreamMode,
            onRequestedFocusApplied = onStreamModeFocusConsumed,
        )
        StreamBadge(label = bitrateLabel)
        PlaybackModeIconButton(
            playbackMode = playbackMode,
            onClick = onCyclePlaybackMode,
        )
        TrackFavoriteButton(
            isFavorite = favoriteState.isFavorite,
            isPending = favoriteState.isPending,
            onClick = onToggleFavorite,
            modifier = Modifier.size(44.dp),
            shape = CircleShape,
        )
        QueueToggleIconButton(
            active = activePanel == NowPlayingPanel.TrackList,
            onClick = onToggleQueue,
            requestFocus = autoFocusQueue,
            onRequestedFocusApplied = onQueueFocusConsumed,
        )
        TrackLinkButtons(links)
        if (hasLyrics) {
            LyricsToggleButton(
                active = activePanel == NowPlayingPanel.Lyrics,
                onClick = onToggleLyrics,
                requestFocus = autoFocusLyrics,
                onRequestedFocusApplied = onLyricsFocusConsumed,
            )
        }
        LocalComfortRequest.current?.let { openComfort ->
            TuneFlowActionSurface(
                onClick = openComfort,
                modifier =
                    Modifier
                        .size(44.dp)
                        .semantics {
                            role = Role.Button
                            contentDescription = tr("Sleep timer and alarm")
                        },
                contentPadding = PaddingValues(0.dp),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = TuneFlowIcons.Moon,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
        LocalFullScreenRequest.current?.let { showFullScreen ->
            VideoControlIconButton(
                iconResId = R.drawable.ic_full_screen,
                contentDescription = tr("Show full screen"),
                stateDescription = null,
                accent = false,
                onClick = showFullScreen,
                modifier = Modifier.size(44.dp),
            )
        }
        if (showVideoPreference) {
            VideoPreferenceToggleButton(
                checked = videoPreferred,
                enabled = videoPreferenceEnabled,
                onClick = onToggleVideoPreference,
            )
        }
        VideoActionButton(
            state = videoState,
            enabled =
                videoEnabled &&
                    videoState !is VideoUiState.Unavailable &&
                    videoState !is VideoUiState.Loading &&
                    videoState !is VideoUiState.ConsentRequired,
            requestFocus = autoFocusVideo,
            onRequestedFocusApplied = onVideoFocusConsumed,
            onClick = onVideoAction,
        )
    }
    if (LocalPortraitScreen.current || LocalCompactScreen.current) {
        // On a phone, held either way, the controls take as many lines as they need: nothing to slide.
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement =
                Arrangement.spacedBy(
                    TuneFlowSpacing.xs,
                    if (LocalPortraitScreen.current) Alignment.CenterHorizontally else Alignment.Start,
                ),
            verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xs),
        ) {
            controls()
        }
    } else {
        Row(
            horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            controls()
        }
    }
}

@Composable
private fun VideoPreferenceToggleButton(
    checked: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val scale =
        animateTuneFlowFocusScale(
            focused = focused,
            focusedScale = LocalTuneFlowMotion.current.buttonFocusScale,
            label = "video-preference-focus",
        )
    val contentColor =
        if (checked) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
    Row(
        modifier =
            Modifier
                .width(82.dp)
                .height(44.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .alpha(if (enabled) 1f else 0.45f)
                .onFocusChanged { focused = it.hasFocus }
                .focusable(enabled)
                .clip(CircleShape)
                .background(
                    if (checked) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                )
                .focusOutline(focused, CircleShape)
                .semantics(mergeDescendants = true) {
                    contentDescription = tr("Prefer videos in playlist")
                    stateDescription = if (checked) tr("On") else tr("Off")
                }
                .toggleable(
                    value = checked,
                    enabled = enabled,
                    role = Role.Switch,
                    onValueChange = { onClick() },
                )
                .padding(horizontal = TuneFlowSpacing.xs),
        horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xxs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(VideoR.drawable.smarttube_ic_video),
            contentDescription = null,
            modifier = Modifier.size(22.dp),
            tint = contentColor,
        )
        Text(
            text = if (checked) tr("ON") else tr("OFF"),
            style = MaterialTheme.typography.labelMedium,
            color = contentColor,
        )
    }
}

@Composable
private fun StreamMetaBadge(label: String) {
    Box(
        modifier =
            Modifier
                // As high as the buttons beside it, and as wide as its label needs.
                .fingerTarget()
                .height(44.dp)
                .widthIn(min = 44.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .padding(horizontal = TuneFlowSpacing.s),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun PlaybackModeIconButton(
    playbackMode: PlaybackMode,
    onClick: () -> Unit,
) {
    val (icon, active) =
        when (playbackMode) {
            PlaybackMode.Default -> TuneFlowIcons.Shuffle to false
            PlaybackMode.Shuffle -> TuneFlowIcons.Shuffle to true
            PlaybackMode.Loop -> TuneFlowIcons.Repeat to true
        }

    VideoControlIconButton(
        icon = icon,
        contentDescription = tr("Playback mode"),
        stateDescription =
            when (playbackMode) {
                PlaybackMode.Default -> tr("Normal")
                PlaybackMode.Shuffle -> tr("Shuffle")
                PlaybackMode.Loop -> tr("Repeat")
            },
        selected = active,
        onClick = onClick,
        modifier = Modifier.size(44.dp),
        shape = CircleShape,
    )
}

@Composable
private fun QueueToggleIconButton(
    active: Boolean,
    onClick: () -> Unit,
    requestFocus: Boolean,
    onRequestedFocusApplied: () -> Unit,
) {
    VideoControlIconButton(
        icon = TuneFlowIcons.QueueList,
        contentDescription = tr("Track list"),
        stateDescription = if (active) tr("Expanded") else tr("Collapsed"),
        selected = active,
        onClick = onClick,
        modifier = Modifier.size(44.dp),
        shape = CircleShape,
        requestFocus = requestFocus,
        onRequestedFocusApplied = onRequestedFocusApplied,
    )
}

@Composable
private fun TrackLinkButtons(links: TrackLinks) {
    links.openAlbum?.let { openAlbum ->
        VideoControlIconButton(
            iconResId = R.drawable.ic_open_album,
            contentDescription = tr("Show the album"),
            onClick = openAlbum,
            modifier = Modifier.size(44.dp),
            shape = CircleShape,
        )
    }
    links.openArtist?.let { openArtist ->
        VideoControlIconButton(
            iconResId = R.drawable.ic_open_artist,
            contentDescription = tr("Show the artist"),
            onClick = openArtist,
            modifier = Modifier.size(44.dp),
            shape = CircleShape,
        )
    }
}

@Composable
private fun LyricsToggleButton(
    active: Boolean,
    onClick: () -> Unit,
    requestFocus: Boolean,
    onRequestedFocusApplied: () -> Unit,
) {
    VideoControlIconButton(
        iconResId = R.drawable.ic_lyrics,
        contentDescription = tr("Lyrics"),
        stateDescription = if (active) tr("Expanded") else tr("Collapsed"),
        selected = active,
        onClick = onClick,
        modifier = Modifier.size(44.dp),
        shape = CircleShape,
        requestFocus = requestFocus,
        onRequestedFocusApplied = onRequestedFocusApplied,
    )
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
internal fun PlaybackProgress(
    positionMs: Long,
    durationMs: Long,
    onSeek: (Long) -> Unit,
) {
    val progress =
        if (durationMs > 0) {
            (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
    // The thumb follows the finger, then stays where it was dropped until the player has caught up.
    var dragged by remember { mutableStateOf<Float?>(null) }
    var settling by remember { mutableStateOf<Float?>(null) }
    LaunchedEffect(progress) {
        if (settling?.let { kotlin.math.abs(progress - it) < SEEK_SETTLED_DISTANCE } == true) settling = null
    }
    LaunchedEffect(settling) {
        if (settling != null) {
            delay(SEEK_SETTLE_TIMEOUT_MS)
            settling = null
        }
    }
    val shown = dragged ?: settling ?: progress
    val shownPositionMs = if (dragged != null) (shown * durationMs).toLong() else positionMs

    Column(
        verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xxs),
        modifier =
            Modifier.semantics {
                stateDescription = tr("{0} of {1}", formatTime(positionMs), formatTime(durationMs))
            },
    ) {
        Slider(
            value = shown,
            onValueChange = { dragged = it },
            onValueChangeFinished = {
                dragged?.let { target ->
                    settling = target
                    onSeek((target * durationMs).toLong())
                }
                dragged = null
            },
            enabled = durationMs > 0,
            modifier = Modifier.fillMaxWidth(),
            colors =
                SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.primary,
                    activeTrackColor = MaterialTheme.colorScheme.primary,
                    inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                ),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = formatTime(shownPositionMs),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = formatTime(durationMs),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private const val SEEK_SETTLED_DISTANCE = 0.02f
private const val SEEK_SETTLE_TIMEOUT_MS = 1_500L

private fun skipButtonSize(compact: Boolean): Dp = if (compact) 44.dp else 52.dp

private fun playButtonSize(compact: Boolean): DpSize = if (compact) DpSize(72.dp, 56.dp) else DpSize(84.dp, 64.dp)

private fun playButtonRadius(compact: Boolean): Dp = if (compact) 22.dp else 26.dp

@Composable
internal fun TransportControls(
    isPlaying: Boolean,
    videoActive: Boolean,
    videoFocusRequestId: Long,
    onPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onEnterFullscreen: () -> Unit,
    onStopVideo: () -> Unit,
    compact: Boolean,
    autoFocusTransport: Boolean,
    onAutoFocusConsumed: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        VideoControlIconButton(
            iconResId = if (videoActive) VideoR.drawable.smarttube_ic_rewind else VideoR.drawable.smarttube_ic_skip_previous,
            contentDescription = if (videoActive) tr("Rewind 10 seconds") else tr("Previous track"),
            onClick = onPrevious,
            modifier = Modifier.size(skipButtonSize(compact)),
            shape = CircleShape,
        )
        VideoControlIconButton(
            iconResId = if (isPlaying) VideoR.drawable.smarttube_ic_pause else VideoR.drawable.smarttube_ic_play,
            contentDescription = if (isPlaying) tr("Pause") else tr("Play"),
            stateDescription = if (isPlaying) tr("Playing") else tr("Paused"),
            onClick = onTogglePlayPause,
            accent = true,
            modifier = Modifier.size(playButtonSize(compact)),
            shape = RoundedCornerShape(playButtonRadius(compact)),
            requestFocus = autoFocusTransport,
            onRequestedFocusApplied = onAutoFocusConsumed,
        )
        VideoControlIconButton(
            iconResId = if (videoActive) VideoR.drawable.smarttube_ic_fast_forward else VideoR.drawable.smarttube_ic_skip_next,
            contentDescription = if (videoActive) tr("Fast-forward 10 seconds") else tr("Next track"),
            onClick = onNext,
            modifier = Modifier.size(skipButtonSize(compact)),
            shape = CircleShape,
        )
        if (videoActive) {
            VideoControlIconButton(
                iconResId = VideoR.drawable.smarttube_ic_fullscreen,
                contentDescription = tr("Full screen"),
                onClick = onEnterFullscreen,
                requestFocusId = videoFocusRequestId,
            )
            VideoControlIconButton(
                iconResId = VideoR.drawable.smarttube_ic_stop,
                contentDescription = tr("Stop video"),
                onClick = onStopVideo,
            )
        }
    }
}

internal fun formatTime(ms: Long): String {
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

internal fun NowPlayingUiState.audioStatusMessage(videoState: VideoUiState): String? =
    statusMessage.takeUnless { videoState.hasVisiblePlayer || isPlaying }
