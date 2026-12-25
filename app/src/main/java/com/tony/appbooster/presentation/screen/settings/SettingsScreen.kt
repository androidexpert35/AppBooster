package com.tony.appbooster.presentation.screen.settings

import android.widget.Toast
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tony.appbooster.R
import com.tony.appbooster.domain.model.settings.AppOptimizationType
import com.tony.appbooster.domain.model.settings.PreferenceToggle
import com.tony.appbooster.domain.model.shizuku.ShizukuState
import com.tony.appbooster.presentation.permission.NotificationPermissionGate
import com.tony.appbooster.presentation.screen.common.basescreen.AppBaseScreen
import com.tony.appbooster.presentation.screen.settings.components.BackHeader
import com.tony.appbooster.presentation.screen.settings.components.SettingsPage
import com.tony.appbooster.presentation.screen.settings.components.ShizukuStatusCard
import com.tony.appbooster.presentation.ui.components.ChoiceRow
import com.tony.appbooster.presentation.ui.components.ExpandRow
import com.tony.appbooster.presentation.ui.components.GroupGap
import com.tony.appbooster.presentation.ui.components.LinkRow
import com.tony.appbooster.presentation.ui.components.SectionTitle
import com.tony.appbooster.presentation.ui.components.SwitchRow
import com.tony.appbooster.presentation.ui.components.groupShape
import com.tony.appbooster.presentation.ui.theme.AppBoosterTheme
import com.tony.appbooster.presentation.viewmodel.settings.SettingsUiEvent
import com.tony.appbooster.presentation.viewmodel.settings.SettingsUiState
import com.tony.appbooster.presentation.viewmodel.settings.SettingsViewModel

/** Questions of "Good to know" with their answers, in order. */
private val Questions = listOf(
    R.string.settings_faq_warm_question to R.string.settings_faq_warm_answer,
    R.string.settings_faq_meanwhile_question to R.string.settings_faq_meanwhile_answer,
    R.string.settings_faq_data_question to R.string.settings_faq_data_answer,
    R.string.settings_faq_again_question to R.string.settings_faq_again_answer
)

/**
 * Settings: Shizuku status, optimization mode, heat and notification choices, common questions and
 * app information.
 *
 * Turning on the final notification asks for the notification permission when it is missing.
 *
 * @param onBack Returns to the dashboard.
 * @param onOpenActivityLog Opens the activity log.
 * @param viewModel State and actions of the screen.
 */
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenActivityLog: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    // Held above the base screen so that they outlive its state changes.
    val scrollState = rememberScrollState()
    var openQuestion by rememberSaveable { mutableIntStateOf(0) }

    NotificationPermissionGate { runWithNotificationPermission ->
        AppBaseScreen(uiState = uiState) { data ->
            SettingsContent(
                data = data,
                openQuestion = openQuestion,
                onQuestionClick = { index -> openQuestion = if (openQuestion == index) -1 else index },
                onModeSelected = { viewModel.onEvent(SettingsUiEvent.OnOptimizationTypeSelected(it)) },
                onPreferenceChanged = { toggle, enabled ->
                    // Saved first: the choice holds whatever the answer to the permission request.
                    viewModel.onEvent(SettingsUiEvent.OnPreferenceChanged(toggle, enabled))
                    if (toggle == PreferenceToggle.NOTIFY_WHEN_DONE && enabled) {
                        runWithNotificationPermission {}
                    }
                },
                onBack = onBack,
                onOpenActivityLog = onOpenActivityLog,
                scrollState = scrollState
            )
        }
    }
}

@Composable
private fun SettingsContent(
    data: SettingsUiState,
    openQuestion: Int,
    onQuestionClick: (Int) -> Unit,
    onModeSelected: (AppOptimizationType) -> Unit,
    onPreferenceChanged: (PreferenceToggle, Boolean) -> Unit,
    onBack: () -> Unit,
    onOpenActivityLog: () -> Unit,
    scrollState: ScrollState = rememberScrollState()
) {
    SettingsPage(drawBehindNavigation = true) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .navigationBarsPadding()
                .padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 20.dp)
        ) {
            BackHeader(stringResource(R.string.settings_heading), onBack)
            ShizukuStatusCard(data.shizukuState, Modifier.padding(top = 22.dp))
            ModeSection(data.appOptimizationType, onModeSelected)
            HeatSection(data, onPreferenceChanged)

            SectionTitle(stringResource(R.string.settings_faq_section))
            Column(verticalArrangement = Arrangement.spacedBy(GroupGap)) {
                Questions.forEachIndexed { index, (question, answer) ->
                    ExpandRow(
                        title = stringResource(question),
                        body = stringResource(answer),
                        expanded = index == openQuestion,
                        onToggle = { onQuestionClick(index) },
                        shape = groupShape(index, Questions.size)
                    )
                }
            }

            AboutSection(data.appVersionName, onOpenActivityLog)
        }
    }
}

@Composable
private fun ModeSection(selected: AppOptimizationType, onSelected: (AppOptimizationType) -> Unit) {
    SectionTitle(stringResource(R.string.settings_mode_section))
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(GroupGap)) {
        ChoiceRow(
            title = stringResource(R.string.settings_mode_speed_title),
            subtitle = stringResource(R.string.settings_mode_speed_body),
            selected = selected == AppOptimizationType.SPEED_PROFILE,
            onSelect = { onSelected(AppOptimizationType.SPEED_PROFILE) },
            shape = groupShape(0, 2)
        )
        ChoiceRow(
            title = stringResource(R.string.settings_mode_full_title),
            subtitle = stringResource(R.string.settings_mode_full_body),
            selected = selected == AppOptimizationType.FULL_OPTIMIZATION,
            onSelect = { onSelected(AppOptimizationType.FULL_OPTIMIZATION) },
            shape = groupShape(1, 2)
        )
    }
}

@Composable
private fun HeatSection(data: SettingsUiState, onChanged: (PreferenceToggle, Boolean) -> Unit) {
    // Without a temperature reading there is nothing to pause on.
    val count = if (data.canPauseWhenHot) 3 else 2
    val offset = count - 2

    SectionTitle(stringResource(R.string.settings_heat_section))
    Column(verticalArrangement = Arrangement.spacedBy(GroupGap)) {
        if (data.canPauseWhenHot) {
            SwitchRow(
                title = stringResource(R.string.settings_pause_hot_title),
                subtitle = stringResource(R.string.settings_pause_hot_body),
                checked = data.preferences.pauseWhenHot,
                onCheckedChange = { onChanged(PreferenceToggle.PAUSE_WHEN_HOT, it) },
                shape = groupShape(0, count)
            )
        }
        SwitchRow(
            title = stringResource(R.string.settings_heat_reminder_title),
            subtitle = stringResource(R.string.settings_heat_reminder_body),
            checked = data.preferences.showHeatReminder,
            onCheckedChange = { onChanged(PreferenceToggle.HEAT_REMINDER, it) },
            shape = groupShape(offset, count)
        )
        SwitchRow(
            title = stringResource(R.string.settings_notify_done_title),
            subtitle = stringResource(R.string.settings_notify_done_body),
            checked = data.preferences.notifyWhenDone,
            onCheckedChange = { onChanged(PreferenceToggle.NOTIFY_WHEN_DONE, it) },
            shape = groupShape(offset + 1, count)
        )
    }
}

@Composable
private fun AboutSection(versionName: String, onOpenActivityLog: () -> Unit) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val sourceUrl = stringResource(R.string.about_open_source_url)
    val noBrowser = stringResource(R.string.settings_no_browser)

    SectionTitle(stringResource(R.string.settings_about_section))
    Column(verticalArrangement = Arrangement.spacedBy(GroupGap)) {
        LinkRow(
            title = stringResource(R.string.settings_version),
            shape = groupShape(0, 3),
            value = versionName
        )
        LinkRow(
            title = stringResource(R.string.settings_activity_log),
            shape = groupShape(1, 3),
            onClick = onOpenActivityLog
        )
        LinkRow(
            title = stringResource(R.string.settings_source_code),
            shape = groupShape(2, 3),
            icon = Icons.AutoMirrored.Rounded.OpenInNew,
            onClick = {
                // openUri throws when no app can handle the link.
                runCatching { uriHandler.openUri(sourceUrl) }
                    .onFailure { Toast.makeText(context, noBrowser, Toast.LENGTH_SHORT).show() }
            }
        )
    }
}

@Composable
private fun SettingsPreviewContent(data: SettingsUiState) = SettingsContent(
    data = data,
    openQuestion = 0,
    onQuestionClick = {},
    onModeSelected = {},
    onPreferenceChanged = { _, _ -> },
    onBack = {},
    onOpenActivityLog = {}
)

@Preview(widthDp = 390, heightDp = 1330, name = "Settings - light")
@Composable
private fun SettingsLightPreview() = AppBoosterTheme(darkTheme = false) {
    SettingsPreviewContent(
        SettingsUiState(appVersionName = "1.7.0", shizukuState = ShizukuState.Ready, canPauseWhenHot = true)
    )
}

@Preview(widthDp = 390, heightDp = 1330, name = "Settings - dark, not running")
@Composable
private fun SettingsDarkPreview() = AppBoosterTheme(darkTheme = true) {
    SettingsPreviewContent(
        SettingsUiState(appVersionName = "1.7.0", shizukuState = ShizukuState.NotRunning)
    )
}
