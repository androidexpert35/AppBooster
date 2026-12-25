package com.tony.appbooster.presentation.screen.dashboard.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.dialog
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.tony.appbooster.R
import com.tony.appbooster.presentation.ui.components.PrimaryButton
import com.tony.appbooster.presentation.ui.components.QuietButton
import com.tony.appbooster.presentation.ui.components.ScallopBadge
import com.tony.appbooster.presentation.ui.components.SwitchRow

private val Scrim = Color(0x9E05060E)

/**
 * Warning shown before a run, drawn inside the screen so it follows the design scale.
 *
 * Back and a tap on the scrim close it. While it is open the caller must hide the screen behind it
 * from accessibility services.
 *
 * @param visible Whether the sheet is open.
 * @param pauseWhenHot State of the pause switch, or null to hide it when temperature is unknown.
 * @param onPauseWhenHotChange Called when the switch is toggled.
 * @param hideNextTime State of the "don't show again" box.
 * @param onHideNextTimeChange Called when the box is toggled.
 * @param onLaunch Called to start the run.
 * @param onDismiss Called to close the sheet without starting.
 */
@Composable
internal fun HeatSheet(
    visible: Boolean,
    pauseWhenHot: Boolean?,
    onPauseWhenHotChange: (Boolean) -> Unit,
    hideNextTime: Boolean,
    onHideNextTimeChange: (Boolean) -> Unit,
    onLaunch: () -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler(enabled = visible, onBack = onDismiss)
    AnimatedVisibility(visible, enter = fadeIn(), exit = fadeOut()) {
        val slide = transition.animateDp(label = "sheet") { if (it == EnterExitState.Visible) 0.dp else 120.dp }
        val close = stringResource(R.string.dash_heat_close)
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Scrim)
                    .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onDismiss)
                    .semantics { contentDescription = close }
            )
            val title = stringResource(R.string.dash_heat_title)
            Surface(
                modifier = Modifier
                    .statusBarsPadding()
                    .padding(top = 24.dp)
                    .offset { IntOffset(0, slide.value.roundToPx()) }
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .semantics {
                        dialog()
                        paneTitle = title
                    },
                shape = RoundedCornerShape(topStart = 36.dp, topEnd = 36.dp),
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(
                    Modifier
                        .verticalScroll(rememberScrollState())
                        .navigationBarsPadding()
                        .padding(start = 24.dp, end = 24.dp, top = 28.dp, bottom = 16.dp)
                ) {
                    ScallopBadge(
                        Icons.Rounded.Thermostat, 84.dp,
                        MaterialTheme.colorScheme.tertiaryContainer,
                        MaterialTheme.colorScheme.onTertiaryContainer
                    )
                    Text(
                        title,
                        Modifier.padding(top = 16.dp).semantics { heading() },
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Text(
                        stringResource(R.string.dash_heat_body),
                        Modifier.padding(top = 8.dp),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        stringResource(R.string.dash_heat_advice),
                        Modifier.padding(top = 12.dp, bottom = 18.dp),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (pauseWhenHot != null) {
                        SwitchRow(
                            title = stringResource(R.string.dash_heat_pause_title),
                            subtitle = stringResource(R.string.dash_heat_pause_body),
                            checked = pauseWhenHot,
                            onCheckedChange = onPauseWhenHotChange,
                            shape = RoundedCornerShape(24.dp)
                        )
                    }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp, bottom = 10.dp)
                            .heightIn(min = 48.dp)
                            .toggleable(hideNextTime, role = Role.Checkbox, onValueChange = onHideNextTimeChange),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(hideNextTime, onCheckedChange = null)
                        Text(
                            stringResource(R.string.dash_heat_hide),
                            Modifier.padding(start = 12.dp),
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                    PrimaryButton(stringResource(R.string.dash_launch), onLaunch)
                    QuietButton(stringResource(R.string.dash_not_now), onDismiss)
                }
            }
        }
    }
}
