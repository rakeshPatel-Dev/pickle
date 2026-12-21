package com.pickle.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.pickle.app.R

val PickleFont = FontFamily(
    Font(R.font.bricolage_grotesque_regular, FontWeight.Normal),
    Font(R.font.bricolage_grotesque_semibold, FontWeight.SemiBold),
    Font(R.font.bricolage_grotesque_extrabold, FontWeight.ExtraBold)
)

private val Base = Typography()

val Typography = Typography(
    displayLarge = Base.displayLarge.copy(fontFamily = PickleFont),
    displayMedium = Base.displayMedium.copy(fontFamily = PickleFont),
    displaySmall = Base.displaySmall.copy(fontFamily = PickleFont),
    headlineLarge = Base.headlineLarge.copy(fontFamily = PickleFont),
    headlineMedium = Base.headlineMedium.copy(fontFamily = PickleFont),
    headlineSmall = Base.headlineSmall.copy(fontFamily = PickleFont),
    titleLarge = Base.titleLarge.copy(fontFamily = PickleFont),
    titleMedium = Base.titleMedium.copy(fontFamily = PickleFont),
    titleSmall = Base.titleSmall.copy(fontFamily = PickleFont),
    bodyLarge = Base.bodyLarge.copy(fontFamily = PickleFont),
    bodyMedium = Base.bodyMedium.copy(fontFamily = PickleFont),
    bodySmall = Base.bodySmall.copy(fontFamily = PickleFont),
    labelLarge = Base.labelLarge.copy(fontFamily = PickleFont),
    labelMedium = Base.labelMedium.copy(fontFamily = PickleFont),
    labelSmall = Base.labelSmall.copy(fontFamily = PickleFont)
)
