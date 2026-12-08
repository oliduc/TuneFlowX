package com.tuneflow.core.design

import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** The one color that says "the remote control is here", the same in every theme. */
val TuneFlowFocusColor = Color(0xFFFFD600)

private val FOCUS_WIDTH = 3.dp

// The black line inside keeps the yellow apart from a colored button or a cover picture.
private val FOCUS_SEPARATION = 1.5.dp

/** A yellow outline for the focused element. No other state may use a colored outline. */
fun Modifier.focusOutline(
    focused: Boolean,
    shape: Shape,
    restingColor: Color = Color.Transparent,
    restingWidth: Dp = 1.dp,
): Modifier =
    if (focused) {
        // The first border is drawn on top: yellow outside, black showing inside it.
        border(FOCUS_WIDTH, TuneFlowFocusColor, shape).border(FOCUS_WIDTH + FOCUS_SEPARATION, Color.Black, shape)
    } else {
        border(restingWidth, restingColor, shape)
    }

/** The focus outline for controls that do not report their focus themselves. */
@Composable
fun Modifier.focusRing(shape: Shape): Modifier {
    var focused by remember { mutableStateOf(false) }
    return onFocusChanged { focused = it.hasFocus }.focusOutline(focused, shape)
}
