package com.glassous.khavit.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.expressiveLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.glassous.khavit.data.ThemeMode

object KhavitColors {
    val Brand = Color(0xFF2F5BEA)
    val BrandStrong = Color(0xFF1E40AF)
    val BrandSoft = Color(0xFF6D8BFF)
    val BrandGhost = Color(0xFFEAF0FF)
    val BrandGhostDark = Color(0xFF1A2340)

    val Teal = Color(0xFF12876F)
    val Amber = Color(0xFFB4690E)
    val Danger = Color(0xFFC8392B)
    val Gold = Color(0xFFE8A33D)

    val AvatarPalette = listOf(
        Color(0xFF2F5BEA),
        Color(0xFF12876F),
        Color(0xFF8B5CF6),
        Color(0xFFD97706),
        Color(0xFFDB2777),
        Color(0xFF0891B2),
        Color(0xFF4F46E5),
        Color(0xFF059669),
    )
}

private val LightColorScheme = expressiveLightColorScheme().copy(
    primary = KhavitColors.Brand,
    onPrimary = Color.White,
    primaryContainer = KhavitColors.BrandGhost,
    onPrimaryContainer = KhavitColors.BrandStrong,
    secondary = Color(0xFF4A5568),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE8ECF3),
    onSecondaryContainer = Color(0xFF0F1520),
    tertiary = KhavitColors.Teal,
    onTertiary = Color.White,
    error = KhavitColors.Danger,
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFEEF1F6),
    onBackground = Color(0xFF0F1520),
    surface = Color(0xFFF7F8FA),
    onSurface = Color(0xFF0F1520),
    surfaceVariant = Color(0xFFE8ECF3),
    onSurfaceVariant = Color(0xFF5A6474),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFF2F4F8),
    surfaceContainerHigh = Color(0xFFE8ECF3),
    surfaceContainerHighest = Color(0xFFDFE4EE),
    outline = Color(0xFFCFD6E2),
    outlineVariant = Color(0xFFE3E7EE),
)

private val DarkColorScheme = darkColorScheme(
    primary = KhavitColors.BrandSoft,
    onPrimary = Color(0xFF081433),
    primaryContainer = KhavitColors.BrandGhostDark,
    onPrimaryContainer = Color(0xFFD5E0FF),
    secondary = Color(0xFFA7B0BD),
    onSecondary = Color(0xFF151A22),
    secondaryContainer = Color(0xFF232C38),
    onSecondaryContainer = Color(0xFFF2F4F8),
    tertiary = Color(0xFF4DD0B1),
    onTertiary = Color(0xFF00382C),
    error = Color(0xFFF28B82),
    onError = Color(0xFF410002),
    errorContainer = Color(0xFF4C1C1A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF0A0D11),
    onBackground = Color(0xFFF2F4F8),
    surface = Color(0xFF0E1116),
    onSurface = Color(0xFFF2F4F8),
    surfaceVariant = Color(0xFF1B222C),
    onSurfaceVariant = Color(0xFFA7B0BD),
    surfaceContainerLowest = Color(0xFF0A0D11),
    surfaceContainerLow = Color(0xFF151A22),
    surfaceContainer = Color(0xFF1B222C),
    surfaceContainerHigh = Color(0xFF232C38),
    surfaceContainerHighest = Color(0xFF2B3544),
    outline = Color(0xFF35404F),
    outlineVariant = Color(0xFF262E3A),
)

private val KhavitShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    largeIncreased = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(26.dp),
    extraLargeIncreased = RoundedCornerShape(30.dp),
    extraExtraLarge = RoundedCornerShape(36.dp),
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun KhavitTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    val isDark = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    MaterialExpressiveTheme(
        colorScheme = if (isDark) DarkColorScheme else LightColorScheme,
        motionScheme = MotionScheme.expressive(),
        shapes = KhavitShapes,
        content = content,
    )
}
