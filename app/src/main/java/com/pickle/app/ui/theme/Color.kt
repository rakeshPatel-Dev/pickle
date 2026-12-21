package com.pickle.app.ui.theme

import androidx.compose.ui.graphics.Color

// Pickle color config.
// Every color used in the app is defined here. Change a value and it updates
// everywhere (theme, chat bubbles, meal cards, avatars, buttons, icons).

// Brand and accents
val PickleGreen = Color(0xFF187A52)        // fresh dill
val PickleGreenDark = Color(0xFF0E4D34)
val PickleGreenLight = Color(0xFFC8F27A)   // lime pop
val PickleSun = Color(0xFFFFC53D)          // mustard seed
val PickleCoral = Color(0xFFC92F62)        // pickled radish
val PickleDanger = Color(0xFFB42318)
val PickleLilac = Color(0xFF7A45A8)        // red onion
val PickleSky = Color(0xFF2457D6)          // cobalt

// Text and icons on accent-colored buttons, cards and gradients
val PickleOnAccent = Color(0xFFFFFFFF)

// Light theme
val PickleCream = Color(0xFFF7F9F5)
val PickleInk = Color(0xFF14211B)
val PickleInkSoft = Color(0xFF4A5A52)
val PickleCard = Color(0xFFFFFFFF)
val PickleSurfaceVariant = Color(0xFFEBF1EA)
val PickleOutline = Color(0xFFCBD7CD)
val PickleError = Color(0xFFB42318)
val PickleOnError = PickleOnAccent
val PickleOnPrimary = PickleOnAccent
val PickleOnPrimaryContainer = PickleGreenDark
val PickleOnSecondary = PickleInk
val PickleOnTertiary = PickleOnAccent

// Dark theme
val PickleCreamDark = Color(0xFF0F1613)
val PickleInkDark = Color(0xFFEAF2EC)
val PickleInkSoftDark = Color(0xFFABBBB1)
val PickleCardDark = Color(0xFF18221D)
val PickleSurfaceVariantDark = Color(0xFF223029)
val PickleOutlineDark = Color(0xFF35463D)
val PickleErrorDark = Color(0xFFFFB4AB)
val PickleOnErrorDark = Color(0xFF5C0F0A)
val PickleOnPrimaryDark = Color(0xFF12301F)
val PickleOnPrimaryContainerDark = PickleOnAccent
val PickleOnSecondaryDark = Color(0xFF3A2A00)
val PickleOnTertiaryDark = PickleOnAccent

// Chat bubbles (light / dark)
val PickleBubbleIn = Color(0xFFFFFFFF)
val PickleBubbleInBorder = Color(0xFFDCE5DD)
val PickleBubbleOut = Color(0xFF14573C)
val PickleBubbleOutText = Color(0xFFFFFFFF)
val PickleBubbleInDark = Color(0xFF1F2B25)
val PickleBubbleInBorderDark = Color(0xFF30413A)
val PickleBubbleOutDark = Color(0xFFC8F27A)
val PickleBubbleOutTextDark = Color(0xFF14211B)
val PickleTick = Color(0xFFC8F27A)
val PickleTickDark = Color(0xFF187A52)
val PickleOnline = Color(0xFF2FBF71)
val PickleScrim = Color(0xFF0B120E)

// Meal card gradients
val PickleBreakfastStart = Color(0xFF94500A)
val PickleBreakfastEnd = Color(0xFFAD6000)
val PickleLunchStart = Color(0xFFAD2552)
val PickleLunchEnd = Color(0xFFC92F62)
val PickleTeaStart = Color(0xFF0B5F5C)
val PickleTeaEnd = Color(0xFF107C74)
val PickleDinnerStart = Color(0xFF233A8F)
val PickleDinnerEnd = Color(0xFF3F55B8)

// Avatar colors, picked by name hash
val PickleAvatarPalette = listOf(
    Color(0xFF187A52),
    Color(0xFFC92F62),
    Color(0xFF2457D6),
    Color(0xFF7A45A8),
    Color(0xFF9C5700),
    Color(0xFF0D7470)
)