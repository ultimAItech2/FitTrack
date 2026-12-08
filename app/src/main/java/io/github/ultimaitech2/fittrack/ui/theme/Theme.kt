package io.github.ultimaitech2.fittrack.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.ultimaitech2.fittrack.R
import io.github.ultimaitech2.fittrack.model.Theme

// The design tokens. Values are those of design-system/fittrack (see
// IMPLEMENTATION.md); text colours meet 4.5:1 on their backgrounds in both
// themes. Use these instead of literal values in screens and components.

@Immutable
data class FitColors(
    val isDark: Boolean,
    val bg: Color,
    val surface: Color,
    val surface2: Color,
    val text: Color,
    val text2: Color,
    val border: Color,
    val borderStrong: Color,
    val primary: Color = Color(0xFF2563EB),
    val primaryPress: Color = Color(0xFF1D4ED8),
    val onPrimary: Color = Color.White,
    val primaryText: Color,
    val primaryWash: Color,
    val good: Color,
    val goodSolid: Color = Color(0xFF22C55E),
    val onGood: Color = Color(0xFF0F172A),
    val goodWash: Color,
    val bad: Color,
    val badSolid: Color = Color(0xFFDC2626),
    val badPress: Color = Color(0xFFB91C1C),
    val onBad: Color = Color.White,
    val badWash: Color,
    val scrim: Color,
    /** Chart colours: validated separately, not brand colours. */
    val grid: Color,
    val axis: Color,
    val series: Color,
    val seriesSoft: Color,
)

val LightColors = FitColors(
    isDark = false,
    bg = Color(0xFFF1F5F9),
    surface = Color(0xFFFFFFFF),
    surface2 = Color(0xFFF1F5F9),
    text = Color(0xFF0F172A),
    text2 = Color(0xFF475569),
    border = Color(0xFFE2E8F0),
    borderStrong = Color(0xFF7C8AA0),
    primaryText = Color(0xFF1D4ED8),
    primaryWash = Color(37, 99, 235).copy(alpha = 0.10f),
    good = Color(0xFF166534),
    goodWash = Color(34, 197, 94).copy(alpha = 0.16f),
    bad = Color(0xFFB91C1C),
    badWash = Color(220, 38, 38).copy(alpha = 0.10f),
    scrim = Color(15, 23, 42).copy(alpha = 0.5f),
    grid = Color(0xFFE2E8F0),
    axis = Color(0xFF94A3B8),
    series = Color(0xFF257DE0),
    seriesSoft = Color(0xFF84B9F3),
)

val DarkColors = FitColors(
    isDark = true,
    bg = Color(0xFF0F172A),
    surface = Color(0xFF192134),
    surface2 = Color(0xFF10182B),
    text = Color(0xFFF8FAFC),
    text2 = Color(0xFF94A3B8),
    border = Color.White.copy(alpha = 0.12f),
    borderStrong = Color(0xFF7B8698),
    primaryText = Color(0xFF60A5FA),
    primaryWash = Color(59, 130, 246).copy(alpha = 0.16f),
    good = Color(0xFF4ADE80),
    goodWash = Color(34, 197, 94).copy(alpha = 0.14f),
    bad = Color(0xFFFCA5A5),
    badWash = Color(220, 38, 38).copy(alpha = 0.20f),
    scrim = Color.Black.copy(alpha = 0.6f),
    grid = Color(0xFF2B3650),
    axis = Color(0xFF64748B),
    series = Color(0xFF338CED),
    seriesSoft = Color(0xFF1B64BE),
)

val Barlow = FontFamily(
    Font(R.font.barlow_regular, FontWeight.Normal),
    Font(R.font.barlow_medium, FontWeight.Medium),
    Font(R.font.barlow_semibold, FontWeight.SemiBold),
    Font(R.font.barlow_semibold, FontWeight.Bold),
)

val BarlowCondensed = FontFamily(
    Font(R.font.barlow_condensed_semibold, FontWeight.SemiBold),
    Font(R.font.barlow_condensed_bold, FontWeight.Bold),
)

/** Text styles. Sizes in sp follow the phone's text size setting. Uppercase styles are applied with `.uppercase()`. */
object FitType {
    val body = TextStyle(fontFamily = Barlow, fontSize = 16.sp, lineHeight = 24.sp)
    val bodySmall = body.copy(fontSize = 15.sp, lineHeight = 22.sp)
    val note = body.copy(fontSize = 14.sp, lineHeight = 20.sp)
    val strong = body.copy(fontWeight = FontWeight.SemiBold)
    val label = TextStyle(fontFamily = Barlow, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.06.em)
    val fieldLabel = label.copy(fontSize = 13.sp, letterSpacing = 0.04.em)
    val badge = TextStyle(fontFamily = Barlow, fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold)
    val pageTitle = TextStyle(fontFamily = BarlowCondensed, fontSize = 40.sp, lineHeight = 42.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.01.em)
    val sectionTitle = TextStyle(fontFamily = BarlowCondensed, fontSize = 24.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.02.em)
    val cardTitle = TextStyle(fontFamily = BarlowCondensed, fontSize = 22.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.01.em)
    val emptyTitle = TextStyle(fontFamily = BarlowCondensed, fontSize = 28.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold)
    val sheetTitle = TextStyle(fontFamily = BarlowCondensed, fontSize = 26.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold)
    val tileValue = TextStyle(fontFamily = BarlowCondensed, fontSize = 40.sp, lineHeight = 44.sp, fontWeight = FontWeight.Bold)
    val tileSmall = TextStyle(fontFamily = BarlowCondensed, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
    val readout = TextStyle(fontFamily = BarlowCondensed, fontSize = 30.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold)
    val button = TextStyle(fontFamily = BarlowCondensed, fontSize = 20.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.04.em)
    val number = TextStyle(fontFamily = BarlowCondensed, fontSize = 24.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold)
    val square = TextStyle(fontFamily = BarlowCondensed, fontSize = 18.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold)
    val dayName = TextStyle(fontFamily = BarlowCondensed, fontSize = 24.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.01.em)
    val clock = TextStyle(fontFamily = BarlowCondensed, fontSize = 30.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold)
}

object FitShapes {
    val control = RoundedCornerShape(8.dp)
    val small = RoundedCornerShape(6.dp)
    val card = RoundedCornerShape(12.dp)
    val sheet = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
}

object FitSpace {
    val xs = 4.dp
    val sm = 8.dp
    val md = 16.dp
    val lg = 24.dp
    val xl = 32.dp
    /** Smallest tap target. */
    val target = 44.dp
    /** Height of buttons and fields. */
    val control = 48.dp
    val maxWidth = 560.dp
}

object FitMotion {
    const val PRESS = 120
    const val STATE = 200
    const val ENTER = 280
    const val EXIT = 180
    val easeOut = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)
    val easeIn = CubicBezierEasing(0.4f, 0f, 1f, 1f)
}

val LocalFitColors = staticCompositionLocalOf { LightColors }

object Fit {
    val colors: FitColors
        @Composable get() = LocalFitColors.current
}

@Composable
fun isDarkTheme(theme: Theme): Boolean = when (theme) {
    Theme.SYSTEM -> isSystemInDarkTheme()
    Theme.LIGHT -> false
    Theme.DARK -> true
}

@Composable
fun FitTrackTheme(theme: Theme, content: @Composable () -> Unit) {
    val colors = if (isDarkTheme(theme)) DarkColors else LightColors
    // Material components (text fields, menus, the date picker) take their colours from here.
    val scheme = (if (colors.isDark) darkColorScheme() else lightColorScheme()).copy(
        primary = colors.primary,
        onPrimary = colors.onPrimary,
        primaryContainer = colors.primaryWash,
        onPrimaryContainer = colors.primaryText,
        secondaryContainer = colors.primaryWash,
        onSecondaryContainer = colors.primaryText,
        background = colors.bg,
        onBackground = colors.text,
        surface = colors.surface,
        onSurface = colors.text,
        surfaceVariant = colors.surface2,
        onSurfaceVariant = colors.text2,
        surfaceContainer = colors.surface,
        surfaceContainerHigh = colors.surface,
        surfaceContainerHighest = colors.surface2,
        surfaceContainerLow = colors.surface,
        outline = colors.borderStrong,
        outlineVariant = colors.border,
        error = colors.bad,
        scrim = colors.scrim,
    )
    CompositionLocalProvider(LocalFitColors provides colors) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
