package com.tuneflow.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.dp
import com.tuneflow.core.design.TuneFlowActionSurface
import com.tuneflow.core.design.TuneFlowArtwork
import com.tuneflow.core.design.TuneFlowIcons
import com.tuneflow.core.design.TuneFlowShapes
import com.tuneflow.core.design.TuneFlowSpacing
import com.tuneflow.core.design.focusRing
import com.tuneflow.core.design.tr
import com.tuneflow.core.player.PlaybackQueue
import kotlin.math.roundToInt

/**
 * The layout of a phone or tablet held upright: the account at the top, then the screen, the track being
 * played and the menu at the bottom.
 */
@Composable
internal fun PortraitShell(
    currentSection: NavSection,
    playbackQueue: PlaybackQueue,
    playbackPositionMs: Long,
    isPlaying: Boolean,
    showNowPlaying: Boolean,
    videoVisible: Boolean,
    onVideoViewportBoundsChanged: (IntRect?) -> Unit,
    onSectionSelected: (NavSection) -> Unit,
    onNowPlaying: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    username: String,
    currentTimeText: String,
    appVersionName: String,
    onOpenAbout: () -> Unit,
    page: @Composable () -> Unit,
) {
    val videoInBar = videoVisible && !showNowPlaying
    LaunchedEffect(videoInBar) {
        if (!videoInBar) onVideoViewportBoundsChanged(null)
    }
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = TuneFlowSpacing.s),
        verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xs),
    ) {
        if (!showNowPlaying) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "TuneFlowX",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f),
                )
                Box(modifier = Modifier.width(150.dp)) {
                    ProfileHeader(
                        username = username,
                        currentTimeText = currentTimeText,
                        appVersionName = appVersionName,
                        onOpenAbout = onOpenAbout,
                    )
                }
            }
        }
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) { page() }
        if (videoInBar) {
            VideoInBar(onVideoViewportBoundsChanged, onNowPlaying)
        }
        if (!showNowPlaying && playbackQueue.currentItem != null) {
            MiniPlayer(playbackQueue, playbackPositionMs, isPlaying, onNowPlaying, onTogglePlayPause, onNext)
        }
        BottomMenu(currentSection, showNowPlaying, onSectionSelected)
    }
}

/** The place left to a video that goes on while another screen is shown. */
@Composable
private fun VideoInBar(
    onBoundsChanged: (IntRect?) -> Unit,
    onNowPlaying: () -> Unit,
) {
    Box(
        modifier =
            Modifier
                .width(220.dp)
                .aspectRatio(16f / 9f)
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
                .background(Color.Black)
                .clickable(onClick = onNowPlaying),
    )
}

@Composable
private fun MiniPlayer(
    playbackQueue: PlaybackQueue,
    playbackPositionMs: Long,
    isPlaying: Boolean,
    onNowPlaying: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
) {
    val item = playbackQueue.currentItem ?: return
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(TuneFlowShapes.surface)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(TuneFlowSpacing.xs),
            horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier =
                    Modifier
                        .weight(1f)
                        .clickable(onClick = onNowPlaying)
                        .semantics(mergeDescendants = true) {
                            role = Role.Button
                            contentDescription =
                                tr("Now Playing: {0} by {1}. Select to open player.", item.title, item.artist)
                        },
                horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TuneFlowArtwork(
                    model = rememberItemPicture(item),
                    contentDescription = null,
                    width = 58.dp,
                    height = 58.dp,
                    modifier = Modifier.size(58.dp).clip(TuneFlowShapes.artwork),
                    contentScale = if (item.isLive) ContentScale.Fit else ContentScale.Crop,
                    placeholderText = item.title,
                    fallbackPainterResId = R.drawable.ic_tuneflow_brand,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = item.artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            MiniPlayerButton(
                icon = if (isPlaying) TuneFlowIcons.Pause else TuneFlowIcons.Play,
                label = tr(if (isPlaying) "Pause" else "Play"),
                accent = true,
                onClick = onTogglePlayPause,
            )
            MiniPlayerButton(
                icon = TuneFlowIcons.SkipNext,
                label = tr(if (item.isLive) "Next radio" else "Next track"),
                accent = false,
                onClick = onNext,
            )
        }
        // A radio has no length to show.
        if (!item.isLive) MiniPlayerProgress(playbackPositionMs, item.durationMs)
    }
}

@Composable
private fun MiniPlayerProgress(
    positionMs: Long,
    durationMs: Long,
) {
    val progress =
        if (durationMs > 0L) {
            (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
    LinearProgressIndicator(
        progress = { progress },
        modifier = Modifier.fillMaxWidth().height(3.dp),
    )
}

@Composable
private fun MiniPlayerButton(
    icon: ImageVector,
    label: String,
    accent: Boolean,
    onClick: () -> Unit,
) {
    TuneFlowActionSurface(
        onClick = onClick,
        modifier = Modifier.size(52.dp).semantics { contentDescription = label },
        accent = accent,
        shape = CircleShape,
        contentPadding = PaddingValues(0.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(28.dp),
            tint = if (accent) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        )
    }
}

/** The menu at the bottom: Material 3 navigation bar, an icon above each name. */
@Composable
private fun BottomMenu(
    currentSection: NavSection,
    showNowPlaying: Boolean,
    onSectionSelected: (NavSection) -> Unit,
) {
    NavigationBar(
        modifier = Modifier.fillMaxWidth().clip(TuneFlowShapes.card),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        windowInsets = WindowInsets(0, 0, 0, 0),
    ) {
        NavSection.entries.forEach { section ->
            val label = tr(section.title)
            val isSelected = section == currentSection && !showNowPlaying
            NavigationBarItem(
                selected = isSelected,
                onClick = { onSectionSelected(section) },
                icon = {
                    Icon(
                        imageVector = section.icon,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                    )
                },
                label = { Text(text = label, maxLines = 1) },
                alwaysShowLabel = true,
                modifier =
                    Modifier
                        .focusRing(TuneFlowShapes.row)
                        .semantics {
                            role = Role.Tab
                            selected = isSelected
                            contentDescription =
                                tr("{0} navigation tab. ", label) + if (isSelected) tr("Selected.") else ""
                        },
            )
        }
    }
}

internal val NavSection.icon: ImageVector
    get() =
        when (this) {
            NavSection.Home -> TuneFlowIcons.Home
            NavSection.Library -> TuneFlowIcons.LibraryMusic
            NavSection.Search -> TuneFlowIcons.Search
            NavSection.Radio -> TuneFlowIcons.Radio
        }
