package com.tuneflow.tv

import android.animation.ValueAnimator
import android.os.Build
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tuneflow.core.design.LocalCompactScreen
import com.tuneflow.core.design.LocalPortraitScreen
import com.tuneflow.core.design.LocalTuneFlowThemeZones
import com.tuneflow.core.design.TuneFlowMotionProvider
import com.tuneflow.core.design.TuneFlowShapes
import com.tuneflow.core.design.TuneFlowThemeDefinition
import com.tuneflow.core.design.TuneFlowThemes
import com.tuneflow.core.design.isCompactScreen
import com.tuneflow.core.design.isPortraitScreen

@Composable
fun TuneFlowTheme(
    theme: TuneFlowThemeDefinition = TuneFlowThemes.Default,
    motionEnabled: Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.O || ValueAnimator.areAnimatorsEnabled(),
    content: @Composable () -> Unit,
) {
    TuneFlowMotionProvider(enabled = motionEnabled) {
        CompositionLocalProvider(
            LocalTuneFlowThemeZones provides theme.zones,
            LocalCompactScreen provides isCompactScreen(LocalConfiguration.current),
            LocalPortraitScreen provides isPortraitScreen(LocalConfiguration.current),
        ) {
            MaterialTheme(
                colorScheme = theme.colorScheme,
                typography = TuneFlowTypography,
                shapes = TuneFlowShapes.material,
                content = content,
            )
        }
    }
}

/**
 * The voice of the titles: Outfit (SIL Open Font License), a variable font. Android 8 and later draw
 * its weights; earlier versions keep the system font, for their text would otherwise come out thin.
 */
@OptIn(ExperimentalTextApi::class)
private val TitleFont: FontFamily =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        FontFamily(
            listOf(FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold).map { weight ->
                Font(
                    resId = R.font.outfit_variable,
                    weight = weight,
                    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
                )
            },
        )
    } else {
        FontFamily.Default
    }

private val TuneFlowTypography =
    Typography(
        displayLarge = TextStyle(fontFamily = TitleFont, fontSize = 48.sp, lineHeight = 56.sp, fontWeight = FontWeight.Bold),
        displayMedium = TextStyle(fontFamily = TitleFont, fontSize = 36.sp, lineHeight = 44.sp, fontWeight = FontWeight.Bold),
        displaySmall = TextStyle(fontFamily = TitleFont, fontSize = 30.sp, lineHeight = 34.sp, fontWeight = FontWeight.SemiBold),
        headlineLarge = TextStyle(fontFamily = TitleFont, fontSize = 28.sp, lineHeight = 36.sp, fontWeight = FontWeight.SemiBold),
        headlineMedium = TextStyle(fontFamily = TitleFont, fontSize = 22.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold),
        headlineSmall = TextStyle(fontFamily = TitleFont, fontSize = 18.sp, lineHeight = 26.sp, fontWeight = FontWeight.Medium),
        titleLarge = TextStyle(fontFamily = TitleFont, fontSize = 24.sp, lineHeight = 32.sp, fontWeight = FontWeight.Medium),
        titleMedium = TextStyle(fontFamily = TitleFont, fontSize = 20.sp, lineHeight = 28.sp, fontWeight = FontWeight.Medium),
        titleSmall = TextStyle(fontFamily = TitleFont, fontSize = 18.sp, lineHeight = 26.sp, fontWeight = FontWeight.Medium),
        bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.Normal),
        bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 22.sp, fontWeight = FontWeight.Normal),
        bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 18.sp, fontWeight = FontWeight.Normal),
        labelLarge = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
    )

@Composable
fun TuneFlowSafeArea(content: @Composable BoxScope.() -> Unit) {
    val compact = LocalCompactScreen.current
    val portrait = LocalPortraitScreen.current
    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .then(
                    if (portrait) {
                        // Held upright, the system bars stay visible: the content stays clear of them.
                        Modifier.safeDrawingPadding()
                    } else {
                        Modifier.padding(
                            // Televisions may crop the edges of the picture; phones do not.
                            horizontal = if (compact) 8.dp else 48.dp,
                            vertical = if (compact) 6.dp else 27.dp,
                        )
                    },
                ),
        content = content,
    )
}

/** Size of the interface: three quarters of the Android default, to show more at once on a television. */
const val TUNEFLOW_SCREEN_SCALE = 0.75f

/** Held upright, a phone shows less across: texts are drawn a little larger. */
const val TUNEFLOW_PORTRAIT_SCALE = 0.85f

@Composable
fun screenScale(): Float = if (LocalPortraitScreen.current) TUNEFLOW_PORTRAIT_SCALE else TUNEFLOW_SCREEN_SCALE

@Composable
fun TuneFlowScaledContent(
    scaleFactor: Float,
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val scaledDensity =
        Density(
            density = density.density * scaleFactor,
            fontScale = density.fontScale * scaleFactor,
        )

    CompositionLocalProvider(LocalDensity provides scaledDensity) {
        content()
    }
}
