package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private val DramaDarkColorScheme = darkColorScheme(
    primary = LuminousViolet,
    onPrimary = PureWhite,
    primaryContainer = DeepVioletContainer,
    onPrimaryContainer = ElectricLilac,
    secondary = YuanGold,
    onSecondary = ObsidianBlack,
    secondaryContainer = Color(0xFF3A2A0A),
    onSecondaryContainer = YuanGold,
    tertiary = HeartCrimson,
    onTertiary = PureWhite,
    background = ObsidianBlack,
    onBackground = PureWhite,
    surface = ObsidianSurface,
    onSurface = PureWhite,
    surfaceVariant = ObsidianSurfaceHigh,
    onSurfaceVariant = MutedLavender,
    outline = ObsidianCardBorder,
    outlineVariant = Color(0xFF281945),
    error = ErrorRose,
    onError = PureWhite
)

private val DramaShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp)
)

@Composable
fun DramaAiTheme(
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = DramaDarkColorScheme,
            typography = DramaTypography,
            shapes = DramaShapes,
            content = content
        )
    }
}
