package com.tony.appbooster.presentation.screen.dashboard.components

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.tony.appbooster.R
import com.tony.appbooster.domain.model.common.OptimizationProgress
import com.tony.appbooster.presentation.screen.dashboard.DashboardPhase
import com.tony.appbooster.presentation.ui.components.PrimaryButton
import com.tony.appbooster.presentation.ui.components.QuietButton
import com.tony.appbooster.presentation.ui.components.Tile
import com.tony.appbooster.presentation.ui.components.TileRow
import kotlin.math.roundToInt

private const val MS_PER_MINUTE = 60_000f

/**
 * Outcome of the last run.
 *
 * @param phase [DashboardPhase.COMPLETED], [DashboardPhase.STOPPED] or [DashboardPhase.FAILED].
 * @param progress Counters of the finished run.
 * @param appsLeft Apps still to optimize according to the analysis.
 */
@Composable
internal fun ResultContent(phase: DashboardPhase, progress: OptimizationProgress, appsLeft: Int) {
    val total = progress.totalCount
    val processed = progress.processedCount
    val failed = progress.failedCount
    val optimized = (processed - failed).coerceAtLeast(0)

    PhaseTitle(
        when (phase) {
            DashboardPhase.STOPPED ->
                pluralStringResource(R.plurals.dash_stopped_title, total, processed, total)

            DashboardPhase.FAILED -> stringResource(R.string.dash_failed_title)

            else -> if (failed == 0) {
                pluralStringResource(R.plurals.dash_done_title, total, total)
            } else {
                pluralStringResource(R.plurals.dash_done_partial_title, total, optimized, total)
            }
        }
    )
    PhaseBody(
        when (phase) {
            DashboardPhase.STOPPED -> stringResource(
                if (appsLeft > 0) R.string.dash_stopped_body else R.string.dash_stopped_body_nothing_left
            )
            // The technical reason is in English and goes to the activity log.
            DashboardPhase.FAILED -> stringResource(R.string.dash_failed_body)
            else -> pluralStringResource(R.plurals.dash_done_body, optimized)
        }
    )
    if (failed > 0) {
        Text(
            pluralStringResource(R.plurals.dash_failed_apps, failed, failed),
            Modifier.padding(bottom = 14.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error
        )
    }
    // A run that failed before the first app has no numbers worth showing.
    if (phase != DashboardPhase.FAILED || processed > 0) {
        val minutes = (progress.activeDurationMs / MS_PER_MINUTE).roundToInt().coerceAtLeast(1)
        TileRow(
            listOf(
                Tile(optimized.toString(), stringResource(R.string.dash_tile_optimized)),
                Tile(progress.skippedCount.toString(), stringResource(R.string.dash_tile_skipped)),
                Tile(stringResource(R.string.dash_minutes, minutes), stringResource(R.string.dash_tile_time))
            )
        )
    }
}

/**
 * Buttons under the outcome of a run.
 *
 * @param phase [DashboardPhase.COMPLETED], [DashboardPhase.STOPPED] or [DashboardPhase.FAILED].
 * @param appsLeft Apps still to optimize according to the analysis.
 * @param onDone Called to acknowledge the outcome.
 * @param onLaunch Called to start another run; the argument forces already optimized apps too.
 */
@Composable
internal fun ColumnScope.ResultActions(
    phase: DashboardPhase,
    appsLeft: Int,
    onDone: () -> Unit,
    onLaunch: (forced: Boolean) -> Unit
) {
    if (phase == DashboardPhase.FAILED) {
        PrimaryButton(stringResource(R.string.dash_try_again), { onLaunch(false) })
        QuietButton(stringResource(R.string.dash_done), onDone)
        return
    }
    PrimaryButton(stringResource(R.string.dash_done), onDone)
    if (phase == DashboardPhase.COMPLETED) {
        QuietButton(stringResource(R.string.dash_reoptimize_all), { onLaunch(true) })
    } else if (appsLeft > 0) {
        QuietButton(stringResource(R.string.dash_continue), { onLaunch(false) })
    }
}
