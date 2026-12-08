package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.dp

private val BrandLightColorScheme = lightColorScheme(
    primary = PrimaryBlue,
    onPrimary = CardSurface,
    primaryContainer = SecondaryBlueBg,
    onPrimaryContainer = MainText,
    secondary = ActionYellow,
    onSecondary = MainText,
    secondaryContainer = YellowTint,
    onSecondaryContainer = MainText,
    tertiary = SuccessGreen,
    onTertiary = CardSurface,
    tertiaryContainer = SuccessTint,
    onTertiaryContainer = SuccessDarkText,
    background = AppBackground,
    onBackground = MainText,
    surface = CardSurface,
    onSurface = MainText,
    surfaceVariant = AppBackground,
    onSurfaceVariant = SecondaryText,
    surfaceContainerLowest = CardSurface,
    surfaceContainerLow = BlueTint,
    surfaceContainer = AppBackground,
    surfaceContainerHigh = SecondaryBlueBg,
    surfaceContainerHighest = BorderDivider,
    outline = BorderDivider,
    outlineVariant = BorderDivider,
    error = ErrorRed,
    onError = CardSurface,
    errorContainer = ErrorTint,
    onErrorContainer = ErrorRed
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun FireSafetyTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = BrandLightColorScheme,
        typography = Typography,
        shapes = AppShapes
    ) {
        CompositionLocalProvider(
            LocalContentColor provides BrandLightColorScheme.onBackground,
            content = content
        )
    }
}
