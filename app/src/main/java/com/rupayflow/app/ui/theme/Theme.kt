package com.rupayflow.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Immutable
data class RupayExtraColors(
    val income: Color,
    val expense: Color,
    val transfer: Color,
    val warning: Color,
    val hairline: Color,
    val subtleText: Color,
    val tertiaryText: Color,
    val elevatedSurface: Color,
    val sheetSurface: Color,
    val chartGrid: Color,
    val isDark: Boolean
)

/**
 * Graphite Ledger (Dark) — true neutral warm-slate dark with crisp cobalt accent,
 * restrained sage inflow, and coral outflow. Zero neon emerald slop.
 */
private val DarkExtra = RupayExtraColors(
    income = Color(0xFF34C38F),
    expense = Color(0xFFF26B6B),
    transfer = Color(0xFF7AA2F7),
    warning = Color(0xFFE8AE4C),
    hairline = Color(0xFF262A31),
    subtleText = Color(0xFF9BA1AC),
    tertiaryText = Color(0xFF6B7280),
    elevatedSurface = Color(0xFF202329),
    sheetSurface = Color(0xFF17191D),
    chartGrid = Color(0xFF22252C),
    isDark = true
)

/**
 * Warm Passbook Paper (Light) — crisp off-white stone paper with royal cobalt ink.
 */
private val LightExtra = RupayExtraColors(
    income = Color(0xFF16845B),
    expense = Color(0xFFC93B3B),
    transfer = Color(0xFF3B62B8),
    warning = Color(0xFFB4690E),
    hairline = Color(0xFFE4E4DE),
    subtleText = Color(0xFF5C616B),
    tertiaryText = Color(0xFF8A8F99),
    elevatedSurface = Color(0xFFECECE7),
    sheetSurface = Color(0xFFFFFFFF),
    chartGrid = Color(0xFFE8E8E2),
    isDark = false
)

val LocalRupayColors = staticCompositionLocalOf { DarkExtra }

private val DarkScheme = darkColorScheme(
    primary = Color(0xFF6B8AFF),
    onPrimary = Color(0xFF0A1433),
    primaryContainer = Color(0xFF1B2747),
    onPrimaryContainer = Color(0xFFC7D4FF),
    secondary = Color(0xFF34C38F),
    onSecondary = Color(0xFF05291B),
    secondaryContainer = Color(0xFF122C24),
    onSecondaryContainer = Color(0xFFA7F3D0),
    background = Color(0xFF0F1012),
    onBackground = Color(0xFFF2F3F5),
    surface = Color(0xFF17191D),
    onSurface = Color(0xFFF2F3F5),
    surfaceVariant = Color(0xFF202329),
    onSurfaceVariant = Color(0xFFA6ACB8),
    error = Color(0xFFF26B6B),
    outline = Color(0xFF2D323B),
    outlineVariant = Color(0xFF23262D)
)

private val LightScheme = lightColorScheme(
    primary = Color(0xFF2952CC),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE5ECFF),
    onPrimaryContainer = Color(0xFF122A73),
    secondary = Color(0xFF16845B),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD7F3E7),
    onSecondaryContainer = Color(0xFF0A4730),
    background = Color(0xFFF6F6F3),
    onBackground = Color(0xFF141517),
    surface = Color.White,
    onSurface = Color(0xFF141517),
    surfaceVariant = Color(0xFFECECE7),
    onSurfaceVariant = Color(0xFF525760),
    error = Color(0xFFC93B3B),
    outline = Color(0xFFD5D5CE),
    outlineVariant = Color(0xFFE4E4DE)
)

private val DisplayFamily = FontFamily.SansSerif
private val BodyFamily = FontFamily.SansSerif

private val RupayTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = DisplayFamily,
        fontSize = 36.sp,
        lineHeight = 42.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-1.1).sp,
        fontFeatureSettings = "tnum"
    ),
    headlineLarge = TextStyle(
        fontFamily = DisplayFamily,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.8).sp,
        fontFeatureSettings = "tnum"
    ),
    headlineMedium = TextStyle(
        fontFamily = DisplayFamily,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.5).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = DisplayFamily,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.3).sp
    ),
    titleLarge = TextStyle(
        fontFamily = BodyFamily,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.2).sp
    ),
    titleMedium = TextStyle(
        fontFamily = BodyFamily,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.1).sp
    ),
    titleSmall = TextStyle(
        fontFamily = BodyFamily,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Medium
    ),
    bodyLarge = TextStyle(
        fontFamily = BodyFamily,
        fontSize = 15.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Normal
    ),
    bodyMedium = TextStyle(
        fontFamily = BodyFamily,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal
    ),
    bodySmall = TextStyle(
        fontFamily = BodyFamily,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Normal
    ),
    labelLarge = TextStyle(
        fontFamily = BodyFamily,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Medium
    ),
    labelMedium = TextStyle(
        fontFamily = BodyFamily,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium
    ),
    labelSmall = TextStyle(
        fontFamily = BodyFamily,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.Medium
    )
)

private val RupayShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

@Composable
fun RupayFlowTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val scheme = if (darkTheme) DarkScheme else LightScheme
    val extras = if (darkTheme) DarkExtra else LightExtra

    CompositionLocalProvider(LocalRupayColors provides extras) {
        MaterialTheme(
            colorScheme = scheme,
            typography = RupayTypography,
            shapes = RupayShapes,
            content = content
        )
    }
}

object RupayTheme {
    val extra: RupayExtraColors
        @Composable get() = LocalRupayColors.current
}
