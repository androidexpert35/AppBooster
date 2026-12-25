package com.tony.appbooster.domain.model.common

/**
 * Represents the current state of app optimization progress.
 *
 * Business purpose:
 * - Streams live progress for foreground UI and WorkManager notifications.
 * - Exposes a stable [runId] so presentation can associate one-time UI affordances
 *   (e.g., result banners) with a specific optimization run.
 * - Makes the final result explicit via [result] to avoid fragile string-based checks.
 *
 * @property runId Identifier of the current/most recent optimization run.
 * A value of `0L` indicates that no run has been started yet.
 * @property isRunning Whether optimization is currently in progress.
 * @property result Final result of the most recent run.
 * @property currentAppPackage The package name of the app currently being optimized.
 * @property progress Progress value from 0.0 to 1.0.
 * @property processedCount Number of apps already optimized.
 * @property skippedCount Number of apps skipped (already optimized recently).
 * @property totalCount Total number of apps to optimize.
 */
data class OptimizationProgress(
    val runId: Long = 0L,
    val isRunning: Boolean = false,
    val result: OptimizationResult = OptimizationResult.None,
    val currentAppPackage: String = "",
    val progress: Float = 0f,
    val processedCount: Int = 0,
    val skippedCount: Int = 0,
    val totalCount: Int = 0,
    /** Apps that could not be compiled in this run. */
    val failedCount: Int = 0,
    /** True while the run waits for the phone to cool down. */
    val isCoolingDown: Boolean = false,
    /** Time spent compiling, pauses excluded. */
    val activeDurationMs: Long = 0L
) {

    /** Expected compile time left, or null until enough apps are done to tell. */
    val estimatedRemainingMs: Long?
        get() = if (!isRunning || processedCount < MIN_APPS_FOR_ESTIMATE) null
        else activeDurationMs / processedCount * (totalCount - processedCount).coerceAtLeast(0)

    private companion object {
        const val MIN_APPS_FOR_ESTIMATE = 3
    }
}

/**
 * Describes the final outcome of an optimization run.
 */
sealed interface OptimizationResult {

    /**
     * No run has finished yet, or state was reset for a new run.
     */
    data object None : OptimizationResult

    /**
     * The optimization flow finished normally.
     */
    data object Completed : OptimizationResult

    /**
     * The optimization flow was stopped before completion.
     */
    data object Canceled : OptimizationResult

    /**
     * The run ended because of an error.
     *
     * @property message Technical reason, when known.
     */
    data class Failed(val message: String?) : OptimizationResult
}
