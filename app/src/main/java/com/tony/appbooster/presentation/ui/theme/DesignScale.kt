package com.tony.appbooster.presentation.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

/** Width, in dp, the design was drawn for. */
private const val DESIGN_WIDTH_DP = 390f

/** Smallest reduction allowed: phones at their largest zoom are about 300 dp wide. */
private const val MIN_FACTOR = 300f / DESIGN_WIDTH_DP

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
    val context = LocalContext.current
    val systemDensity = context.resources.displayMetrics.density
    val density = remember(configuration, systemDensity) {
        // The shortest side keeps the scale steady on rotation, but in split screen it may be the
        // height of the window, which says nothing about how wide the layout is.
        val widthDp = if (context.findActivity()?.isInMultiWindowMode == true) configuration.screenWidthDp
        else configuration.smallestScreenWidthDp
        Density(
            density = systemDensity * designDensityFactor(widthDp),
            fontScale = designFontScale(configuration.fontScale)
        )
    }
    CompositionLocalProvider(LocalDensity provides density, content = content)
}

/**
 * Factor applied to the system density.
 *
 * @param widthDp Width available to the layout.
 * @return Between [MIN_FACTOR], so text stays readable in tiny windows, and 1.
 */
internal fun designDensityFactor(widthDp: Int): Float =
    if (widthDp <= 0) 1f else (widthDp / DESIGN_WIDTH_DP).coerceIn(MIN_FACTOR, 1f)

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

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
