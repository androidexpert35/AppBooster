package com.tony.appbooster.presentation.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

/**
 * App theme: brand colours, Lexend type scale and fixed design proportions.
 *
 * @param darkTheme Whether to use the dark scheme.
 * @param dynamicColor Whether to follow the wallpaper on Android 12+. Off by default, because the
 *        approved design uses brand colours.
 * @param content Themed content.
 */
@Composable
fun AppBoosterTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColors
        else -> LightColors
    }

    DesignScale {
        MaterialTheme(colorScheme = colorScheme, typography = Typography, content = content)
    }
}
