package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val DayFlowLightColorScheme = lightColorScheme(
    primary = BrandPurple,
    onPrimary = BrandWhite,
    primaryContainer = LightPurple,
    onPrimaryContainer = DarkPurple,
    secondary = DarkPurple,
    onSecondary = BrandWhite,
    secondaryContainer = SoftLavenderTint,
    onSecondaryContainer = DarkPurple,
    tertiary = VioletAccent,
    onTertiary = BrandWhite,
    background = LightBackground,
    onBackground = TextPrimary,
    surface = LightSurface,
    onSurface = TextPrimary,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = TextSecondary,
    outline = LightOutline,
    error = RoseError,
    onError = BrandWhite,
    errorContainer = RoseErrorContainer,
    onErrorContainer = RoseError,
)

private val DayFlowDarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = VioletAccent,
    onSecondary = BrandWhite,
    secondaryContainer = DarkSurfaceVariant,
    onSecondaryContainer = DarkOnPrimaryContainer,
    tertiary = LightPurple,
    onTertiary = DarkPurple,
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkTextSecondary,
    outline = DarkOutline,
    error = RoseError,
    onError = BrandWhite,
    errorContainer = RoseErrorContainer,
    onErrorContainer = RoseError,
)

val DayFlowShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun DayFlowTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DayFlowDarkColorScheme else DayFlowLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = DayFlowTypography,
        shapes = DayFlowShapes,
        content = content
    )
}
