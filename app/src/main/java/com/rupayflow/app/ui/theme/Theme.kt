package com.rupayflow.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

@Immutable
data class RupayExtraColors(
    val income: Color,
    val expense: Color,
    val transfer: Color,
    val warning: Color,
    val cardBorder: Color,
    val subtleText: Color,
    val elevatedSurface: Color
)

private val DarkExtra = RupayExtraColors(
    income = Color(0xFF34D399),
    expense = Color(0xFFFB7185),
    transfer = Color(0xFF60A5FA),
    warning = Color(0xFFFBBF24),
    cardBorder = Color(0xFF1E2F29),
    subtleText = Color(0xFF8FA39B),
    elevatedSurface = Color(0xFF13201B)
)

private val LightExtra = RupayExtraColors(
    income = Color(0xFF059669),
    expense = Color(0xFFE11D48),
    transfer = Color(0xFF2563EB),
    warning = Color(0xFFD97706),
    cardBorder = Color(0xFFDCE6E2),
    subtleText = Color(0xFF5A6D66),
    elevatedSurface = Color(0xFFF1F6F4)
)

val LocalRupayColors = staticCompositionLocalOf { DarkExtra }

private val DarkScheme = darkColorScheme(
    primary = Color(0xFF10B981),
    onPrimary = Color(0xFF032118),
    primaryContainer = Color(0xFF0B3B2D),
    onPrimaryContainer = Color(0xFF6EE7B7),
    secondary = Color(0xFF38BDF8),
    onSecondary = Color(0xFF042230),
    background = Color(0xFF0A110F),
    onBackground = Color(0xFFEDF5F1),
    surface = Color(0xFF0F1915),
    onSurface = Color(0xFFEDF5F1),
    surfaceVariant = Color(0xFF16241F),
    onSurfaceVariant = Color(0xFF9FB4AC),
    error = Color(0xFFFB7185),
    outline = Color(0xFF233830)
)

private val LightScheme = lightColorScheme(
    primary = Color(0xFF059669),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD1FAE5),
    onPrimaryContainer = Color(0xFF064E3B),
    secondary = Color(0xFF0284C7),
    onSecondary = Color.White,
    background = Color(0xFFF6FAF8),
    onBackground = Color(0xFF0E1B16),
    surface = Color.White,
    onSurface = Color(0xFF0E1B16),
    surfaceVariant = Color(0xFFEBF2EF),
    onSurfaceVariant = Color(0xFF4B6058),
    error = Color(0xFFE11D48),
    outline = Color(0xFFCDE0D8)
)

private val RupayTypography = Typography(
    headlineLarge = TextStyle(
        fontSize = 30.sp,
        lineHeight = 36.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.5).sp
    ),
    headlineMedium = TextStyle(
        fontSize = 24.sp,
        lineHeight = 30.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.3).sp
    ),
    headlineSmall = TextStyle(
        fontSize = 20.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.Bold
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.SemiBold
    ),
    titleSmall = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium
    ),
    labelSmall = TextStyle(
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.Medium
    )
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
            content = content
        )
    }
}

object RupayTheme {
    val extra: RupayExtraColors
        @Composable get() = LocalRupayColors.current
}
