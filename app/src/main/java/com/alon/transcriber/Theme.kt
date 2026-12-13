package com.alon.transcriber

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection

/* ---------- theme: "Aurora" — glassy surfaces over a slowly drifting gradient ---------- */

val Emerald = Color(0xFF10B981)
val Teal = Color(0xFF14B8A6)
val Sky = Color(0xFF0EA5E9)
val Violet = Color(0xFF8B5CF6)

/** Signature gradient used for primary actions, the logo and accents. */
val BrandColors = listOf(Emerald, Teal, Sky)
val BrandGradient: Brush = Brush.linearGradient(BrandColors)

@OptIn(ExperimentalTextApi::class)
private fun rubik(weight: Int) = Font(
    R.font.rubik, FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight))
)

val Rubik = FontFamily(rubik(400), rubik(500), rubik(600), rubik(700))

private fun rubikTypography(): Typography {
    val b = Typography()
    fun TextStyle.r() = copy(fontFamily = Rubik)
    return Typography(
        b.displayLarge.r(), b.displayMedium.r(), b.displaySmall.r(),
        b.headlineLarge.r(), b.headlineMedium.r(), b.headlineSmall.r(),
        b.titleLarge.r(), b.titleMedium.r(), b.titleSmall.r(),
        b.bodyLarge.r(), b.bodyMedium.r(), b.bodySmall.r(),
        b.labelLarge.r(), b.labelMedium.r(), b.labelSmall.r(),
    )
}

private val LightColors = lightColorScheme(
    primary = Color(0xFF0D9488), onPrimary = Color.White,
    primaryContainer = Color(0xFFCCFBF1), onPrimaryContainer = Color(0xFF042F2E),
    secondary = Sky, tertiary = Violet,
    background = Color(0xFFF2FAF8), onBackground = Color(0xFF0B2B28),
    surface = Color.White, onSurface = Color(0xFF0B2B28),
    surfaceVariant = Color(0xFFE6F4F1), onSurfaceVariant = Color(0xFF4B6461),
    outlineVariant = Color(0xFFD3E5E1),
    error = Color(0xFFDC2626), errorContainer = Color(0xFFFEE2E2), onErrorContainer = Color(0xFF7F1D1D),
)
private val DarkColors = darkColorScheme(
    primary = Color(0xFF2DD4BF), onPrimary = Color(0xFF042F2E),
    primaryContainer = Color(0xFF134E4A), onPrimaryContainer = Color(0xFFCCFBF1),
    secondary = Color(0xFF38BDF8), tertiary = Color(0xFFA78BFA),
    background = Color(0xFF061210), onBackground = Color(0xFFE2F2EF),
    surface = Color(0xFF10201E), onSurface = Color(0xFFE2F2EF),
    surfaceVariant = Color(0xFF1A2E2B), onSurfaceVariant = Color(0xFFA7BDB9),
    outlineVariant = Color(0xFF2A403C),
    error = Color(0xFFF87171), errorContainer = Color(0xFF3B1515), onErrorContainer = Color(0xFFFECACA),
)

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        typography = rubikTypography()
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl, content = content)
    }
}
