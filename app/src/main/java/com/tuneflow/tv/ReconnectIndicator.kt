package com.tuneflow.tv

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.tuneflow.core.design.TuneFlowSpacing
import com.tuneflow.core.design.tr
import kotlinx.coroutines.delay

/** How long a buffering must last before it is shown as a reconnection. */
private const val BUFFERING_GRACE_MS = 3_000L
private const val DOT_CYCLE_MS = 900
private const val DOT_COUNT = 3

/** Whether the device has a network that reaches the Internet, kept up to date while shown. */
@Composable
private fun rememberOnline(): Boolean {
    val context = LocalContext.current
    var online by remember { mutableStateOf(isOnline(context)) }
    DisposableEffect(context) {
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val callback =
            object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    online = isOnline(context)
                }

                override fun onLost(network: Network) {
                    online = isOnline(context)
                }

                override fun onCapabilitiesChanged(
                    network: Network,
                    capabilities: NetworkCapabilities,
                ) {
                    online = isOnline(context)
                }
            }
        runCatching { manager.registerDefaultNetworkCallback(callback) }
        onDispose { runCatching { manager.unregisterNetworkCallback(callback) } }
    }
    return online
}

private fun isOnline(context: Context): Boolean {
    val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    val capabilities = manager.getNetworkCapabilities(manager.activeNetwork) ?: return false
    return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
}

/**
 * A small bubble of three moving dots while the application tries to reach the network again:
 * the device has no network, or the sound has been waiting for data for a few seconds.
 */
@Composable
internal fun ReconnectIndicator(
    buffering: Boolean,
    modifier: Modifier = Modifier,
) {
    val online = rememberOnline()
    var waited by remember { mutableStateOf(false) }
    LaunchedEffect(buffering) {
        waited = false
        if (buffering) {
            delay(BUFFERING_GRACE_MS)
            waited = true
        }
    }
    if (online && !waited) return
    val description = tr("Reconnecting…")
    val transition = rememberInfiniteTransition(label = "reconnect")
    Row(
        modifier =
            modifier
                .padding(TuneFlowSpacing.m)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.92f))
                .padding(horizontal = TuneFlowSpacing.m, vertical = TuneFlowSpacing.s)
                .semantics { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xxs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(DOT_COUNT) { index ->
            val level by transition.animateFloat(
                initialValue = 0.25f,
                targetValue = 0.25f,
                animationSpec =
                    infiniteRepeatable(
                        animation =
                            keyframes {
                                durationMillis = DOT_CYCLE_MS
                                0.25f at 0
                                1f at DOT_CYCLE_MS / 2
                                0.25f at DOT_CYCLE_MS
                            },
                        repeatMode = RepeatMode.Restart,
                        initialStartOffset =
                            StartOffset(index * DOT_CYCLE_MS / (DOT_COUNT * 2)),
                    ),
                label = "dot$index",
            )
            Box(
                Modifier
                    .size(8.dp)
                    .alpha(level)
                    .background(MaterialTheme.colorScheme.primary, CircleShape),
            )
        }
    }
}
