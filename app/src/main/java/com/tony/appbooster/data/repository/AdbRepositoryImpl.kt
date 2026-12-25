package com.tony.appbooster.data.repository

import com.tony.appbooster.data.util.CompilationInfoResolver
import com.tony.appbooster.data.util.CoolingGate
import com.tony.appbooster.data.util.OptimizationLogger
import com.tony.appbooster.data.util.PackageListQueryService
import com.tony.appbooster.domain.client.AdbShellDataSource
import com.tony.appbooster.domain.model.common.LogEntryType
import com.tony.appbooster.domain.model.common.LogMessageKey
import com.tony.appbooster.domain.model.common.OptimizationAnalysis
import com.tony.appbooster.domain.model.common.OptimizationProgress
import com.tony.appbooster.domain.model.common.OptimizationResult
import com.tony.appbooster.domain.model.common.Resource
import com.tony.appbooster.domain.model.common.ResourceError
import com.tony.appbooster.domain.model.settings.AppOptimizationType
import com.tony.appbooster.domain.repository.AdbConnectionState
import com.tony.appbooster.domain.repository.AdbRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject

/**
 * Shizuku-based [AdbRepository] implementation that orchestrates
 * privileged shell operations for app optimisation.
 *
 * This class is a **thin orchestrator**: heavy responsibilities are
 * delegated to single-purpose helpers:
 * - [OptimizationLogger] — log state management.
 * - [PackageListQueryService] — `pm list packages` queries and parsing.
 * - [CompilationInfoResolver] — per-package compilation status resolution.
 *
 * @property shellDataSource Data source that executes shell commands via Shizuku.
 * @property logger Shared structured logger for diagnostic output.
 * @property packageQuery Service for querying installed packages.
 * @property compilationResolver Service for resolving per-package compilation status.
 * @property coolingGate Pauses the run between two apps while the phone is hot.
 * @constructor Creates the repository with all required collaborators.
 */
class AdbRepositoryImpl @Inject constructor(
    private val shellDataSource: AdbShellDataSource,
    private val logger: OptimizationLogger,
    private val packageQuery: PackageListQueryService,
    private val compilationResolver: CompilationInfoResolver,
    private val coolingGate: CoolingGate
) : AdbRepository {

    private val _connectionState =
        MutableStateFlow<AdbConnectionState>(AdbConnectionState.Disconnected)
    override val connectionState = _connectionState.asStateFlow()

    override val commandOutput get() = logger.commandOutput
    override val logEntries get() = logger.logEntries

    private val _optimizationProgress = MutableStateFlow(OptimizationProgress())
    override val optimizationProgress = _optimizationProgress.asStateFlow()

    private val _optimizationAnalysis = MutableStateFlow(OptimizationAnalysis())
    override val optimizationAnalysis = _optimizationAnalysis.asStateFlow()

    private val optimizationCancelRequested = AtomicBoolean(false)
    private val analysisCancelRequested = AtomicBoolean(false)

    /** Packages covered by the current analysis; a different installed set invalidates it. */
    private var analyzedPackages: Set<String> = emptySet()

    // ─────────────────────────────────────────────────────────────────────────────
    // Connection
    // ─────────────────────────────────────────────────────────────────────────────

    /**
     * Ensures Shizuku is ready and validates shell access with a health check.
     *
     * @return [Resource.Success] when ready, or [Resource.Error] with details.
     */
    override suspend fun ensureConnected(): Resource<Unit> = runCatching {
        _connectionState.value = AdbConnectionState.Connecting
        logger.addLog("Validating Shizuku shell access...")

        val command = "echo connected"
        logger.addLog("> $command")

        val health = shellDataSource.executeCommandDetailed(command).getOrThrow()
        val healthOutput = health.stdout.trim()
        check(health.isSuccess && healthOutput == "connected") {
            health.stderr.ifBlank { "Shizuku shell did not respond (exit ${health.exitCode})." }
        }

        logger.addLog("Shell response: $healthOutput")
        _connectionState.value = AdbConnectionState.Connected
        logger.addLog("Shizuku shell session ready.")
    }.fold(
        onSuccess = { Resource.Success(Unit) },
        onFailure = { throwable ->
            if (throwable is CancellationException) {
                _connectionState.value = AdbConnectionState.Disconnected
                throw throwable
            }
            _connectionState.value = AdbConnectionState.Error(
                message = throwable.message ?: "Failed to validate Shizuku connection."
            )
            logger.addLog("Error: ${throwable.message}")
            logger.addLogEntry(LogEntryType.ERROR, "Shizuku", detail = throwable.message)
            Resource.Error(
                ResourceError.LogicError(
                    errorMessage = throwable.message
                        ?: "Shizuku is not ready. Please ensure Shizuku is installed, running, and permission is granted."
                )
            )
        }
    )

    // ─────────────────────────────────────────────────────────────────────────────
    // Cancellation
    // ─────────────────────────────────────────────────────────────────────────────

    /**
     * Requests cancellation of the ongoing optimisation process, if any.
     *
     * Sets a flag that is checked between package compilation commands.
     * The current step will complete before the process is marked as cancelled.
     *
     * @return [Resource.Success] if cancellation is successfully requested,
     *         or [Resource.Error] with details if the request fails.
     */
    override suspend fun cancelOptimization(): Resource<Unit> = runCatching {
        if (!_optimizationProgress.value.isRunning) {
            logger.addLog("No optimization is currently running.")
            return@runCatching
        }

        optimizationCancelRequested.set(true)
        _optimizationProgress.update { it.ended(OptimizationResult.Canceled) }
        logger.addLog("⏹ Cancelling optimization...")
        logger.addLogEntry(LogEntryType.CANCELLED, messageKey = LogMessageKey.OPTIMIZATION_CANCELLED)
    }.fold(
        onSuccess = { Resource.Success(Unit) },
        onFailure = { Resource.Error(ResourceError.LogicError(it.message)) }
    )

    override fun reportOptimizationNotStarted(message: String?) {
        logger.addLogEntry(LogEntryType.ERROR, messageKey = LogMessageKey.OPTIMIZATION_FAILED, detail = message)
        _optimizationProgress.value = OptimizationProgress(
            runId = System.currentTimeMillis(),
            result = OptimizationResult.Failed(message)
        )
    }

    /**
     * Requests cancellation of the ongoing analysis scan, if any.
     *
     * @return [Resource.Success] if cancellation is successfully requested,
     *         or [Resource.Error] with details if the request fails.
     */
    override suspend fun cancelAnalysis(): Resource<Unit> = runCatching {
        if (!_optimizationAnalysis.value.isScanning) {
            logger.addLog("No analysis is currently running.")
            return@runCatching
        }

        _optimizationAnalysis.value = _optimizationAnalysis.value.copy(
            isScanning = false,
            currentPackage = ""
        )

        analysisCancelRequested.set(true)
        logger.addLog("⏹ Cancelling analysis...")
        logger.addLogEntry(LogEntryType.CANCELLED, messageKey = LogMessageKey.ANALYSIS_CANCELLED)
    }.fold(
        onSuccess = { Resource.Success(Unit) },
        onFailure = { Resource.Error(ResourceError.LogicError(it.message)) }
    )

    // ─────────────────────────────────────────────────────────────────────────────
    // Optimisation
    // ─────────────────────────────────────────────────────────────────────────────

    /**
     * Runs the full optimisation routine: analyses which packages need
     * compilation, then compiles them one-by-one using the requested mode.
     *
     * @param mode Optimisation strategy that maps to the compile mode.
     * @return [Resource.Success] when the flow completes,
     *         or [Resource.Error] describing the failure.
     */
    override suspend fun executeOptimizationCommand(
        mode: AppOptimizationType,
        forceOptimize: Boolean
    ): Resource<Unit> {
        val compileMode = mode.value
        return runCatching {
            resetForNewRun()
            val forceLabel = if (forceOptimize) " (Force)" else ""
            logger.addLogEntry(LogEntryType.START, messageKey = LogMessageKey.STARTING_OPTIMIZATION,
                detail = "Mode: $compileMode$forceLabel")

            val allPackages = compilationResolver.withoutCodelessPackages(packageQuery.queryInstalledPackages())
            logger.addLog("Found ${allPackages.size} installed packages.")

            val packagesToOptimize: List<String>
            val skippedCount: Int

            if (forceOptimize) {
                // Force mode: compile every package, skip nothing
                packagesToOptimize = allPackages
                skippedCount = 0
                logger.addLog("Force mode enabled — all ${allPackages.size} packages will be compiled.")
                logger.addLogEntry(LogEntryType.INFO, messageKey = LogMessageKey.FORCE_MODE,
                    detail = "${allPackages.size} apps")
            } else {
                val (resolved, skipped) = resolvePackagesToOptimize(mode, allPackages)
                packagesToOptimize = resolved
                skippedCount = skipped
            }

            if (packagesToOptimize.isEmpty()) {
                handleAllAlreadyOptimized(skippedCount)
                return@runCatching
            }

            val total = packagesToOptimize.size

            _optimizationProgress.value = OptimizationProgress(
                runId = _optimizationProgress.value.runId,
                isRunning = true,
                totalCount = total,
                skippedCount = skippedCount,
                progress = 0f
            )

            logOptimizationStart(total, skippedCount, compileMode)

            val failedPackages = compilePackages(packagesToOptimize, compileMode, total)

            // Guard: never overwrite a cancellation with "Completed"
            if (wasCancelled()) return@runCatching

            check(failedPackages.size < total) { "No app could be compiled. See the log for details." }
            analyzedPackages = allPackages.toSet()
            finaliseCompletion(allPackages.size, total - failedPackages.size, skippedCount, failedPackages, mode)
        }.fold(
            onSuccess = { Resource.Success(Unit) },
            onFailure = { throwable ->
                // The worker handles its own cancellation and marks the run as cancelled.
                if (throwable is CancellationException) throw throwable
                logger.addLog("Optimization failed: ${throwable.message}")
                logger.addLogEntry(LogEntryType.ERROR, messageKey = LogMessageKey.OPTIMIZATION_FAILED, detail = throwable.message)
                _optimizationProgress.update {
                    if (it.result is OptimizationResult.Canceled) it
                    else it.ended(OptimizationResult.Failed(throwable.message))
                }
                Resource.Error(
                    ResourceError.LogicError(
                        errorMessage = "Optimization failed: ${throwable.message}",
                        errorCode = "ADB_OPTIMIZATION_FAILED"
                    )
                )
            }
        )
    }

    // ─────────────────────────────────────────────────────────────────────────────
    // Analysis
    // ─────────────────────────────────────────────────────────────────────────────

    /**
     * Analyses all installed apps to determine which need optimisation.
     *
     * This is a lightweight scan that checks compilation status without
     * actually performing optimisation. Results are exposed via
     * [optimizationAnalysis].
     *
     * @param mode The optimisation mode to analyse against.
     * @return [Resource] with [OptimizationAnalysis] results.
     */
    override suspend fun analyzeOptimizationStatus(
        mode: AppOptimizationType
    ): Resource<OptimizationAnalysis> = runCatching {
        analysisCancelRequested.set(false)
        logger.clearLogEntries()
        compilationResolver.resetCaches()

        // Start clean: a cancelled scan must not mix partial counts with an older result.
        _optimizationAnalysis.value = OptimizationAnalysis(isScanning = true, mode = mode)
        logger.addLogEntry(LogEntryType.START, messageKey = LogMessageKey.STARTING_ANALYSIS)

        val allPackages = compilationResolver.withoutCodelessPackages(packageQuery.queryInstalledPackages())

        logger.addLogEntry(LogEntryType.ANALYZING, messageKey = LogMessageKey.FOUND_APPS,
            detail = "${allPackages.size} apps")

        performAnalysisScan(allPackages, mode)
    }.fold(
        onSuccess = { Resource.Success(it) },
        onFailure = { throwable ->
            if (throwable is CancellationException && !currentCoroutineContext().isActive) {
                cancelAnalysis()
                throw throwable
            }
            _optimizationAnalysis.value = _optimizationAnalysis.value.copy(isScanning = false)
            logger.addLogEntry(LogEntryType.ERROR, messageKey = LogMessageKey.ANALYSIS_FAILED, detail = throwable.message)
            Resource.Error(
                ResourceError.LogicError(
                    errorMessage = "Analysis failed: ${throwable.message}",
                    errorCode = "ADB_ANALYSIS_FAILED"
                )
            )
        }
    )

    // ─────────────────────────────────────────────────────────────────────────────
    // Dismissal
    // ─────────────────────────────────────────────────────────────────────────────

    /**
     * Clears the last optimisation result, resetting progress and statistics.
     *
     * @return Always returns [Resource.Success] since this operation cannot fail.
     */
    override suspend fun clearOptimizationResult(): Resource<Unit> = runCatching {
        if (_optimizationProgress.value.isRunning) return@runCatching

        _optimizationProgress.value = OptimizationProgress()
    }.fold(
        onSuccess = { Resource.Success(Unit) },
        onFailure = { Resource.Error(ResourceError.LogicError(it.message)) }
    )

    // ═══════════════════════════════════════════════════════════════════════════════
    // Private helpers
    // ═══════════════════════════════════════════════════════════════════════════════

    /** Resets cancellation flags, log entries, and per-run caches. */
    private fun resetForNewRun() {
        optimizationCancelRequested.set(false)
        _optimizationProgress.value = OptimizationProgress(runId = System.currentTimeMillis())
        logger.clearLogEntries()
        compilationResolver.resetCaches()
    }

    /**
     * Determines which packages need optimisation, reusing a cached analysis
     * when valid or performing a fresh one.
     *
     * @return Pair of (packages needing optimisation, count of skipped apps).
     */
    private suspend fun resolvePackagesToOptimize(
        mode: AppOptimizationType,
        allPackages: List<String>
    ): Pair<List<String>, Int> {
        val existing = _optimizationAnalysis.value
        val analysisIsValid = existing.lastScanTimeMs != null &&
            existing.totalAppsScanned > 0 &&
            existing.mode == mode &&
            analyzedPackages == allPackages.toSet()

        if (analysisIsValid) {
            logger.addLog("Using existing analysis from this session")
            logger.addLogEntry(LogEntryType.INFO, messageKey = LogMessageKey.USING_CACHED_ANALYSIS,
                detail = "${existing.appsNeedingOptimization} apps")
            return existing.packagesNeedingOptimization to
                (existing.appsAlreadyOptimized + existing.appsWithNoProfile)
        }

        logger.addLog("Analyzing optimization status...")
        logger.addLogEntry(LogEntryType.ANALYZING, messageKey = LogMessageKey.ANALYZING_APPS,
            detail = "${allPackages.size} apps")

        return when (val result = analyzeOptimizationStatus(mode)) {
            is Resource.Success -> {
                val data = result.data
                data.packagesNeedingOptimization to
                    (data.appsAlreadyOptimized + data.appsWithNoProfile)
            }
            is Resource.Error -> {
                val message = when (val err = result.data) {
                    is ResourceError.LogicError -> err.errorMessage
                    is ResourceError.NetworkError -> err.errorMessage
                    is ResourceError.DatabaseError -> err.message
                    is ResourceError.SSLError -> "SSL error"
                    is ResourceError.UnknownError -> null
                }
                throw IllegalStateException(message ?: "Analysis failed")
            }
        }
    }

    /** Handles the case where every package is already optimised. */
    private fun handleAllAlreadyOptimized(skippedCount: Int) {
        logger.addLog("✓ All apps are already optimized ($skippedCount apps skipped).")
        logger.addLog("No optimization needed at this time.")
        logger.addLogEntry(LogEntryType.COMPLETE, messageKey = LogMessageKey.ALL_APPS_OPTIMIZED,
            detail = "$skippedCount apps")

        _optimizationProgress.value = OptimizationProgress(
            runId = _optimizationProgress.value.runId,
            result = OptimizationResult.Completed,
            skippedCount = skippedCount,
            progress = 1f
        )
    }

    /** Emits initial log messages for the compilation loop. */
    private fun logOptimizationStart(total: Int, skippedCount: Int, compileMode: String) {
        logger.addLog("Optimizing $total apps ($skippedCount already optimized, skipped).")
        logger.addLog("(Excluding ${PackageListQueryService.SELF_PACKAGE_NAME} to prevent self-crash)")
        logger.addLog("Starting compilation (Mode: $compileMode)...")
        logger.addLogEntry(LogEntryType.INFO, messageKey = LogMessageKey.MODE_INFO,
            detail = "$compileMode — $total / $skippedCount")
    }

    /**
     * Iterates over [packages] and compiles each one, checking for
     * cancellation between iterations.
     *
     * @return Packages whose compilation failed.
     * @throws IllegalStateException when the shell service becomes unreachable.
     */
    private suspend fun compilePackages(
        packages: List<String>,
        compileMode: String,
        total: Int
    ): List<String> {
        val failedPackages = mutableListOf<String>()
        packages.forEachIndexed { index, packageName ->
            if (checkCancelled(index)) return failedPackages
            coolingGate.awaitCool(stopRequested = _optimizationProgress.map { !it.isRunning }) {
                logger.addLog("Phone is hot: waiting for it to cool down.")
                _optimizationProgress.update { if (it.isRunning) it.copy(isCoolingDown = true) else it }
            }
            if (checkCancelled(index)) return failedPackages

            _optimizationProgress.update { it.copy(currentAppPackage = packageName, isCoolingDown = false) }
            val startedAt = System.nanoTime()
            logger.addLogEntry(LogEntryType.OPTIMIZING, messageKey = LogMessageKey.OPTIMIZING_APP, packageName = packageName)

            val command = "cmd package compile -m $compileMode -f $packageName"
            logger.addLog("> $command")

            val shellResult = shellDataSource.executeCommandDetailed(command)
            shellResult.getOrNull()?.let { result ->
                check(result.exitCode >= 0) { result.stderr.ifBlank { "Shell unavailable" } }
            }
            shellResult.mapCatching { result ->
                // Some Android versions print "Failure" while still exiting with 0.
                check(result.isSuccess && !result.stdout.trim().startsWith("Failure")) {
                    result.stderr.ifBlank { result.stdout }.ifBlank { "Exit code ${result.exitCode}" }
                }
                result.stdout
            }.fold(
                onSuccess = { output ->
                    logger.addLog("Success: optimized $packageName")
                    logger.addLogEntry(LogEntryType.SUCCESS, messageKey = LogMessageKey.OPTIMIZED, packageName = packageName)
                    compilationResolver.markOptimized(packageName, compileMode)
                    removeFromAnalysis(packageName)
                    val trimmed = output.trim()
                    if (trimmed.isNotBlank() && !trimmed.equals("Success", ignoreCase = true)) {
                        logger.addLog(trimmed)
                    }
                },
                onFailure = { throwable ->
                    failedPackages.add(packageName)
                    logger.addLog("Failure: $packageName - ${throwable.message}")
                    logger.addLogEntry(LogEntryType.ERROR, messageKey = LogMessageKey.OPTIMIZATION_FAILED_APP,
                        packageName = packageName, detail = throwable.message)
                }
            )

            if (checkCancelled(index + 1)) return failedPackages

            val newCount = index + 1
            val elapsedMs = (System.nanoTime() - startedAt) / 1_000_000
            _optimizationProgress.update {
                it.copy(
                    processedCount = newCount,
                    failedCount = failedPackages.size,
                    activeDurationMs = it.activeDurationMs + elapsedMs,
                    progress = newCount.toFloat() / total.toFloat()
                )
            }
        }
        return failedPackages
    }

    /** Keeps the analysis in step with the run, so a stopped run can continue where it left off. */
    private fun removeFromAnalysis(packageName: String) = _optimizationAnalysis.update { analysis ->
        if (packageName !in analysis.packagesNeedingOptimization) return@update analysis
        val remaining = analysis.packagesNeedingOptimization - packageName
        analysis.copy(
            packagesNeedingOptimization = remaining,
            appsNeedingOptimization = remaining.size,
            appsAlreadyOptimized = analysis.appsAlreadyOptimized + 1
        )
    }

    private fun OptimizationProgress.ended(result: OptimizationResult) =
        copy(isRunning = false, isCoolingDown = false, result = result, currentAppPackage = "")

    /** Returns true (and updates state) if cancellation was requested. */
    private fun checkCancelled(completedCount: Int): Boolean {
        if (!optimizationCancelRequested.get() &&
            _optimizationProgress.value.result !is OptimizationResult.Canceled
        ) return false

        logger.addLog("⏹ Optimization cancelled.")
        logger.addLogEntry(LogEntryType.CANCELLED, messageKey = LogMessageKey.OPTIMIZATION_CANCELLED,
            detail = "$completedCount apps")
        _optimizationProgress.update { it.ended(OptimizationResult.Canceled) }
        return true
    }

    /** Quick check combining both cancellation signals. */
    private fun wasCancelled(): Boolean =
        optimizationCancelRequested.get() ||
            _optimizationProgress.value.result is OptimizationResult.Canceled

    /** Updates analysis and progress state after a successful run. */
    private fun finaliseCompletion(
        totalInstalled: Int,
        optimisedCount: Int,
        skippedCount: Int,
        failedPackages: List<String>,
        mode: AppOptimizationType
    ) {
        logger.addLog("✓ Optimization complete! $optimisedCount apps optimized.")
        logger.addLogEntry(LogEntryType.COMPLETE, messageKey = LogMessageKey.OPTIMIZATION_COMPLETE,
            detail = "$optimisedCount apps")

        // Skipped apps include the rarely used ones; a forced run skips none.
        val noProfile = _optimizationAnalysis.value.appsWithNoProfile.coerceAtMost(skippedCount)
        _optimizationAnalysis.value = OptimizationAnalysis(
            totalAppsScanned = totalInstalled,
            // freshly compiled this run + apps that were already optimal (skipped)
            appsNeedingOptimization = failedPackages.size,
            packagesNeedingOptimization = failedPackages,
            appsAlreadyOptimized = optimisedCount + skippedCount - noProfile,
            appsWithNoProfile = noProfile,
            isScanning = false,
            lastScanTimeMs = System.currentTimeMillis(),
            mode = mode
        )

        _optimizationProgress.update {
            // A stop requested at the very last moment still counts as a stop.
            if (it.result is OptimizationResult.Canceled) it
            else it.ended(OptimizationResult.Completed).copy(progress = 1f)
        }
    }

    /**
     * Scans all [packages] to build a full [OptimizationAnalysis].
     *
     * @param packages All installed package names.
     * @param mode The optimisation mode to analyse against.
     * @return Completed [OptimizationAnalysis].
     */
    private suspend fun performAnalysisScan(
        packages: List<String>,
        mode: AppOptimizationType
    ): OptimizationAnalysis {
        val compileMode = mode.value
        var needsOptimization = 0
        var alreadyOptimized = 0
        var noProfile = 0
        val totalApps = packages.size
        val packagesNeedingList = mutableListOf<String>()

        _optimizationAnalysis.value = _optimizationAnalysis.value.copy(
            totalAppsToScan = totalApps,
            totalAppsScanned = 0,
            currentPackage = ""
        )

        for ((index, packageName) in packages.withIndex()) {
            if (analysisCancelRequested.get()) {
                throw java.util.concurrent.CancellationException("Analysis cancelled by user")
            }

            _optimizationAnalysis.value = _optimizationAnalysis.value.copy(
                currentPackage = packageName,
                totalAppsScanned = index
            )

            val info = compilationResolver.queryPackageCompilationInfo(packageName, compileMode)

            if (info.needsOptimization) {
                needsOptimization++
                packagesNeedingList.add(packageName)
                logger.addLogEntry(LogEntryType.INFO, messageKey = LogMessageKey.NEEDS_OPTIMIZATION,
                    packageName = packageName,
                    detail = info.compilerFilter?.let { "Current: $it" })
            } else {
                classifySkippedPackage(info).let { (logType, key, filterDetail) ->
                    when (logType) {
                        LogEntryType.NO_PROFILE -> noProfile++
                        else -> alreadyOptimized++
                    }
                    logger.addLogEntry(logType, messageKey = key, packageName = packageName, detail = filterDetail)
                }
            }

            _optimizationAnalysis.value = _optimizationAnalysis.value.copy(
                totalAppsScanned = index + 1,
                appsNeedingOptimization = needsOptimization,
                appsAlreadyOptimized = alreadyOptimized,
                appsWithNoProfile = noProfile
            )
        }

        val result = OptimizationAnalysis(
            totalAppsScanned = totalApps,
            totalAppsToScan = totalApps,
            appsNeedingOptimization = needsOptimization,
            appsAlreadyOptimized = alreadyOptimized,
            appsWithNoProfile = noProfile,
            packagesNeedingOptimization = packagesNeedingList,
            isScanning = false,
            currentPackage = "",
            lastScanTimeMs = System.currentTimeMillis(),
            mode = mode
        )
        _optimizationAnalysis.value = result
        analyzedPackages = packages.toSet()

        val noProfileSuffix = if (noProfile > 0) ", $noProfile no profile" else ""
        logger.addLogEntry(LogEntryType.COMPLETE, messageKey = LogMessageKey.ANALYSIS_COMPLETE,
            detail = "$needsOptimization / $alreadyOptimized$noProfileSuffix")

        return result
    }

    /**
     * Resolves a log type, message key, and optional filter detail for a skipped package.
     *
     * @param info Compilation info for the skipped package.
     * @return Triple of (log entry type, message key, optional filter detail).
     */
    private fun classifySkippedPackage(
        info: com.tony.appbooster.domain.model.common.AppCompilationInfo
    ): Triple<LogEntryType, LogMessageKey, String?> = when (val skip = info.skipReason) {
        is com.tony.appbooster.domain.model.common.AppCompilationInfo.SkipReason.RecentlyOptimized ->
            Triple(LogEntryType.SUCCESS, LogMessageKey.OPTIMIZED, skip.filter)
        is com.tony.appbooster.domain.model.common.AppCompilationInfo.SkipReason.AlreadyOptimal ->
            Triple(LogEntryType.SUCCESS, LogMessageKey.OPTIMAL, skip.filter)
        is com.tony.appbooster.domain.model.common.AppCompilationInfo.SkipReason.NoProfile ->
            Triple(LogEntryType.NO_PROFILE, LogMessageKey.NO_PROFILE_NEVER_USED, null)
        else ->
            Triple(LogEntryType.SUCCESS, LogMessageKey.ALREADY_OPTIMIZED, null)
    }
}
