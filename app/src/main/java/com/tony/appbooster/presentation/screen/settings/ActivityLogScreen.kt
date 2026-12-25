package com.tony.appbooster.presentation.screen.settings

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tony.appbooster.R
import com.tony.appbooster.domain.model.common.OptimizationLogEntry
import com.tony.appbooster.presentation.screen.dashboard.components.OptimizationActivityFeed
import com.tony.appbooster.presentation.screen.settings.components.BackHeader
import com.tony.appbooster.presentation.screen.settings.components.SettingsPage
import com.tony.appbooster.presentation.ui.theme.AppBoosterTheme
import com.tony.appbooster.presentation.viewmodel.main.MainViewModel

/**
 * Full-height activity log, reached from Settings.
 *
 * @param viewModel Shared [MainViewModel] that collects the log entries.
 * @param onBack Returns to Settings.
 */
@Composable
fun ActivityLogScreen(viewModel: MainViewModel, onBack: () -> Unit) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    ActivityLogContent(entries = uiState.data?.logEntries.orEmpty(), onBack = onBack)
}

@Composable
private fun ActivityLogContent(entries: List<OptimizationLogEntry>, onBack: () -> Unit) {
    SettingsPage {
        BackHeader(
            title = stringResource(R.string.settings_activity_log),
            onBack = onBack,
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 8.dp)
        )
        // The feed brings its own horizontal padding.
        OptimizationActivityFeed(
            entries = entries,
            modifier = Modifier.weight(1f).padding(top = 22.dp, bottom = 20.dp),
            isExpanded = true,
            fillHeight = true
        )
    }
}

@Preview(widthDp = 390, heightDp = 780)
@Composable
private fun ActivityLogPreview() = AppBoosterTheme(darkTheme = true) {
    ActivityLogContent(entries = emptyList(), onBack = {})
}
