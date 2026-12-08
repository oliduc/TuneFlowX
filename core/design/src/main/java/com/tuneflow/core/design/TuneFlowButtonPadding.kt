package com.tuneflow.core.design

import androidx.compose.foundation.layout.PaddingValues

/** The two sizes of a button: standard for actions, compact for rows of settings. */
object TuneFlowButtonPadding {
    val standard = PaddingValues(horizontal = TuneFlowSpacing.m, vertical = TuneFlowSpacing.s)
    val compact = PaddingValues(horizontal = TuneFlowSpacing.m, vertical = TuneFlowSpacing.xs)
}
