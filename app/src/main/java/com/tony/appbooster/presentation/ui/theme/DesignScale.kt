package com.tony.appbooster.presentation.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

/** Width, in dp, the design was drawn for. */
private const val DESIGN_WIDTH_DP = 390f

/** Text enlargement treated as a manufacturer default and absorbed. */
private const val ABSORBED_FONT_SCALE = 1.3f

/**
 * Keeps the proportions of the approved design on phones whose display is zoomed in.
 *
 * Manufacturers such as Samsung and Oppo often ship with a narrow logical width (320–384 dp) and
 * enlarged text, which would break a layout that is already generous. Below [DESIGN_WIDTH_DP] the
 * whole interface is shrunk to fit that width. Wider screens keep the system density.
 *
 * `Dialog` and `Popup` restore the system density: wrap their content in this function again.
 *
 * @param content Content laid out with the design density.
 */
@Composable
fun DesignScale(content: @Composable () -> Unit) {
    val configuration = LocalConfiguration.current
    // Read from resources, not LocalDensity, so nesting this function never scales twice.
    val systemDensity = LocalContext.current.resources.displayMetrics.density
    val density = remember(configuration, systemDensity) {
        Density(
            density = systemDensity * designDensityFactor(configuration.smallestScreenWidthDp),
            fontScale = designFontScale(configuration.fontScale)
        )
    }
    CompositionLocalProvider(LocalDensity provides density, content = content)
}

/**
 * Factor applied to the system density.
 *
 * @param smallestWidthDp Shortest side of the window; it does not change on rotation.
 * @return 1 or less.
 */
internal fun designDensityFactor(smallestWidthDp: Int): Float =
    if (smallestWidthDp <= 0) 1f else (smallestWidthDp / DESIGN_WIDTH_DP).coerceAtMost(1f)

/**
 * Text scale to use in place of the system one.
 *
 * Enlargements up to [ABSORBED_FONT_SCALE] are absorbed. Anything above is a deliberate
 * accessibility choice and still makes text larger.
 *
 * @param systemFontScale Text scale chosen in system settings.
 */
internal fun designFontScale(systemFontScale: Float): Float =
    if (systemFontScale <= ABSORBED_FONT_SCALE) systemFontScale.coerceAtMost(1f)
    else systemFontScale / ABSORBED_FONT_SCALE
