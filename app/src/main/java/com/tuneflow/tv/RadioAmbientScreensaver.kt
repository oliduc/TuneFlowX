package com.tuneflow.tv

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.tuneflow.core.design.LocalPortraitScreen
import com.tuneflow.core.design.LocalTuneFlowMotion
import com.tuneflow.core.design.TuneFlowArtwork
import com.tuneflow.core.design.TuneFlowShapes
import com.tuneflow.core.design.TuneFlowSpacing
import com.tuneflow.core.design.tr
import com.tuneflow.core.network.radio.NowOnAir
import com.tuneflow.core.network.radio.nowOnAirFromStreamTitle
import com.tuneflow.core.network.radio.radioFranceNumber
import com.tuneflow.core.player.QueueItem
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val PICTURE_PERIOD_MS = 12_000L
private const val ZOOM_PERIOD_MS = 40_000
private const val DRIFT_PERIOD_MS = 45_000
private const val PROGRAMME_REFRESH_MS = 20_000L
private const val CLOCK_REFRESH_MS = 30_000L
private const val BLURRED_PICTURE_PX = 96

/**
 * The full screen view of a radio: the pictures of the station, the show and the song fade into one
 * another over slowly moving light, with what is on the air written large.
 */
@Composable
internal fun RadioAmbientOverlay(
    station: QueueItem,
    currentTimeText: String,
) {
    val comfort = LocalRadio.current?.comfort
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val published by
        produceState<NowOnAir?>(null, station.streamUrl, comfort, lifecycle) {
            value = null
            val number = radioFranceNumber(station.streamUrl)
            if (comfort == null || number == null) return@produceState
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    value = comfort.programme(number)
                    delay(PROGRAMME_REFRESH_MS)
                }
            }
        }
    val announcedFlow = remember(comfort) { comfort?.streamTitle ?: MutableStateFlow<String?>(null) }
    val announced by announcedFlow.collectAsStateWithLifecycle()
    val onAir = published ?: announced?.let(::nowOnAirFromStreamTitle)

    val photos = onAir?.images.orEmpty()
    val covers = (listOfNotNull(station.artUrl) + photos).distinct()
    var step by remember { mutableIntStateOf(0) }
    LaunchedEffect(covers.size) {
        while (covers.size > 1) {
            delay(PICTURE_PERIOD_MS)
            step++
        }
    }
    val cover = covers.takeIf { it.isNotEmpty() }?.get(step % covers.size)
    val photo = photos.takeIf { it.isNotEmpty() }?.get(step % photos.size)

    val motion = LocalTuneFlowMotion.current
    val transition = rememberInfiniteTransition(label = "radio-ambient")
    val zoomValue by transition.animateFloat(
        initialValue = 1f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(tween(ZOOM_PERIOD_MS, easing = LinearEasing), RepeatMode.Reverse),
        label = "radio-zoom",
    )
    val driftValue by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(DRIFT_PERIOD_MS, easing = LinearEasing)),
        label = "radio-drift",
    )
    val zoom = if (motion.enabled) zoomValue else 1f
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.tertiary

    val nowMs by produceState(System.currentTimeMillis()) {
        while (true) {
            delay(CLOCK_REFRESH_MS)
            value = System.currentTimeMillis()
        }
    }
    val shift = ambientBurnInOffset(nowMs)
    val shiftSpec = if (motion.enabled) tween<androidx.compose.ui.unit.Dp>(1_200, easing = FastOutSlowInEasing) else snap()
    val offsetX by animateDpAsState(shift.xDp.dp, shiftSpec, label = "radio-offset-x")
    val offsetY by animateDpAsState(shift.yDp.dp, shiftSpec, label = "radio-offset-y")

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(Color.Black)
                .drawBehind {
                    val angle = (if (motion.enabled) driftValue else 0f) * 2f * PI.toFloat()
                    drawRect(
                        Brush.radialGradient(
                            colors = listOf(primary.copy(alpha = 0.40f), Color.Transparent),
                            center = Offset(size.width * (0.5f + 0.28f * cos(angle)), size.height * (0.5f + 0.22f * sin(angle))),
                            radius = size.maxDimension * 0.7f,
                        ),
                    )
                    drawRect(
                        Brush.radialGradient(
                            colors = listOf(secondary.copy(alpha = 0.30f), Color.Transparent),
                            center = Offset(size.width * (0.5f - 0.28f * cos(angle)), size.height * (0.5f - 0.22f * sin(angle))),
                            radius = size.maxDimension * 0.6f,
                        ),
                    )
                },
    ) {
        // A small picture stretched to the screen is soft, which is what a background should be.
        Crossfade(targetState = photo, animationSpec = tween(2_500), label = "radio-photo") { url ->
            if (url != null) {
                TuneFlowArtwork(
                    model = url,
                    contentDescription = null,
                    width = 1280.dp,
                    height = 720.dp,
                    modifier = Modifier.fillMaxSize().graphicsLayer { scaleX = zoom; scaleY = zoom },
                    contentScale = ContentScale.Crop,
                    alpha = 0.55f,
                    showsNoCover = false,
                    requestSizePx = BLURRED_PICTURE_PX,
                )
            }
        }
        Box(
            modifier =
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.25f), Color.Black.copy(alpha = 0.75f))),
                ),
        )

        val portrait = LocalPortraitScreen.current
        Text(
            text = currentTimeText,
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f),
            modifier = Modifier.align(Alignment.TopEnd).padding(top = if (portrait) 36.dp else 44.dp, end = if (portrait) 24.dp else 56.dp),
        )

        val coverSize = if (portrait) 220.dp else 300.dp
        val picture: @Composable () -> Unit = {
            Crossfade(targetState = cover, animationSpec = tween(1_800), label = "radio-cover") { url ->
                TuneFlowArtwork(
                    model = url,
                    contentDescription = null,
                    width = coverSize,
                    modifier = Modifier.size(coverSize).clip(TuneFlowShapes.card),
                    contentScale = if (url == station.artUrl) ContentScale.Fit else ContentScale.Crop,
                    placeholderText = station.title,
                    fallbackPainterResId = R.drawable.ic_tuneflow_brand,
                )
            }
        }
        val texts: @Composable () -> Unit = { RadioAmbientTexts(station, onAir, centered = portrait) }
        val placement = Modifier.align(Alignment.Center).offset(offsetX, offsetY).padding(horizontal = if (portrait) 24.dp else 72.dp)
        if (portrait) {
            Column(
                modifier = placement,
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.l),
            ) {
                picture()
                texts()
            }
        } else {
            Row(
                modifier = placement,
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(48.dp),
            ) {
                picture()
                Column(modifier = Modifier.weight(1f, fill = false)) { texts() }
            }
        }
    }
}

@Composable
private fun RadioAmbientTexts(
    station: QueueItem,
    onAir: NowOnAir?,
    centered: Boolean,
) {
    val align = if (centered) TextAlign.Center else TextAlign.Start
    val song = onAir?.song
    Column(
        horizontalAlignment = if (centered) Alignment.CenterHorizontally else Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xs),
    ) {
        Text(
            text = tr("Live").uppercase(),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = station.title,
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = align,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        onAir?.show?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = align,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (song != null) {
            Text(
                text = "♪ $song",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = align,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = TuneFlowSpacing.s),
            )
            onAir.artist?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = align,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
