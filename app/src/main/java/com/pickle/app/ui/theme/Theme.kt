package com.pickle.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = PickleGreenLight,
    onPrimary = PickleOnPrimaryDark,
    primaryContainer = PickleGreenDark,
    onPrimaryContainer = PickleOnPrimaryContainerDark,
    secondary = PickleSun,
    onSecondary = PickleOnSecondaryDark,
    tertiary = PickleCoral,
    onTertiary = PickleOnTertiaryDark,
    error = PickleErrorDark,
    onError = PickleOnErrorDark,
    background = PickleCreamDark,
    onBackground = PickleInkDark,
    surface = PickleCardDark,
    onSurface = PickleInkDark,
    surfaceVariant = PickleSurfaceVariantDark,
    onSurfaceVariant = PickleInkSoftDark,
    outline = PickleOutlineDark
)

private val LightColorScheme = lightColorScheme(
    primary = PickleGreen,
    onPrimary = PickleOnPrimary,
    primaryContainer = PickleGreenLight,
    onPrimaryContainer = PickleOnPrimaryContainer,
    secondary = PickleSun,
    onSecondary = PickleOnSecondary,
    tertiary = PickleCoral,
    onTertiary = PickleOnTertiary,
    error = PickleError,
    onError = PickleOnError,
    background = PickleCream,
    onBackground = PickleInk,
    surface = PickleCard,
    onSurface = PickleInk,
    surfaceVariant = PickleSurfaceVariant,
    onSurfaceVariant = PickleInkSoft,
    outline = PickleOutline
)

private val PickleShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp)
)

@Composable
fun PickleTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        shapes = PickleShapes,
        typography = Typography
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = colorScheme.background,
            contentColor = colorScheme.onBackground,
            content = content
        )
    }
}
