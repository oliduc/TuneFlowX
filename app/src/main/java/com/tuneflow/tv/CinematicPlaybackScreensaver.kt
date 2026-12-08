package com.tuneflow.tv

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tuneflow.core.design.LocalCompactScreen
import com.tuneflow.core.design.LocalPortraitScreen
import com.tuneflow.core.design.LocalTuneFlowMotion
import com.tuneflow.core.design.TuneFlowArtwork
import com.tuneflow.core.design.TuneFlowShapes
import com.tuneflow.core.design.TuneFlowSpacing
import com.tuneflow.core.design.tr
import com.tuneflow.core.player.PlaybackQueue
import com.tuneflow.core.player.QueueItem
import com.tuneflow.feature.playback.Lyrics
import com.tuneflow.feature.playback.LyricsRenderer
import com.tuneflow.feature.playback.LyricsUiState
import com.tuneflow.feature.playback.songProgress

@Composable
internal fun CinematicPlaybackScreensaverOverlay(
    playbackQueue: PlaybackQueue,
    playbackPositionMs: Long,
    lyricsState: LyricsUiState,
    currentTimeText: String,
) {
    val currentItem = playbackQueue.currentItem ?: return
    val lyrics = resolveScreensaverLyrics(lyricsState, currentItem.id)
    val motion = LocalTuneFlowMotion.current
    val offset = ambientBurnInOffset(playbackPositionMs)
    val offsetX by
        animateDpAsState(
            targetValue = offset.xDp.dp,
            animationSpec =
                if (motion.enabled) {
                    tween(1_200, easing = FastOutSlowInEasing)
                } else {
                    snap()
                },
            label = "ambient-offset-x",
        )
    val offsetY by
        animateDpAsState(
            targetValue = offset.yDp.dp,
            animationSpec =
                if (motion.enabled) {
                    tween(1_200, easing = FastOutSlowInEasing)
                } else {
                    snap()
                },
            label = "ambient-offset-y",
        )
    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        TuneFlowArtwork(
            model = currentItem.artUrl,
            contentDescription = null,
            width = 1280.dp,
            height = 720.dp,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
            alpha = 0.68f,
            placeholderText = currentItem.title,
            fallbackPainterResId = R.drawable.ic_tuneflow_brand,
            requestSizePx = AMBIENT_BACKGROUND_REQUEST_PX,
        )
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colors =
                                listOf(
                                    Color.Black.copy(alpha = 0.90f),
                                    Color.Black.copy(alpha = 0.62f),
                                    Color.Black.copy(alpha = 0.82f),
                                ),
                        ),
                    ),
        )
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Black.copy(alpha = 0.20f), Color.Black.copy(alpha = 0.70f)),
                        ),
                    ),
        )

        val portrait = LocalPortraitScreen.current
        Text(
            text = currentTimeText,
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f),
            modifier =
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = if (portrait) 36.dp else 44.dp, end = if (portrait) 24.dp else 56.dp),
        )

        if (portrait) {
            PortraitNowPlaying(
                item = currentItem,
                positionMs = playbackPositionMs,
                lyrics = lyrics,
                modifier = Modifier.fillMaxSize().offset(x = offsetX, y = offsetY),
            )
            return@Box
        }

        val compact = LocalCompactScreen.current
        Row(
            modifier =
                Modifier
                    .fillMaxSize()
                    .offset(x = offsetX, y = offsetY)
                    .padding(
                        horizontal = if (compact) 32.dp else 64.dp,
                        vertical = if (compact) 20.dp else 60.dp,
                    ),
            horizontalArrangement = Arrangement.spacedBy(if (compact) 24.dp else 56.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NowPlayingSummary(
                item = currentItem,
                positionMs = playbackPositionMs,
                narrow = compact || lyrics != null,
                modifier = Modifier.weight(1f),
            )

            if (lyrics != null) {
                LyricsPanel(
                    lyrics = lyrics,
                    positionMs = playbackPositionMs,
                    durationMs = currentItem.durationMs,
                    modifier =
                        Modifier
                            .width(if (compact) 300.dp else 470.dp)
                            .fillMaxHeight(if (compact) 1f else 0.84f),
                )
            }
        }
    }
}

/** From top to bottom: the cover and the song, the lyrics when there are some, progress and buttons. */
@Composable
private fun PortraitNowPlaying(
    item: QueueItem,
    positionMs: Long,
    lyrics: Lyrics?,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(start = TuneFlowSpacing.l, top = 96.dp, end = TuneFlowSpacing.l, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.m),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (lyrics == null) {
            // The cover takes the room left, so a short screen never pushes the buttons out.
            BoxWithConstraints(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                SongCover(item, minOf(maxWidth, maxHeight, PORTRAIT_COVER_LIMIT))
            }
            SongTitles(item, narrow = true, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
        } else {
            Row(
                horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.m),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SongCover(item, 96.dp)
                SongTitles(item, narrow = true, modifier = Modifier.weight(1f))
            }
            LyricsPanel(
                lyrics = lyrics,
                positionMs = positionMs,
                durationMs = item.durationMs,
                modifier = Modifier.fillMaxWidth().weight(1f),
            )
        }
        Column {
            SongProgressBar(positionMs, item.durationMs)
        }
        FullScreenControlsRow()
    }
}

@Composable
private fun LyricsPanel(
    lyrics: Lyrics,
    positionMs: Long,
    durationMs: Long,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .clip(TuneFlowShapes.panel)
                .background(Color.Black.copy(alpha = 0.30f))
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
            positionMs = positionMs,
            modifier = Modifier.fillMaxWidth().weight(1f),
            autoFollow = true,
            interactive = false,
            songProgress = songProgress(positionMs, durationMs),
        )
    }
}

/** The cover with the song beside it, then the progress bar and the playback buttons. */
@Composable
private fun NowPlayingSummary(
    item: QueueItem,
    positionMs: Long,
    narrow: Boolean,
    modifier: Modifier = Modifier,
) {
    val compact = LocalCompactScreen.current
    val artSize =
        when {
            compact -> 140.dp
            narrow -> 220.dp
            else -> 320.dp
        }
    Column(modifier = modifier, verticalArrangement = Arrangement.Center) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(if (compact) 20.dp else 32.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SongCover(item, artSize)
            SongTitles(item, narrow = narrow, modifier = Modifier.weight(1f))
        }
        Spacer(modifier = Modifier.height(if (compact) 12.dp else 28.dp))
        SongProgressBar(positionMs, item.durationMs)
        FullScreenControlsRow(
            modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = if (compact) 8.dp else 16.dp),
        )
    }
}

@Composable
private fun SongCover(
    item: QueueItem,
    side: Dp,
) {
    TuneFlowArtwork(
        model = item.artUrl,
        contentDescription = item.title,
        width = side,
        height = side,
        modifier = Modifier.size(side).clip(TuneFlowShapes.artwork),
        contentScale = ContentScale.Crop,
        placeholderText = item.title,
        animateNoCover = true,
        fallbackPainterResId = R.drawable.ic_tuneflow_brand,
    )
}

@Composable
private fun SongTitles(
    item: QueueItem,
    narrow: Boolean,
    modifier: Modifier = Modifier,
    textAlign: TextAlign = TextAlign.Start,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xs)) {
        Text(
            text = item.title,
            style =
                if (narrow) {
                    MaterialTheme.typography.headlineMedium
                } else {
                    MaterialTheme.typography.displaySmall
                },
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = textAlign,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            text = item.artist,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = textAlign,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth(),
        )
        item.album.takeIf(String::isNotBlank)?.let { album ->
            Text(
                text = album,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = textAlign,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** The progress bar with the time elapsed and the length under it. */
@Composable
private fun ColumnScope.SongProgressBar(
    positionMs: Long,
    lengthMs: Long,
) {
    val durationMs = lengthMs.coerceAtLeast(0L)
    LinearProgressIndicator(
        progress = { songProgress(positionMs, durationMs) },
        modifier = Modifier.fillMaxWidth().height(5.dp).clip(TuneFlowShapes.progressTrack),
        trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.52f),
    )
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = TuneFlowSpacing.xs),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = ambientFormatTime(positionMs),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = ambientFormatTime(durationMs),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

internal data class AmbientBurnInOffset(
    val xDp: Int,
    val yDp: Int,
)

internal fun ambientBurnInOffset(positionMs: Long): AmbientBurnInOffset =
    when ((positionMs.coerceAtLeast(0L) / AMBIENT_SHIFT_INTERVAL_MS) % 4L) {
        0L -> AmbientBurnInOffset(-8, -4)
        1L -> AmbientBurnInOffset(8, -4)
        2L -> AmbientBurnInOffset(8, 4)
        else -> AmbientBurnInOffset(-8, 4)
    }

private fun ambientFormatTime(ms: Long): String {
    if (ms <= 0L) return "00:00"
    val totalSeconds = ms / 1_000L
    val hours = totalSeconds / 3_600L
    val minutes = (totalSeconds % 3_600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%02d:%02d".format(minutes, seconds)
    }
}

private val PORTRAIT_COVER_LIMIT = 420.dp
private const val AMBIENT_BACKGROUND_REQUEST_PX = 96
private const val AMBIENT_SHIFT_INTERVAL_MS = 60_000L
