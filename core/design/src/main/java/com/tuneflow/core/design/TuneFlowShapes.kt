package com.tuneflow.core.design

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

object TuneFlowShapes {
    private val small = RoundedCornerShape(8.dp)
    private val medium = RoundedCornerShape(12.dp)
    private val large = RoundedCornerShape(20.dp)

    val surface = large
    val container = large
    val card = medium
    val button = small
    val row = small
    val field = small
    val panel = medium
    val badge = small
    val artwork = medium

    val avatar = CircleShape
    val iconButton = CircleShape
    val progressTrack = CircleShape

    val material =
        Shapes(
            extraSmall = badge,
            small = button,
            medium = card,
            large = container,
            extraLarge = surface,
        )
}
