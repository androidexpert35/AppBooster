package com.tony.appbooster.presentation.worker

import android.app.ActivityManager
import android.content.Context
import com.tony.appbooster.R
import com.tony.appbooster.domain.model.common.OptimizationResult
import com.tony.appbooster.domain.repository.SettingsRepository
import com.tony.appbooster.presentation.tools.appLabel
import kotlinx.coroutines.flow.first
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.tony.appbooster.domain.model.common.Resource
import com.tony.appbooster.domain.model.settings.AppOptimizationType
import com.tony.appbooster.domain.repository.AdbRepository
import com.tony.appbooster.domain.usecase.adb.EnsureAdbConnectedUseCase
import com.tony.appbooster.domain.usecase.optimization.OptimizeAppUseCase
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.launch

/**
 * Foreground [CoroutineWorker] that runs the app optimization workflow.
 *
 * Business purpose:
 * - Keeps optimization running even when the app is backgrounded.
 * - Shows a persistent notification with the currently optimized package.
 * - Exposes a Stop action that cancels this Worker. Cancellation also requests repository-side
 *   cancellation so the UI reflects the stop immediately when opened.
 *
 * The Worker reuses the singleton [AdbRepository] instance; since the UI subscribes to its
 * progress/log flows, state stays in sync across app/worker.
 *
 * @property repository Repository coordinating shell connection and optimization progress.
 * @constructor Creates the worker with injected dependencies.
 */
@HiltWorker
class OptimizationWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val repository: AdbRepository,
    private val ensureAdbConnectedUseCase: EnsureAdbConnectedUseCase,
    private val optimizeAppUseCase: OptimizeAppUseCase,
    private val settingsRepository: SettingsRepository
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result = coroutineScope {
        val optimizationModeRaw = inputData.getString(KEY_OPTIMIZATION_MODE)
            ?: return@coroutineScope Result.failure()

        val mode = parseOptimizationMode(optimizationModeRaw) ?: return@coroutineScope Result.failure()
        val forceOptimize = inputData.getBoolean(KEY_FORCE_OPTIMIZE, false)

        WorkForegroundNotificationHelper.ensureChannel(applicationContext)

        // Start foreground immediately.
        setForeground(
            WorkForegroundNotificationHelper.createForegroundInfo(
                context = applicationContext,
                workId = id.toString(),
                currentLabel = null,
                progressPercent = null,
                progressCurrent = null,
                progressTotal = null
            )
        )

        // Update notification whenever the current package/progress changes.
        val notificationJob: Job = launch {
            repository.optimizationProgress
                .distinctUntilChangedBy { progress ->
                    // Avoid spam updates; update when either current app or computed percent changes.
                    "${progress.currentAppPackage}|${(progress.progress * 100f).toInt()}|${progress.processedCount}|${progress.totalCount}|${progress.isCoolingDown}"
                }
                .collect { progress ->
                    val percent = (progress.progress * 100f).toInt().coerceIn(0, 100)
                    setForeground(
                        WorkForegroundNotificationHelper.createForegroundInfo(
                            context = applicationContext,
                            workId = id.toString(),
                            currentLabel = when {
                                progress.isCoolingDown -> applicationContext.getString(R.string.notification_cooling_down)
                                progress.currentAppPackage.isBlank() -> null
                                else -> applicationContext.appLabel(progress.currentAppPackage)
                            },
                            progressPercent = if (progress.totalCount > 0) percent else null,
                            progressCurrent = progress.processedCount,
                            progressTotal = progress.totalCount
                        )
                    )
                }
        }

        try {
            when (ensureAdbConnectedUseCase()) {
                is Resource.Success -> Unit
                is Resource.Error -> {
                    if (!isStopped) repository.reportOptimizationNotStarted("Shizuku is not responding.")
                    return@coroutineScope Result.failure()
                }
            }

            if (isStopped) {
                repository.cancelOptimization()
                return@coroutineScope Result.success()
            }

            when (optimizeAppUseCase(mode, forceOptimize)) {
                is Resource.Success -> {
                    onRunFinished()
                    Result.success()
                }
                is Resource.Error -> Result.failure()
            }
        } catch (_: CancellationException) {
            // WorkManager cancellation (e.g., notification stop) lands here.
            repository.cancelOptimization()
            Result.success()
        } finally {
            notificationJob.cancel()
        }
    }

    /** Stores the date of a completed run and, when the app is not on screen, tells the user. */
    private suspend fun onRunFinished() {
        val progress = repository.optimizationProgress.value
        if (progress.result !is OptimizationResult.Completed || progress.totalCount == 0) return

        settingsRepository.setLastOptimizedAt(System.currentTimeMillis())

        val process = ActivityManager.RunningAppProcessInfo().also(ActivityManager::getMyMemoryState)
        val onScreen = process.importance == ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND
        if (!onScreen && settingsRepository.observePreferences().first().notifyWhenDone) {
            WorkForegroundNotificationHelper.notifyDone(
                applicationContext, progress.processedCount - progress.failedCount
            )
        }
    }

    private fun parseOptimizationMode(value: String): AppOptimizationType? {
        return when (value) {
            AppOptimizationType.SPEED_PROFILE.value -> AppOptimizationType.SPEED_PROFILE
            AppOptimizationType.FULL_OPTIMIZATION.value -> AppOptimizationType.FULL_OPTIMIZATION
            else -> null
        }
    }

    companion object {
        const val KEY_OPTIMIZATION_MODE = "optimization_mode"
        const val KEY_FORCE_OPTIMIZE = "force_optimize"

        /**
         * Enqueues a unique optimization worker.
         *
         * @param context Context used to enqueue work.
         * @param mode Optimization mode to run.
         * @param forceOptimize When true, compiles every package regardless
         *        of current compilation status.
         */
        fun enqueue(context: Context, mode: AppOptimizationType, forceOptimize: Boolean = false) {
            val request = androidx.work.OneTimeWorkRequestBuilder<OptimizationWorker>()
                .setInputData(
                    androidx.work.workDataOf(
                        KEY_OPTIMIZATION_MODE to mode.value,
                        KEY_FORCE_OPTIMIZE to forceOptimize
                    )
                )
                .addTag(TAG)
                .build()

            WorkManager.getInstance(context)
                .enqueueUniqueWork(UNIQUE_WORK_NAME, androidx.work.ExistingWorkPolicy.REPLACE, request)
        }

        /**
         * Cancels the currently running optimization worker, if any.
         *
         * @param context Context used to cancel work.
         */
        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_WORK_NAME)
        }

        private const val UNIQUE_WORK_NAME = "optimization_work"
        const val TAG = "optimization"
    }
}
