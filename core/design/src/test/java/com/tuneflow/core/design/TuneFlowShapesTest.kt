package com.tuneflow.core.design

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

class TuneFlowShapesTest {
    @Test
    fun rectangularTokensUseThreeRadiusLevels() {
        val small = RoundedCornerShape(8.dp)
        val medium = RoundedCornerShape(12.dp)
        val large = RoundedCornerShape(20.dp)

        listOf(TuneFlowShapes.button, TuneFlowShapes.row, TuneFlowShapes.field, TuneFlowShapes.badge)
            .forEach { shape -> assertEquals(small, shape) }
        listOf(TuneFlowShapes.card, TuneFlowShapes.panel, TuneFlowShapes.artwork)
            .forEach { shape -> assertEquals(medium, shape) }
        listOf(TuneFlowShapes.surface, TuneFlowShapes.container)
            .forEach { shape -> assertEquals(large, shape) }
    }

    @Test
    fun documentedExceptionsRemainCircular() {
        assertEquals(CircleShape, TuneFlowShapes.avatar)
        assertEquals(CircleShape, TuneFlowShapes.iconButton)
        assertEquals(CircleShape, TuneFlowShapes.progressTrack)
    }
}
