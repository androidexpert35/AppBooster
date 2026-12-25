package com.tony.appbooster.presentation.screen.settings.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.tony.appbooster.R
import com.tony.appbooster.presentation.ui.components.RoundIconButton
import com.tony.appbooster.presentation.ui.components.ScreenHeader

/** Widest the content of a secondary screen gets, so it stays readable on tablets. */
private val MaxContentWidth = 600.dp

/**
 * Surface of a secondary screen: keeps clear of the system bars and cutouts, and centres a column
 * no wider than 600 dp.
 *
 * @param drawBehindNavigation True when the content scrolls behind the navigation bar and adds its own bottom inset.
 * @param content Header and body of the screen.
 */
@Composable
fun SettingsPage(modifier: Modifier = Modifier, drawBehindNavigation: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    Surface(modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Box(
            Modifier
                .windowInsetsPadding(
                    if (drawBehindNavigation) WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top)
                    else WindowInsets.safeDrawing
                )
                .fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(Modifier.widthIn(max = MaxContentWidth).fillMaxSize(), content = content)
        }
    }
}

/**
 * Title of a secondary screen with its back button.
 *
 * @param title Screen title.
 * @param onBack Returns to the previous screen.
 */
@Composable
fun BackHeader(title: String, onBack: () -> Unit, modifier: Modifier = Modifier) {
    ScreenHeader(
        title = title,
        modifier = modifier,
        style = MaterialTheme.typography.headlineMedium,
        leading = {
            RoundIconButton(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = stringResource(R.string.settings_back),
                onClick = onBack,
                modifier = Modifier.offset(x = (-4).dp)
            )
        }
    )
}
