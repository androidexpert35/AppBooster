package com.tony.appbooster.presentation.screen.settings.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.tony.appbooster.R
import com.tony.appbooster.domain.model.shizuku.ShizukuState
import com.tony.appbooster.presentation.ui.components.ScallopBadge
import com.tony.appbooster.presentation.ui.theme.AppBoosterTheme

/**
 * Summary of the Shizuku connection: secondary colors when ready, tertiary colors with the reason
 * when something is wrong.
 *
 * @param state Current state of the Shizuku service and permission.
 * @param modifier Layout modifier.
 */
@Composable
fun ShizukuStatusCard(state: ShizukuState, modifier: Modifier = Modifier) {
    val ready = state is ShizukuState.Ready
    val title = stringResource(
        when (state) {
            ShizukuState.Ready -> R.string.settings_shizuku_ready_title
            ShizukuState.NotInstalled -> R.string.settings_shizuku_missing_title
            ShizukuState.NotRunning -> R.string.settings_shizuku_stopped_title
            ShizukuState.PermissionRequired -> R.string.settings_shizuku_permission_title
            is ShizukuState.Error -> R.string.settings_shizuku_error_title
        }
    )
    val body = when (state) {
        ShizukuState.Ready -> stringResource(R.string.settings_shizuku_ready_body)
        ShizukuState.NotInstalled -> stringResource(R.string.settings_shizuku_missing_body)
        ShizukuState.NotRunning -> stringResource(R.string.settings_shizuku_stopped_body)
        ShizukuState.PermissionRequired -> stringResource(R.string.settings_shizuku_permission_body)
        is ShizukuState.Error -> state.message
    }
    val colors = MaterialTheme.colorScheme

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = if (ready) colors.secondaryContainer else colors.tertiaryContainer,
        contentColor = if (ready) colors.onSecondaryContainer else colors.onTertiaryContainer
    ) {
        Row(
            Modifier
                .semantics(mergeDescendants = true) {}
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            ScallopBadge(
                icon = if (ready) Icons.Rounded.Check else Icons.Rounded.PriorityHigh,
                side = 56.dp,
                container = if (ready) colors.primary else colors.onTertiaryContainer,
                content = if (ready) colors.onPrimary else colors.tertiaryContainer
            )
            Column {
                Text(title, style = MaterialTheme.typography.titleLarge)
                Text(body, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Preview(widthDp = 390)
@Composable
private fun ShizukuStatusCardPreview() = AppBoosterTheme(darkTheme = false) {
    Surface {
        Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ShizukuStatusCard(ShizukuState.Ready)
            ShizukuStatusCard(ShizukuState.NotRunning)
        }
    }
}
