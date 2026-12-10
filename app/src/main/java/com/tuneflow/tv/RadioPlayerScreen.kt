package com.tuneflow.tv

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tuneflow.core.design.InitialFocusEffect
import com.tuneflow.core.design.LocalPortraitScreen
import com.tuneflow.core.design.TuneFlowActionSurface
import com.tuneflow.core.design.TuneFlowIcons
import com.tuneflow.core.design.TuneFlowSpacing
import com.tuneflow.core.design.compactOr
import com.tuneflow.core.design.tr
import com.tuneflow.core.network.radio.RadioStation
import com.tuneflow.core.network.radio.radioStream
import com.tuneflow.core.player.QueueItem
import com.tuneflow.feature.playback.NowPlayingUiState
import com.tuneflow.feature.playback.PlaybackViewModel

/** The station as listed by the listener or, for one only being tried, as the player knows it. */
internal fun playingStation(
    item: QueueItem,
    stations: List<RadioStation>,
): RadioStation =
    stations.firstOrNull { station -> station.id == item.id || station.streams.any { it.url == item.streamUrl } }
        ?: RadioStation(
            id = item.id,
            name = item.title,
            streams = listOf(radioStream(item.streamUrl, item.streamBitrateLabel)),
            logoUrl = item.artUrl,
            description = item.artist,
        )

internal fun radioStatusText(state: NowPlayingUiState): String {
    val status = state.playbackStatus
    return when {
        state.isPlaying -> "Live"
        status.expectedToPlay && status.errorCategory != null -> "Reconnecting…"
        status.expectedToPlay -> "Connecting…"
        status.errorCategory != null -> "This radio cannot be reached."
        else -> "Paused"
    }
}

/** The player of a radio: nothing to seek into, only what is on the air. */
@Composable
@Suppress("CyclomaticComplexMethod")
internal fun RadioPlayerScreen(
    viewModel: PlaybackViewModel,
    autoFocusTransport: Boolean,
    onAutoFocusConsumed: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val item = state.queue.currentItem ?: return
    val radio = LocalRadio.current ?: return
    val radioState by radio.viewModel.uiState.collectAsStateWithLifecycle()
    val station = playingStation(item, radioState.stations)
    val listed = radioState.stations.any { it.matches(station) }
    val playFocus = remember { FocusRequester() }
    InitialFocusEffect(focusRequester = playFocus, targetAvailable = true, restorationPending = false)
    LaunchedEffect(autoFocusTransport) {
        if (autoFocusTransport) onAutoFocusConsumed()
    }

    val onAir = rememberRadioOnAir(item.streamUrl)
    val logo: @Composable () -> Unit = {
        val side = compactOr(200.dp, 280.dp)
        RadioLogo(station.name, radioPicture(onAir, station.logoUrl), side)
    }
    val details: @Composable () -> Unit = {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(compactOr(10.dp, 18.dp)),
        ) {
            Text(
                text = station.name,
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (station.description.isNotBlank()) {
                Text(station.description, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            }
            RadioOnAir(onAir)
            Text(tr(radioStatusText(state)), color = MaterialTheme.colorScheme.primary)
            RadioTransport(viewModel, state, playFocus)
            RadioButtonLabel(
                label = tr(if (listed) "♥ In my radios" else "♡ Add to my radios"),
                onClick = { radio.viewModel.toggle(station) },
                selected = listed,
            )
            RadioQualities(station, item.streamUrl) { index ->
                radio.viewModel.chooseQuality(station.id, index)
                val chosen = station.copy(preferredStream = index).toQueueItem(tr("Live"))
                val items =
                    state.queue.items.mapIndexed { position, queued ->
                        if (position == state.queue.currentIndex) chosen.copy(id = queued.id) else queued
                    }
                radio.play(items, state.queue.currentIndex)
            }
            radio.comfort?.let { RadioComfortSettings(it) }
            RadioAlarmSection(station)
        }
    }

    if (LocalPortraitScreen.current) {
        Column(
            modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.m, Alignment.CenterVertically),
        ) {
            logo()
            details()
        }
    } else {
        Row(
            modifier = modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(28.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            logo()
            Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) { details() }
            }
        }
    }
}

@Composable
private fun RadioTransport(
    viewModel: PlaybackViewModel,
    state: NowPlayingUiState,
    playFocus: FocusRequester,
) {
    // While reconnecting, the button still stops the radio.
    val wanted = state.isPlaying || state.playbackStatus.expectedToPlay
    Row(horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.m), verticalAlignment = Alignment.CenterVertically) {
        RadioTransportButton(TuneFlowIcons.SkipPrevious, tr("Previous radio"), viewModel::previous)
        RadioTransportButton(
            icon = if (wanted) TuneFlowIcons.Pause else TuneFlowIcons.Play,
            label = tr(if (wanted) "Pause" else "Play"),
            onClick = { if (wanted) viewModel.pause() else viewModel.play() },
            accent = true,
            modifier = Modifier.focusRequester(playFocus),
        )
        RadioTransportButton(TuneFlowIcons.SkipNext, tr("Next radio"), viewModel::next)
    }
}

@Composable
private fun RadioTransportButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Boolean = false,
) {
    TuneFlowActionSurface(
        onClick = onClick,
        accent = accent,
        contentPadding = PaddingValues(0.dp),
        contentAlignment = Alignment.Center,
        modifier = modifier.size(if (accent) 76.dp else 60.dp).semantics { contentDescription = label },
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(if (accent) 36.dp else 28.dp),
            tint = if (accent) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RadioQualities(
    station: RadioStation,
    playingUrl: String,
    onChoose: (Int) -> Unit,
) {
    if (station.streams.size < 2) return
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xs, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xs),
    ) {
        station.streams.forEachIndexed { index, stream ->
            val chosen = stream.url == playingUrl
            RadioButtonLabel(
                label = stream.label.ifBlank { tr("Quality {0}", index + 1) },
                onClick = { if (!chosen) onChoose(index) },
                selected = chosen,
            )
        }
    }
}
