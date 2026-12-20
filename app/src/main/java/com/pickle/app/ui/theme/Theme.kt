package com.pickle.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = PickleGreenLight,
    onPrimary = Color(0xFF143600),
    background = PickleSurfaceDark,
    onBackground = PickleOnSurfaceDark,
    surface = PickleSurfaceDark,
    onSurface = PickleOnSurfaceDark
)

private val LightColorScheme = lightColorScheme(
    primary = PickleGreen,
    onPrimary = Color.White,
    background = PickleSurface,
    onBackground = PickleOnSurface,
    surface = PickleSurface,
    onSurface = PickleOnSurface
)

@Composable
fun PickleTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
        typography = Typography,
        content = content
    )
}
