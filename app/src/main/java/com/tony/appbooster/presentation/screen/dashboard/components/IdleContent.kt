package com.tony.appbooster.presentation.screen.dashboard.components

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.tony.appbooster.R
import com.tony.appbooster.domain.model.common.OptimizationAnalysis
import com.tony.appbooster.domain.model.settings.AppOptimizationType
import com.tony.appbooster.presentation.screen.dashboard.DashboardPhase
import com.tony.appbooster.presentation.screen.dashboard.calendarDaysBetween
import com.tony.appbooster.presentation.ui.components.ModeToggle
import com.tony.appbooster.presentation.ui.components.PrimaryButton
import com.tony.appbooster.presentation.ui.components.QuietButton
import com.tony.appbooster.presentation.ui.components.SecondaryButton
import com.tony.appbooster.presentation.ui.components.Tile
import com.tony.appbooster.presentation.ui.components.TileRow
import com.tony.appbooster.presentation.ui.components.WavyProgress
import com.tony.appbooster.presentation.viewmodel.main.MainUiModel

/** Big screen title, announced as a heading. */
@Composable
internal fun PhaseTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier.padding(top = 8.dp).semantics { heading() },
        style = MaterialTheme.typography.headlineLarge
    )
}

/** Explanation under a [PhaseTitle]. */
@Composable
internal fun PhaseBody(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier.padding(top = 6.dp, bottom = 14.dp),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

/**
 * Texts and tiles of the phases where nothing is running.
 *
 * @param phase One of the idle phases.
 * @param model State the numbers come from.
 */
@Composable
internal fun IdleContent(phase: DashboardPhase, model: MainUiModel) {
    val analysis = model.optimizationAnalysis
    when (phase) {
        DashboardPhase.READY -> {
            val count = analysis.appsNeedingOptimization
            PhaseTitle(pluralStringResource(R.plurals.dash_ready_title, count, count))
            val last = model.preferences.lastOptimizedAtMs
            if (last != null) {
                val days = remember(last) { calendarDaysBetween(last, System.currentTimeMillis()) }
                PhaseBody(
                    when (days) {
                        0 -> stringResource(R.string.dash_last_today)
                        1 -> stringResource(R.string.dash_last_yesterday)
                        else -> pluralStringResource(R.plurals.dash_last_days, days, days)
                    }
                )
            } else {
                Spacer(Modifier.height(14.dp))
            }
            AnalysisTiles(analysis)
        }

        DashboardPhase.ALL_OPTIMIZED -> {
            PhaseTitle(stringResource(R.string.dash_all_done_title))
            PhaseBody(stringResource(R.string.dash_all_done_body))
            if (analysis.hasScanned) AnalysisTiles(analysis)
        }

        DashboardPhase.ANALYZING -> {
            val total = analysis.totalAppsToScan
            PhaseTitle(stringResource(R.string.dash_analyzing_title))
            PhaseBody(
                if (total > 0) {
                    pluralStringResource(R.plurals.dash_count_of_apps, total, analysis.totalAppsScanned, total)
                } else {
                    stringResource(R.string.dash_analyzing_preparing)
                }
            )
            WavyProgress(analysis.progress)
        }

        else -> {
            PhaseTitle(stringResource(R.string.dash_unchecked_title))
            PhaseBody(stringResource(R.string.dash_unchecked_body))
        }
    }
}

@Composable
private fun AnalysisTiles(analysis: OptimizationAnalysis) {
    TileRow(
        listOf(
            Tile(analysis.appsNeedingOptimization.toString(), stringResource(R.string.dash_tile_to_do)),
            Tile(analysis.appsAlreadyOptimized.toString(), stringResource(R.string.dash_tile_optimized)),
            Tile(analysis.appsWithNoProfile.toString(), stringResource(R.string.dash_tile_rarely_used))
        )
    )
}

/**
 * Buttons of the phases where nothing is running.
 *
 * @param phase One of the idle phases.
 * @param mode Compilation mode currently selected.
 * @param onModeSelected Called when the user picks another mode.
 * @param onLaunch Called to start a run; the argument forces already optimized apps too.
 * @param onAnalyze Called to check the apps again.
 * @param onStopAnalysis Called to cancel the check.
 */
@Composable
internal fun ColumnScope.IdleActions(
    phase: DashboardPhase,
    mode: AppOptimizationType,
    onModeSelected: (AppOptimizationType) -> Unit,
    onLaunch: (forced: Boolean) -> Unit,
    onAnalyze: () -> Unit,
    onStopAnalysis: () -> Unit
) {
    when (phase) {
        DashboardPhase.READY -> {
            ModeSelector(mode, onModeSelected)
            PrimaryButton(stringResource(R.string.dash_launch), { onLaunch(false) })
        }

        DashboardPhase.ALL_OPTIMIZED -> {
            SecondaryButton(stringResource(R.string.dash_reoptimize_all), { onLaunch(true) })
            QuietButton(stringResource(R.string.dash_check_again), onAnalyze)
        }

        DashboardPhase.ANALYZING -> SecondaryButton(stringResource(R.string.dash_cancel), onStopAnalysis)

        else -> {
            ModeSelector(mode, onModeSelected)
            PrimaryButton(stringResource(R.string.dash_check_apps), onAnalyze)
        }
    }
}

@Composable
private fun ModeSelector(mode: AppOptimizationType, onModeSelected: (AppOptimizationType) -> Unit) {
    val modes = listOf(AppOptimizationType.SPEED_PROFILE, AppOptimizationType.FULL_OPTIMIZATION)
    ModeToggle(
        options = listOf(stringResource(R.string.dash_mode_profile), stringResource(R.string.dash_mode_full)),
        selected = modes.indexOf(mode),
        onSelect = { onModeSelected(modes[it]) }
    )
    Text(
        stringResource(
            if (mode == AppOptimizationType.SPEED_PROFILE) R.string.dash_mode_profile_hint
            else R.string.dash_mode_full_hint
        ),
        Modifier.padding(top = 8.dp, bottom = 14.dp),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}
