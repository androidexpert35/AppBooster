package com.tony.appbooster.presentation.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.tony.appbooster.R

@OptIn(ExperimentalTextApi::class)
private fun lexend(weight: FontWeight) = Font(
    resId = R.font.lexend,
    weight = weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight))
)

/** Lexend, the brand typeface, loaded from a single variable font file. */
val Lexend = FontFamily(
    lexend(FontWeight.Normal),
    lexend(FontWeight.Medium),
    lexend(FontWeight.SemiBold)
)

private fun style(size: Int, line: Int, weight: FontWeight, tight: Boolean = false) = TextStyle(
    fontFamily = Lexend,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = line.sp,
    letterSpacing = if (tight) (-0.02).em else 0.sp
)

/**
 * App type scale. Sizes come from the approved design (390 dp wide) and are meant to be used as-is:
 * screens should pick a role rather than overriding sizes.
 */
val Typography = Typography(
    displayLarge = style(48, 54, FontWeight.SemiBold, tight = true),
    displayMedium = style(48, 54, FontWeight.SemiBold, tight = true),
    /** Progress percentage. */
    displaySmall = style(48, 54, FontWeight.SemiBold, tight = true),
    /** Main screen title. */
    headlineLarge = style(34, 40, FontWeight.SemiBold, tight = true),
    /** Sheet and secondary screen title. */
    headlineMedium = style(26, 32, FontWeight.SemiBold, tight = true),
    headlineSmall = style(22, 28, FontWeight.SemiBold, tight = true),
    /** App name, tile value, current app. */
    titleLarge = style(18, 24, FontWeight.SemiBold),
    /** Settings row title. */
    titleMedium = style(16, 22, FontWeight.Medium),
    /** Section title. */
    titleSmall = style(15, 20, FontWeight.SemiBold),
    bodyLarge = style(16, 25, FontWeight.Normal),
    /** Notes and row subtitles. */
    bodyMedium = style(14, 20, FontWeight.Normal),
    /** Tile captions. */
    bodySmall = style(13, 18, FontWeight.Normal),
    /** Full-width button. */
    labelLarge = style(18, 24, FontWeight.SemiBold),
    /** Segmented toggles, text buttons. */
    labelMedium = style(15, 20, FontWeight.Medium),
    labelSmall = style(12, 16, FontWeight.Medium)
)
