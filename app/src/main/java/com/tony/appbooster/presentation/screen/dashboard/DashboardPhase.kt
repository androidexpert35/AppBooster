package com.tony.appbooster.presentation.screen.dashboard

import com.tony.appbooster.domain.model.common.OptimizationResult
import com.tony.appbooster.presentation.ui.components.RocketPhase
import com.tony.appbooster.presentation.viewmodel.main.MainUiModel
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * What the dashboard is showing.
 *
 * @property rocket What the rocket does in this phase.
 */
enum class DashboardPhase(val rocket: RocketPhase) {
    /** Nothing analyzed yet: the analysis failed or was cancelled. */
    NOT_ANALYZED(RocketPhase.READY),

    /** Apps are being checked. */
    ANALYZING(RocketPhase.READY),

    /** Analysis done, a run can be launched. */
    READY(RocketPhase.READY),

    /** Nothing left to do. */
    ALL_OPTIMIZED(RocketPhase.READY),

    /** A run is starting or compiling. */
    RUNNING(RocketPhase.FLYING),

    /** A run is paused because the phone is hot. */
    COOLING(RocketPhase.COOLING),

    /** Last run finished, not yet acknowledged. */
    COMPLETED(RocketPhase.ORBIT),

    /** Last run stopped by the user, not yet acknowledged. */
    STOPPED(RocketPhase.READY),

    /** Last run failed, not yet acknowledged. */
    FAILED(RocketPhase.READY)
}

/**
 * Picks the dashboard phase for this state.
 *
 * A run that is starting or going on wins over the previous result and over the analysis, so the
 * screen never goes back after Launch. A completed run that had nothing to do is not a result
 * worth showing: the analysis decides instead.
 *
 * @return The phase to draw.
 */
fun MainUiModel.toDashboardPhase(): DashboardPhase {
    val progress = optimizationProgress
    if (progress.isRunning) {
        return if (progress.isCoolingDown) DashboardPhase.COOLING else DashboardPhase.RUNNING
    }
    if (isStartingOptimization) return DashboardPhase.RUNNING

    var nothingWasToDo = false
    if (!isCurrentResultDismissed) {
        when (progress.result) {
            OptimizationResult.None -> Unit
            OptimizationResult.Canceled -> return DashboardPhase.STOPPED
            is OptimizationResult.Failed -> return DashboardPhase.FAILED
            OptimizationResult.Completed ->
                if (progress.totalCount > 0) return DashboardPhase.COMPLETED else nothingWasToDo = true
        }
    }

    val analysis = optimizationAnalysis
    return when {
        analysis.isScanning -> DashboardPhase.ANALYZING
        // Also when the only apps left are rarely used ones, which are skipped on purpose.
        analysis.hasScanned && analysis.appsNeedingOptimization == 0 -> DashboardPhase.ALL_OPTIMIZED
        nothingWasToDo && analysis.appsNeedingOptimization == 0 -> DashboardPhase.ALL_OPTIMIZED
        analysis.hasScanned -> DashboardPhase.READY
        else -> DashboardPhase.NOT_ANALYZED
    }
}

/**
 * Calendar days between two instants, as a person would count them ("yesterday" after midnight).
 *
 * @param thenMs Earlier instant in epoch milliseconds.
 * @param nowMs Current instant in epoch milliseconds.
 * @param zone Time zone that decides where days begin.
 * @return Number of days, never negative.
 */
fun calendarDaysBetween(thenMs: Long, nowMs: Long, zone: ZoneId = ZoneId.systemDefault()): Int {
    fun day(ms: Long) = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()
    return ChronoUnit.DAYS.between(day(thenMs), day(nowMs)).toInt().coerceAtLeast(0)
}
