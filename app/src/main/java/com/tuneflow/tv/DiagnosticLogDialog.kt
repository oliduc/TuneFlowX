package com.tuneflow.tv

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.tuneflow.core.design.LocalPortraitScreen
import com.tuneflow.core.design.TuneFlowShapes
import com.tuneflow.core.design.TuneFlowSpacing
import com.tuneflow.core.design.focusRing
import com.tuneflow.core.design.tr
import kotlinx.coroutines.launch

@Composable
internal fun DiagnosticLogDialog(
    text: String,
    afterCrash: Boolean,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    val closeFocusRequester = remember { FocusRequester() }
    val scrollState = rememberScrollState()
    val scope = rememberCoroutineScope()
    var copied by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        // Inside the dialog, so that the button to focus exists when focus is requested.
        LaunchedEffect(Unit) { closeFocusRequester.requestFocus() }
        // The most recent lines are at the end.
        LaunchedEffect(scrollState.maxValue) { scrollState.scrollTo(scrollState.maxValue) }

        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.78f)),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .safeDrawingPadding()
                        .padding(if (LocalPortraitScreen.current) 8.dp else 16.dp)
                        .clip(TuneFlowShapes.panel)
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(TuneFlowSpacing.m),
                verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xs),
            ) {
                Text(
                    text = if (afterCrash) tr("The application stopped unexpectedly") else tr("Log"),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = text.ifBlank { tr("The log is empty.") },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .focusRing(TuneFlowShapes.row)
                            .verticalScroll(scrollState)
                            .focusable()
                            .onKeyEvent { event ->
                                val step =
                                    when {
                                        event.type != KeyEventType.KeyDown -> null
                                        event.key == Key.DirectionDown && scrollState.canScrollForward -> LOG_SCROLL_STEP
                                        event.key == Key.DirectionUp && scrollState.canScrollBackward -> -LOG_SCROLL_STEP
                                        else -> null
                                    }
                                if (step != null) {
                                    scope.launch { scrollState.animateScrollTo(scrollState.value + step) }
                                }
                                step != null
                            },
                )
                Row(horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xs)) {
                    FilledTonalButton(
                        modifier = Modifier.focusRing(CircleShape),
                        onClick = {
                            onCopy()
                            copied = true
                        },
                        shape = CircleShape,
                    ) {
                        Text(if (copied) tr("Copied") else tr("Copy"))
                    }
                    FilledTonalButton(
                        modifier = Modifier.focusRing(CircleShape),
                        onClick = onShare,
                        shape = CircleShape,
                    ) { Text(tr("Share")) }
                    FilledTonalButton(
                        modifier = Modifier.focusRing(CircleShape),
                        onClick = onClear,
                        shape = CircleShape,
                    ) { Text(tr("Clear")) }
                    Button(
                        onClick = onDismiss,
                        shape = CircleShape,
                        modifier = Modifier.focusRing(CircleShape).focusRequester(closeFocusRequester),
                    ) {
                        Text(tr("Close"))
                    }
                }
            }
        }
    }
}

internal fun copyToClipboard(
    context: Context,
    text: String,
) {
    context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("TuneFlowX", text))
}

/** Offers the text to another application. Returns false when none can receive it. */
internal fun shareText(
    context: Context,
    text: String,
): Boolean {
    val send =
        Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, text)
    return try {
        context.startActivity(Intent.createChooser(send, null))
        true
    } catch (_: ActivityNotFoundException) {
        false
    }
}

private const val LOG_SCROLL_STEP = 160
