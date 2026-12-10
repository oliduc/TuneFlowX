package com.tuneflow.tv

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.tuneflow.core.design.LocalCompactScreen
import com.tuneflow.core.design.TuneFlowSpacing
import com.tuneflow.core.design.tr
import com.tuneflow.core.network.radio.NowOnAir
import com.tuneflow.core.network.radio.RadioFranceProgramme
import com.tuneflow.core.network.radio.nowOnAirFromStreamTitle
import com.tuneflow.core.network.radio.radioFranceNumber
import com.tuneflow.core.player.PlaybackQueue
import com.tuneflow.core.player.PlaybackStatus
import com.tuneflow.core.player.QueueItem
import com.tuneflow.core.player.TvPlayerManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import java.net.URLEncoder

private const val PROGRAMME_PERIOD_MS = 20_000L
private val SLEEP_MINUTES = listOf(15, 30, 60)
private val PREBUFFER_SECONDS = listOf(0, 5, 10, 15)
private val VOLUME_PERCENTS = listOf(25, 50, 75, 100)

/** What makes listening to a radio comfortable, as offered by the player. */
internal class RadioComfort(
    val streamTitle: StateFlow<String?>,
    val sleepRemainingMs: StateFlow<Long?>,
    val prebufferSeconds: StateFlow<Int>,
    val volumePercent: StateFlow<Int>,
    val setVolumePercent: (Int) -> Unit,
    val setSleepMinutes: (Int?) -> Unit,
    val setPrebufferSeconds: (Int) -> Unit,
    /** The programme of a Radio France station, by its number. */
    val programme: suspend (Int) -> NowOnAir?,
)

internal fun radioComfort(player: TvPlayerManager): RadioComfort {
    val programme = RadioFranceProgramme()
    return RadioComfort(
        streamTitle = player.streamTitle,
        sleepRemainingMs = player.sleepTimer.remainingMs,
        prebufferSeconds = player.prebufferSeconds,
        volumePercent = player.radioVolumePercent,
        setVolumePercent = player::setRadioVolumePercent,
        setSleepMinutes = player.sleepTimer::set,
        setPrebufferSeconds = player::setPrebufferSeconds,
        programme = programme::onAir,
    )
}

/** One journal line each time the radio being listened to changes state. */
internal fun radioJournal(
    queue: Flow<PlaybackQueue>,
    status: Flow<PlaybackStatus>,
): Flow<String> =
    combine(queue, status) { current, playback ->
        current.currentItem?.takeIf { it.isLive }?.let { radio ->
            "radio: ${radio.title}, ${playback.phase}, wanted: ${playback.expectedToPlay}" +
                playback.errorCategory?.let { ", error $it" }.orEmpty()
        }
    }.filterNotNull().distinctUntilChanged()

/** Where a song can be looked up. */
internal fun songSearchLinks(onAir: NowOnAir): List<Pair<String, String>> {
    val song = onAir.song ?: return emptyList()
    val words = listOfNotNull(onAir.artist, song).joinToString(" ")
    val query = URLEncoder.encode(words, "UTF-8").replace("+", "%20")
    return listOf(
        "Spotify" to "https://open.spotify.com/search/$query",
        "YouTube" to "https://www.youtube.com/results?search_query=$query",
        "Deezer" to "https://www.deezer.com/search/$query",
    )
}

internal fun sleepCountdown(remainingMs: Long): String {
    val seconds = (remainingMs + 999L) / 1_000L
    return "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"
}

/** What the radio playing [streamUrl] has on the air: its programme when it publishes one, else what the stream announces. */
@Composable
internal fun rememberRadioOnAir(streamUrl: String): NowOnAir? {
    val comfort = LocalRadio.current?.comfort ?: return null
    val announced by comfort.streamTitle.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val published by
        produceState<NowOnAir?>(null, streamUrl, lifecycle) {
            value = null
            val number = radioFranceNumber(streamUrl) ?: return@produceState
            // The programme is only asked for while it can be read.
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    value = comfort.programme(number)
                    delay(PROGRAMME_PERIOD_MS)
                }
            }
        }
    return published ?: announced?.let(::nowOnAirFromStreamTitle)
}

/** The picture of what is on the air (the song, else the show), or the logo of the station. */
internal fun radioPicture(
    onAir: NowOnAir?,
    logoUrl: String?,
): String? = onAir?.images?.firstOrNull() ?: logoUrl

/** The picture to show for [item]: for a radio, what it has on the air; otherwise its own cover. */
@Composable
internal fun rememberItemPicture(item: QueueItem?): String? {
    val onAir = if (item?.isLive == true) rememberRadioOnAir(item.streamUrl) else null
    return if (item?.isLive == true) radioPicture(onAir, item.artUrl) else item?.artUrl
}

/** The song or the show on the air, with links to find the song again on a phone. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RadioOnAir(current: NowOnAir?) {
    val onAir = current ?: return
    val song = onAir.song?.let { title -> listOfNotNull(title, onAir.artist).joinToString(" — ") }

    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xxs)) {
        song?.let {
            Text(
                text = "♪ $it",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
        onAir.show?.let {
            Text(
                text = it,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        // A television has nowhere to open these pages.
        val compact = LocalCompactScreen.current
        val replay = if (compact) onAir.replayUrl else null
        val links = if (compact) songSearchLinks(onAir) else emptyList()
        if (replay != null) {
            val uriHandler = LocalUriHandler.current
            RadioButtonLabel(
                label = tr("Replay of the show"),
                onClick = { runCatching { uriHandler.openUri(replay) } },
            )
        }
        if (links.isNotEmpty()) {
            val uriHandler = LocalUriHandler.current
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xs, Alignment.CenterHorizontally),
                // Rows that wrap must not touch.
                verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xs),
            ) {
                links.forEach { (name, address) ->
                    RadioButtonLabel(label = name, onClick = { runCatching { uriHandler.openUri(address) } })
                }
            }
        }
    }
}

/** The sleep timer and the alarm of the music, in a dialog. */
@Composable
internal fun MusicComfortDialog(
    comfort: RadioComfort,
    onDismiss: () -> Unit,
) {
    val remaining by comfort.sleepRemainingMs.collectAsStateWithLifecycle()
    RadioDialog(title = tr("Sleep timer and alarm"), onDismiss = onDismiss) {
        SleepTimerControls(remaining, comfort.setSleepMinutes)
        RadioAlarmSection(station = null, music = true)
        RadioButtonLabel(label = tr("Close"), onClick = onDismiss)
    }
}

/** The choices of the sleep timer, with the time left when it runs. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SleepTimerControls(
    left: Long?,
    setSleepMinutes: (Int?) -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xs)) {
        Text(
            text = if (left == null) tr("Sleep timer") else tr("Stops in {0}", sleepCountdown(left)),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xs, Alignment.CenterHorizontally),
            // Rows that wrap must not touch.
            verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xs),
        ) {
            SLEEP_MINUTES.forEach { minutes ->
                RadioButtonLabel(label = tr("{0} min", minutes), onClick = { setSleepMinutes(minutes) })
            }
            if (left != null) {
                RadioButtonLabel(label = tr("Cancel timer"), onClick = { setSleepMinutes(null) })
            }
        }
    }
}

/** The sleep timer and the sound held in advance. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RadioComfortSettings(comfort: RadioComfort) {
    val remaining by comfort.sleepRemainingMs.collectAsStateWithLifecycle()
    val prebuffer by comfort.prebufferSeconds.collectAsStateWithLifecycle()
    val volume by comfort.volumePercent.collectAsStateWithLifecycle()
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xs)) {
        SleepTimerControls(remaining, comfort.setSleepMinutes)
        Text(
            text = tr("Buffer before starting"),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xs, Alignment.CenterHorizontally),
            // Rows that wrap must not touch.
            verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xs),
        ) {
            PREBUFFER_SECONDS.forEach { seconds ->
                RadioButtonLabel(
                    label = tr("{0} s", seconds),
                    onClick = { comfort.setPrebufferSeconds(seconds) },
                    selected = seconds == prebuffer,
                )
            }
        }
        Text(
            text = tr("Radio volume"),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xs, Alignment.CenterHorizontally),
            // Rows that wrap must not touch.
            verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xs),
        ) {
            VOLUME_PERCENTS.forEach { percent ->
                RadioButtonLabel(
                    label = tr("{0} %", percent),
                    onClick = { comfort.setVolumePercent(percent) },
                    selected = percent == volume,
                )
            }
        }
    }
}
