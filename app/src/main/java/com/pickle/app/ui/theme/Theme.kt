package com.pickle.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = PickleGreenLight,
    onPrimary = Color(0xFF17330A),
    primaryContainer = PickleGreenDark,
    onPrimaryContainer = Color.White,
    secondary = PickleSun,
    onSecondary = Color(0xFF3F2E00),
    tertiary = PickleCoral,
    onTertiary = Color.White,
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF601410),
    background = PickleCreamDark,
    onBackground = PickleInkDark,
    surface = PickleCardDark,
    onSurface = PickleInkDark,
    surfaceVariant = Color(0xFF26311E),
    onSurfaceVariant = PickleInkSoftDark,
    outline = Color(0xFF3A4631)
)

private val LightColorScheme = lightColorScheme(
    primary = PickleGreen,
    onPrimary = Color.White,
    primaryContainer = PickleGreenLight,
    onPrimaryContainer = PickleGreenDark,
    secondary = PickleSun,
    onSecondary = PickleInk,
    tertiary = PickleCoral,
    onTertiary = Color.White,
    error = Color(0xFFA8271C),
    onError = Color.White,
    background = PickleCream,
    onBackground = PickleInk,
    surface = PickleCard,
    onSurface = PickleInk,
    surfaceVariant = Color(0xFFF1F6EA),
    onSurfaceVariant = PickleInkSoft,
    outline = Color(0xFFC9D6BC)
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
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
        shapes = PickleShapes,
        typography = Typography,
        content = content
    )
}
