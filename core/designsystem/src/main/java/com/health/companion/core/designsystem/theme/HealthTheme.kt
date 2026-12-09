package com.health.companion.core.designsystem.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val LightColors = lightColorScheme(
    primary = Color(0xFF0C8FA6),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFB5F0F2),
    onPrimaryContainer = Color(0xFF032A30),
    secondary = Color(0xFF70B7B0),
    onSecondary = Color(0xFF072221),
    tertiary = Color(0xFF8695FF),
    background = Color(0xFFF3F8FB),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF102033),
    onSurfaceVariant = Color(0xFF5A6E82),
    error = Color(0xFFD94B5B),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF0EA5E9),
    onPrimary = Color(0xFFFFFFFF),
    secondary = Color(0xFF38BDF8),
    tertiary = Color(0xFFB6C1FF),
    background = Color(0xFF0D1117),
    onBackground = Color(0xFFE2E8F0),
    surface = Color(0xFF0D1117),
    onSurface = Color(0xFFE2E8F0),
    surfaceVariant = Color(0xFF131C29),
    onSurfaceVariant = Color(0xFF5D6A7E),
    outline = Color(0xFF1E2A3A),
    error = Color(0xFFFF7685),
)

@Immutable
object HealthGradients {
    val hero: Brush = Brush.linearGradient(
        colors = listOf(Color(0xFF0A718A), Color(0xFF4CC0C7), Color(0xFF9AE7D7)),
    )
    val calm: Brush = Brush.linearGradient(
        colors = listOf(Color(0xFFF8FDFF), Color(0xFFE7F8FA)),
    )
    val alert: Brush = Brush.linearGradient(
        colors = listOf(Color(0xFFFFD9DE), Color(0xFFFFEEF1)),
    )
    val glass: Brush = Brush.linearGradient(
        colors = listOf(Color(0x99FFFFFF), Color(0x55FFFFFF)),
    )
}

@Immutable
class HealthSpacing(
    val xs: androidx.compose.ui.unit.Dp = 4.dp,
    val sm: androidx.compose.ui.unit.Dp = 8.dp,
    val md: androidx.compose.ui.unit.Dp = 16.dp,
    val lg: androidx.compose.ui.unit.Dp = 24.dp,
    val xl: androidx.compose.ui.unit.Dp = 32.dp,
)

val LocalHealthSpacing = staticCompositionLocalOf { HealthSpacing() }

private val CompanionTypography = androidx.compose.material3.Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 38.sp,
        lineHeight = 44.sp,
        letterSpacing = (-0.8).sp,
    ),
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.4).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.3.sp,
    ),
)

@Composable
fun HealthCompanionTheme(
    // Dark-first app theme. Dynamic color is off by default so the brand dark palette
    // (below) is used verbatim instead of being overridden on Android 12+.
    useDarkTheme: Boolean = true,
    useDynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val colorScheme = when {
        useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (useDarkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        useDarkTheme -> DarkColors
        else -> LightColors
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = CompanionTypography,
        content = content,
    )
}