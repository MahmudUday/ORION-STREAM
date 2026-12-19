package com.orion.stream.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.orion.stream.data.AppSettings
import com.orion.stream.data.ThemeMode

@Immutable
data class OrionPalette(
    val background: Color,
    val surface: Color,
    val surfaceHigh: Color,
    val surfaceHighest: Color,
    val outline: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val primary: Color,
    val secondary: Color,
    val onAccent: Color,
    val isDark: Boolean
) {
    val accentBrush: Brush
        get() = Brush.linearGradient(listOf(primary, secondary))
}

val LocalOrionPalette = staticCompositionLocalOf {
    OrionPalette(
        background = Color.Black,
        surface = Color(0xFF0B0D12),
        surfaceHigh = Color(0xFF12151D),
        surfaceHighest = Color(0xFF191D28),
        outline = Color(0xFF252A36),
        textPrimary = Color(0xFFF7F8FC),
        textSecondary = Color(0xFFA7AEC0),
        textTertiary = Color(0xFF6E768A),
        primary = Color(0xFF4C8DFF),
        secondary = Color(0xFF8B5CF6),
        onAccent = Color(0xFF06101F),
        isDark = true
    )
}

val OrionShapes = androidx.compose.material3.Shapes(
    extraSmall = RoundedCornerShape(10),
    small = RoundedCornerShape(14),
    medium = RoundedCornerShape(18),
    large = RoundedCornerShape(24),
    extraLarge = RoundedCornerShape(30)
)

private val OrionTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 34.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.8).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 27.sp,
        lineHeight = 33.sp,
        letterSpacing = (-0.4).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.2).sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        lineHeight = 25.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.5.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 19.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 10.5.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.2.sp
    )
)

@Composable
fun OrionTheme(
    settings: AppSettings,
    forceDark: Boolean = false,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val dark = forceDark || when (settings.themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.AMOLED, ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }
    val amoled = dark && (forceDark || settings.themeMode == ThemeMode.AMOLED)

    val background = when {
        !dark -> Color(0xFFF4F6FB)
        amoled -> Color.Black
        else -> Color(0xFF07090E)
    }
    val surface = when {
        !dark -> Color.White
        amoled -> Color(0xFF0B0D12)
        else -> Color(0xFF10131A)
    }
    val surfaceHigh = when {
        !dark -> Color(0xFFEDF0F7)
        amoled -> Color(0xFF12151D)
        else -> Color(0xFF171B24)
    }
    val surfaceHighest = when {
        !dark -> Color(0xFFE3E8F2)
        amoled -> Color(0xFF191D28)
        else -> Color(0xFF1E2330)
    }
    val outline = when {
        !dark -> Color(0xFFD8DEEA)
        amoled -> Color(0xFF252A36)
        else -> Color(0xFF2A3040)
    }
    val textPrimary = if (dark) Color(0xFFF7F8FC) else Color(0xFF111420)
    val textSecondary = if (dark) Color(0xFFA7AEC0) else Color(0xFF4B5368)
    val textTertiary = if (dark) Color(0xFF6E768A) else Color(0xFF7B8398)
    val primary = Color(settings.accent.primaryHex)
    val secondary = Color(settings.accent.secondaryHex)

    val palette = OrionPalette(
        background = background,
        surface = surface,
        surfaceHigh = surfaceHigh,
        surfaceHighest = surfaceHighest,
        outline = outline,
        textPrimary = textPrimary,
        textSecondary = textSecondary,
        textTertiary = textTertiary,
        primary = primary,
        secondary = secondary,
        onAccent = if (dark) Color(0xFF06101F) else Color.White,
        isDark = dark
    )

    val errorColor = if (dark) Color(0xFFFF7A8A) else Color(0xFFC62839)
    val errorContainer = if (dark) Color(0xFF3A1018) else Color(0xFFFFE3E6)
    val onErrorContainer = if (dark) Color(0xFFFFD9DE) else Color(0xFF6B0F1B)
    val inverseSurface = if (dark) Color(0xFFEDEFF5) else Color(0xFF1A1D27)
    val inverseOnSurface = if (dark) Color(0xFF151821) else Color(0xFFF7F8FC)

    val scheme = if (dark) {
        darkColorScheme(
            primary = primary,
            onPrimary = palette.onAccent,
            primaryContainer = primary.copy(alpha = 0.20f),
            onPrimaryContainer = textPrimary,
            inversePrimary = primary,
            secondary = secondary,
            onSecondary = palette.onAccent,
            secondaryContainer = surfaceHigh,
            onSecondaryContainer = textPrimary,
            tertiary = secondary,
            onTertiary = palette.onAccent,
            background = background,
            onBackground = textPrimary,
            surface = surface,
            onSurface = textPrimary,
            surfaceVariant = surfaceHigh,
            onSurfaceVariant = textSecondary,
            surfaceTint = primary,
            inverseSurface = inverseSurface,
            inverseOnSurface = inverseOnSurface,
            error = errorColor,
            onError = Color(0xFF2A0509),
            errorContainer = errorContainer,
            onErrorContainer = onErrorContainer,
            outline = outline,
            outlineVariant = outline.copy(alpha = 0.65f),
            scrim = Color.Black,
            surfaceBright = surfaceHighest,
            surfaceDim = background,
            surfaceContainerLowest = background,
            surfaceContainerLow = surface,
            surfaceContainer = surface,
            surfaceContainerHigh = surfaceHigh,
            surfaceContainerHighest = surfaceHighest
        )
    } else {
        lightColorScheme(
            primary = primary,
            onPrimary = Color.White,
            primaryContainer = primary.copy(alpha = 0.14f),
            onPrimaryContainer = Color(0xFF0B1A33),
            inversePrimary = Color(0xFF9CC0FF),
            secondary = secondary,
            onSecondary = Color.White,
            secondaryContainer = surfaceHigh,
            onSecondaryContainer = textPrimary,
            tertiary = secondary,
            onTertiary = Color.White,
            background = background,
            onBackground = textPrimary,
            surface = surface,
            onSurface = textPrimary,
            surfaceVariant = surfaceHigh,
            onSurfaceVariant = textSecondary,
            surfaceTint = primary,
            inverseSurface = inverseSurface,
            inverseOnSurface = inverseOnSurface,
            error = errorColor,
            onError = Color.White,
            errorContainer = errorContainer,
            onErrorContainer = onErrorContainer,
            outline = outline,
            outlineVariant = outline.copy(alpha = 0.65f),
            scrim = Color.Black,
            surfaceBright = surface,
            surfaceDim = background,
            surfaceContainerLowest = surface,
            surfaceContainerLow = surface,
            surfaceContainer = surface,
            surfaceContainerHigh = surfaceHigh,
            surfaceContainerHighest = surfaceHighest
        )
    }

    CompositionLocalProvider(LocalOrionPalette provides palette) {
        MaterialTheme(
            colorScheme = scheme,
            typography = OrionTypography,
            shapes = OrionShapes,
            content = content
        )
    }
}
