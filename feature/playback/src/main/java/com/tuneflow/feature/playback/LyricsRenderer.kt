package com.tuneflow.feature.playback

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tuneflow.core.design.LocalCompactScreen
import com.tuneflow.core.design.LocalPortraitScreen
import com.tuneflow.core.design.LocalTuneFlowMotion
import com.tuneflow.core.design.TuneFlowShapes
import com.tuneflow.core.design.TuneFlowSpacing
import com.tuneflow.core.design.focusOutline
import com.tuneflow.core.design.tr
import kotlinx.coroutines.launch
import android.view.KeyEvent as AndroidKeyEvent

@Composable
fun LyricsRenderer(
    lyrics: Lyrics,
    positionMs: Long,
    modifier: Modifier = Modifier,
    autoFollow: Boolean = true,
    interactive: Boolean = true,
    onManualScroll: () -> Unit = {},
    songProgress: Float = 0f,
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val motion = LocalTuneFlowMotion.current
    val activeIndex = resolveActiveLyricLine(lyrics, positionMs)

    // Dragging with a finger counts as manual scrolling, like the arrow keys of a remote control.
    val dragged by listState.interactionSource.collectIsDraggedAsState()
    LaunchedEffect(dragged) {
        if (dragged && interactive) onManualScroll()
    }

    LaunchedEffect(activeIndex, autoFollow, lyrics, motion.enabled) {
        if (autoFollow && activeIndex != null) {
            val target = (activeIndex - 1).coerceAtLeast(0)
            if (motion.enabled) {
                listState.animateScrollToItem(target)
            } else {
                listState.scrollToItem(target)
            }
        }
    }

    FollowSongProgress(listState, lyrics, songProgress.takeIf { autoFollow })

    LazyColumn(
        state = listState,
        modifier =
            modifier.onPreviewKeyEvent { event ->
                if (!interactive || event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.nativeKeyEvent.keyCode) {
                    AndroidKeyEvent.KEYCODE_DPAD_UP,
                    AndroidKeyEvent.KEYCODE_DPAD_DOWN,
                    -> {
                        onManualScroll()
                        false
                    }
                    AndroidKeyEvent.KEYCODE_PAGE_UP,
                    AndroidKeyEvent.KEYCODE_PAGE_DOWN,
                    -> {
                        onManualScroll()
                        val visibleCount = listState.layoutInfo.visibleItemsInfo.size.coerceAtLeast(1)
                        val direction = if (event.nativeKeyEvent.keyCode == AndroidKeyEvent.KEYCODE_PAGE_UP) -1 else 1
                        val target =
                            (listState.firstVisibleItemIndex + direction * visibleCount)
                                .coerceIn(0, lyrics.lines.lastIndex)
                        scope.launch {
                            if (motion.enabled) {
                                listState.animateScrollToItem(target)
                            } else {
                                listState.scrollToItem(target)
                            }
                        }
                        true
                    }
                    else -> false
                }
            },
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        itemsIndexed(lyrics.lines) { index, line ->
            LyricLineRow(
                line = line,
                active = index == activeIndex,
                interactive = interactive,
            )
        }
    }
}

/** Lyrics without timing scroll along with the song instead; a null progress leaves them still. */
@Composable
private fun FollowSongProgress(
    listState: LazyListState,
    lyrics: Lyrics,
    songProgress: Float?,
) {
    val motion = LocalTuneFlowMotion.current
    val estimatedIndex = songProgress?.let { estimateLyricScrollIndex(lyrics, it) }
    LaunchedEffect(estimatedIndex, lyrics, motion.enabled) {
        if (estimatedIndex != null) {
            if (motion.enabled) {
                listState.animateScrollToItem(estimatedIndex)
            } else {
                listState.scrollToItem(estimatedIndex)
            }
        }
    }
}

@Composable
private fun LyricLineRow(
    line: LyricLine,
    active: Boolean,
    interactive: Boolean,
) {
    var focused by remember { mutableStateOf(false) }
    val highlighted = active || focused
    // A heading written in the lyrics themselves, such as [Chorus].
    val heading = line.text.startsWith("[") && line.text.endsWith("]")
    // The side panel is drawn at a reduced scale, so it takes a larger style than the full screen.
    val size =
        if (interactive) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.headlineSmall
    Text(
        text = if (heading) line.text.removeSurrounding("[", "]") else line.text,
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(top = if (line.startsStanza) STANZA_SPACING else 0.dp)
                .onFocusChanged { focused = it.hasFocus }
                .focusOutline(focused, TuneFlowShapes.row)
                .then(if (interactive) Modifier.focusable() else Modifier)
                .padding(horizontal = TuneFlowSpacing.m, vertical = TuneFlowSpacing.xxs),
        style =
            when {
                heading -> MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                highlighted -> size.copy(fontWeight = FontWeight.Bold)
                else -> size
            },
        color =
            when {
                highlighted -> MaterialTheme.colorScheme.primary
                heading -> MaterialTheme.colorScheme.primary.copy(alpha = 0.8f)
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            },
    )
}

private const val PANEL_WIDTH_SHARE = 0.44f

private val STANZA_SPACING = 28.dp

/** The first line to show for untimed lyrics, a little behind the share of the song already played. */
internal fun estimateLyricScrollIndex(
    lyrics: Lyrics,
    songProgress: Float,
): Int? {
    if (lyrics.synchronized || lyrics.lines.isEmpty() || songProgress <= 0f) return null
    val played = (lyrics.lines.size * songProgress.coerceAtMost(1f)).toInt()
    return (played - LINES_KEPT_ABOVE).coerceIn(0, lyrics.lines.lastIndex)
}

private const val LINES_KEPT_ABOVE = 3

@Composable
internal fun LyricsPanel(
    lyrics: Lyrics,
    positionMs: Long,
    onExit: () -> Unit,
    songProgress: Float = 0f,
) {
    val panelWidth =
        if (LocalPortraitScreen.current) {
            Modifier.fillMaxWidth()
        } else if (LocalCompactScreen.current) {
            Modifier.width(312.dp)
        } else {
            Modifier.widthIn(max = 480.dp).fillMaxWidth(PANEL_WIDTH_SHARE)
        }
    var autoFollow by remember(lyrics) { mutableStateOf(true) }

    Column(
        modifier =
            panelWidth
                .fillMaxHeight()
                .clip(TuneFlowShapes.panel)
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.76f))
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.16f),
                    shape = TuneFlowShapes.panel,
                )
                .semantics {
                    liveRegion = LiveRegionMode.Polite
                    contentDescription = if (lyrics.synchronized) tr("Synchronized lyrics") else tr("Unsynchronized lyrics")
                }
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (event.nativeKeyEvent.keyCode) {
                        AndroidKeyEvent.KEYCODE_DPAD_LEFT -> {
                            onExit()
                            true
                        }
                        AndroidKeyEvent.KEYCODE_DPAD_UP,
                        AndroidKeyEvent.KEYCODE_DPAD_DOWN,
                        AndroidKeyEvent.KEYCODE_PAGE_UP,
                        AndroidKeyEvent.KEYCODE_PAGE_DOWN,
                        -> {
                            autoFollow = false
                            false
                        }
                        else -> false
                    }
                }
                .padding(TuneFlowSpacing.m),
        verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.s),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = tr("Lyrics"),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            PlaybackTextButton(
                label = tr("Follow"),
                accent = autoFollow,
                onClick = { autoFollow = true },
                modifier = Modifier.width(104.dp).height(44.dp),
                iconResId = R.drawable.ic_follow_lyrics,
                compact = true,
                requestFocus = true,
            )
        }
        LyricsRenderer(
            lyrics = lyrics,
            positionMs = positionMs,
            modifier = Modifier.fillMaxWidth().weight(1f),
            autoFollow = autoFollow,
            interactive = true,
            onManualScroll = { autoFollow = false },
            songProgress = songProgress,
        )
    }
}
