package com.tuneflow.core.design

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import coil.size.Size
import kotlin.math.roundToInt

@Composable
fun rememberArtworkRequest(
    data: Any?,
    width: Dp,
    height: Dp = width,
    requestSizePx: Int? = null,
    refuseServerPlaceholder: Boolean = false,
): ImageRequest {
    val context = LocalContext.current
    val motion = LocalTuneFlowMotion.current
    val widthPx = remember(width) { width.roundToPxSize() }
    val heightPx = remember(height) { height.roundToPxSize() }

    return remember(data, context, widthPx, heightPx, requestSizePx, motion.enabled, refuseServerPlaceholder) {
        ImageRequest.Builder(context)
            .data(data)
            .crossfade(motion.enabled)
            .size(
                Size(
                    width = requestSizePx ?: widthPx,
                    height = requestSizePx ?: heightPx,
                ),
            )
            .apply { if (refuseServerPlaceholder) decoderFactory(ServerPlaceholderRefusal) }
            .build()
    }
}

@Composable
fun TuneFlowArtwork(
    model: Any?,
    contentDescription: String?,
    width: Dp,
    height: Dp = width,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    alpha: Float = 1f,
    placeholderText: String? = null,
    fallbackPainterResId: Int? = null,
    requestSizePx: Int? = null,
    /** Writes the whole placeholder text, for a cover large enough to hold a title. */
    fullPlaceholderText: Boolean = false,
    onImageShown: (() -> Unit)? = null,
    /** Shows one of the drawings of the application when there is no cover or artist photo. */
    showsNoCover: Boolean = true,
    /** Moves that drawing: for a cover shown large and alone. */
    animateNoCover: Boolean = false,
) {
    val request =
        rememberArtworkRequest(
            data = model,
            width = width,
            height = height,
            requestSizePx = requestSizePx,
            refuseServerPlaceholder = showsNoCover,
        )

    SubcomposeAsyncImage(
        model = request,
        contentDescription = contentDescription,
        modifier = modifier,
        contentScale = contentScale,
        alpha = alpha,
        onSuccess = { onImageShown?.invoke() },
        loading = {
            ArtworkPlaceholder(
                placeholderText = placeholderText,
                fallbackPainterResId = fallbackPainterResId,
                fullText = fullPlaceholderText,
            )
        },
        error = {
            if (showsNoCover) {
                NoCoverArtwork(
                    style = noCoverStyle(placeholderText ?: model?.toString().orEmpty()),
                    animated = animateNoCover,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                ArtworkPlaceholder(
                    placeholderText = placeholderText,
                    fallbackPainterResId = fallbackPainterResId,
                    fullText = fullPlaceholderText,
                )
            }
        },
    )
}

@Composable
fun BoxScope.ArtworkPlaceholder(
    placeholderText: String? = null,
    fallbackPainterResId: Int? = null,
    modifier: Modifier = Modifier,
    fullText: Boolean = false,
) {
    Box(
        modifier =
            modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.88f)),
        contentAlignment = Alignment.Center,
    ) {
        when {
            fallbackPainterResId != null -> {
                Image(
                    painter = painterResource(id = fallbackPainterResId),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    colorFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }),
                    modifier = Modifier.fillMaxSize().padding(TuneFlowSpacing.m),
                )
            }

            fullText && !placeholderText.isNullOrBlank() -> {
                Text(
                    text = placeholderText,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(TuneFlowSpacing.xs),
                )
            }

            !placeholderText.isNullOrBlank() -> {
                Text(
                    text = placeholderText.take(2).uppercase(),
                    style = MaterialTheme.typography.displayMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                )
            }

            else -> {
                Text(
                    text = "TF",
                    style = MaterialTheme.typography.displayMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                )
            }
        }
    }
}

private fun Dp.roundToPxSize(): Int = (value * DENSITY_BASELINE).roundToInt().coerceAtLeast(1)

private const val DENSITY_BASELINE = 3f
