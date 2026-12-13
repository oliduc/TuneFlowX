package com.tuneflow.core.design

import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** The one color that says "the remote control is here", the same in every theme. */
val TuneFlowFocusColor = Color(0xFFFFD600)

/** The same signal on a light theme, where the bright yellow would nearly disappear (1.3:1). */
val TuneFlowFocusColorLight = Color(0xFF7A5B00)

private val FOCUS_WIDTH = 3.dp

// The black line inside keeps the yellow apart from a colored button or a cover picture.
private val FOCUS_SEPARATION = 1.5.dp

/** A yellow outline (dark gold on light themes) for the focused element. No other state may use a colored outline. */
fun Modifier.focusOutline(
    focused: Boolean,
    shape: Shape,
    restingColor: Color = Color.Transparent,
    restingWidth: Dp = 1.dp,
): Modifier =
    composed {
        val light = MaterialTheme.colorScheme.background.luminance() > 0.5f
        if (focused) {
            val ring = if (light) TuneFlowFocusColorLight else TuneFlowFocusColor
            val inner = if (light) Color.White else Color.Black
            // The first border is drawn on top: colored outside, the separating line showing inside it.
            Modifier.border(FOCUS_WIDTH, ring, shape).border(FOCUS_WIDTH + FOCUS_SEPARATION, inner, shape)
        } else {
            Modifier.border(restingWidth, restingColor, shape)
        }
    }

/** The focus outline for controls that do not report their focus themselves. */
@Composable
fun Modifier.focusRing(shape: Shape): Modifier {
    var focused by remember { mutableStateOf(false) }
    return onFocusChanged { focused = it.hasFocus }.focusOutline(focused, shape)
}
