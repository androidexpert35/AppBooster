package com.tony.appbooster.presentation.viewmodel.main

import android.content.Context
import androidx.lifecycle.viewModelScope
import com.tony.appbooster.R
import com.tony.appbooster.domain.model.common.OptimizationResult
import com.tony.appbooster.domain.model.common.Resource
import com.tony.appbooster.domain.model.common.ResourceError
import com.tony.appbooster.domain.model.settings.AppOptimizationType
import com.tony.appbooster.domain.usecase.adb.ConnectAdbUseCase
import com.tony.appbooster.domain.usecase.adb.ObserveAdbConnectionStateUseCase
import com.tony.appbooster.domain.usecase.analysis.ObserveOptimizationAnalysisUseCase
import com.tony.appbooster.domain.usecase.analysis.StartAnalysisUseCase
import com.tony.appbooster.domain.usecase.analysis.StopAnalysisUseCase
import com.tony.appbooster.domain.usecase.optimization.DismissOptimizationResultUseCase
import com.tony.appbooster.domain.usecase.optimization.ObserveOptimizationLogEntriesUseCase
import com.tony.appbooster.domain.usecase.optimization.ObserveOptimizationProgressUseCase
import com.tony.appbooster.domain.usecase.optimization.StartOptimizationUseCase
import com.tony.appbooster.domain.usecase.optimization.StopOptimizationUseCase
import com.tony.appbooster.domain.usecase.settings.ObserveAppOptimizationTypeUseCase
import com.tony.appbooster.domain.usecase.settings.ObservePreferencesUseCase
import com.tony.appbooster.domain.usecase.settings.SetAppOptimizationTypeUseCase
import com.tony.appbooster.domain.usecase.settings.SetPreferenceUseCase
import com.tony.appbooster.domain.usecase.thermal.ObserveThermalLevelUseCase
import com.tony.appbooster.presentation.error.ResourceErrorUiMapper
import com.tony.appbooster.presentation.navigation.interfaces.NavigationManager
import com.tony.appbooster.presentation.viewmodel.base.BaseViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.runningFold
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject

/**
 * ViewModel responsible for orchestrating the ADB connection and optimization
 * flows and exposing them as a unified [MainUiModel] state for the setup screen.
 *
 * The business purpose is to coordinate wireless ADB discovery, connection,
 * analysis, and ART optimization while surfacing progress and errors to the UI.
 *
 * @param connectAdbUseCase Use case that discovers the wireless debug port and connects to ADB.
 * @param navigationManager Manager used to dispatch navigation commands from the ViewModel.
 * @return A ViewModel instance exposing a single `StateFlow<UIState<MainUiModel>>`.
 * @throws IllegalStateException If required dependencies are not provided by DI.
 */
@HiltViewModel
class MainViewModel @Inject constructor(
    private val connectAdbUseCase: ConnectAdbUseCase,
    private val stopOptimizationUseCase: StopOptimizationUseCase,
    private val stopAnalysisUseCase: StopAnalysisUseCase,
    private val observeAppOptimizationTypeUseCase: ObserveAppOptimizationTypeUseCase,
    private val observeAdbConnectionStateUseCase: ObserveAdbConnectionStateUseCase,
    private val observeOptimizationLogEntriesUseCase: ObserveOptimizationLogEntriesUseCase,
    private val observeOptimizationProgressUseCase: ObserveOptimizationProgressUseCase,
    private val observeOptimizationAnalysisUseCase: ObserveOptimizationAnalysisUseCase,
    private val startAnalysisUseCase: StartAnalysisUseCase,
    private val startOptimizationUseCase: StartOptimizationUseCase,
    private val dismissOptimizationResultUseCase: DismissOptimizationResultUseCase,
    private val setAppOptimizationTypeUseCase: SetAppOptimizationTypeUseCase,
    private val observePreferencesUseCase: ObservePreferencesUseCase,
    private val setPreferenceUseCase: SetPreferenceUseCase,
    private val observeThermalLevelUseCase: ObserveThermalLevelUseCase,
    @param:ApplicationContext private val appContext: Context,
    navigationManager: NavigationManager
) : BaseViewModel<MainUiModel, MainUiEvent, MainUiEffect>(navigationManager) {

    override val LOG_TAG: String = "MainViewModel"

    private val dismissedResultRunIds = MutableStateFlow<Set<Long>>(emptySet())

    /** True from the tap on start until the run is really under way, or has failed to start. */
    private val isStartingOptimization = MutableStateFlow(false)
    private var startJob: Job? = null
    private var startAttempt = 0

    init {
        observeRepository()
        analyzeWhenNeeded()
    }

    /**
     * Starts the wireless ADB setup flow by discovering the port and connecting
     * to the local ADB instance. The result is pushed through [launchUiStateUpdate],
     * updating the UI status and surfacing any domain errors.
     */
    fun startConnectionSequence() {
        launchUiStateUpdate(
            dataFetchBlock = { connectAdbUseCase() },
            processSuccess = { uiState.value.data ?: MainUiModel() }
        )
    }

    /**
     * Observes repository-backed dashboard state and maps it into one immutable
     * [MainUiModel] source of truth for the screen.
     *
     * This avoids split state where some fields are updated through ad-hoc `copy()` calls
     * while others come from flows, which previously caused mode/loading data to be
     * overwritten by unrelated emissions.
     */
    private fun observeRepository() {
        viewModelScope.launch(exceptionHandler) {
            val connectionStateFlow = observeAdbConnectionStateUseCase()
            val logEntriesFlow = observeOptimizationLogEntriesUseCase()
            val progressFlow = observeOptimizationProgressUseCase()
            val analysisFlow = observeOptimizationAnalysisUseCase()
            val optimizationModeFlow = observeAppOptimizationTypeUseCase()
                .runningFold(AppOptimizationType.SPEED_PROFILE) { currentMode, resource ->
                    when (resource) {
                        is Resource.Success -> resource.data
                        is Resource.Error -> currentMode
                    }
                }

            combine(
                combine(
                    connectionStateFlow,
                    logEntriesFlow,
                    progressFlow
                ) { connectionState, logEntries, progress ->
                    Triple(connectionState, logEntries, progress)
                },
                combine(
                    analysisFlow,
                    dismissedResultRunIds,
                    optimizationModeFlow,
                    isStartingOptimization
                ) { analysis, dismissedRunIds, optimizationMode, starting ->
                    DashboardMetaState(
                        analysis = analysis,
                        dismissedRunIds = dismissedRunIds,
                        optimizationMode = optimizationMode,
                        isStartingOptimization = starting
                    )
                },
                combine(observePreferencesUseCase(), observeThermalLevelUseCase(), ::Pair)
            ) { first, second, (preferences, thermalLevel) ->
                val (connectionState, logEntries, progress) = first
                MainUiModel(
                    connectionState = connectionState,
                    logEntries = logEntries,
                    optimizationProgress = progress,
                    optimizationAnalysis = second.analysis,
                    optimizationMode = second.optimizationMode,
                    isStartingOptimization = second.isStartingOptimization,
                    thermalLevel = thermalLevel,
                    preferences = preferences,
                    isCurrentResultDismissed = second.dismissedRunIds.contains(progress.runId)
                )
            }.collect { model ->
                updateUiData(model)
            }
        }
    }

    /**
     * Triggers a pre-optimization analysis scan to determine which apps need optimization.
     */
    fun triggerAnalysis() {
        val mode = uiState.value.data?.optimizationMode ?: return
        viewModelScope.launch(exceptionHandler) { analyze(mode) }
    }

    private suspend fun analyze(mode: AppOptimizationType) {
        when (val result = startAnalysisUseCase(mode)) {
            is Resource.Success -> Unit
            is Resource.Error -> showErrorSnackbar(result.data)
        }
    }

    /**
     * Scans when the dashboard opens and whenever the chosen mode has no analysis yet. Never while
     * a run is starting or under way: a mode changed meanwhile is analysed when the run ends.
     */
    private fun analyzeWhenNeeded() {
        viewModelScope.launch(exceptionHandler) {
            combine(
                observeAppOptimizationTypeUseCase().filterIsInstance<Resource.Success<AppOptimizationType>>(),
                observeOptimizationProgressUseCase().map { it.isRunning },
                isStartingOptimization
            ) { mode, running, starting -> mode.data.takeUnless { running || starting } }
                .distinctUntilChanged()
                .collectLatest { mode ->
                    if (mode == null) return@collectLatest
                    val analysis = observeOptimizationAnalysisUseCase().first()
                    val covered = analysis.mode == mode && (analysis.hasScanned || analysis.isScanning)
                    if (!covered) analyze(mode)
                }
        }
    }

    private fun showErrorSnackbar(error: ResourceError) {
        emitEffect(MainUiEffect.ShowSnackbar(ResourceErrorUiMapper.toUserMessage(appContext, error)))
    }

    override fun handleEvent(event: MainUiEvent) {
        when (event) {
            MainUiEvent.OnConnectClicked -> startConnectionSequence()
            MainUiEvent.OnStartOptimizationClicked -> onStartOptimizationRequested(forceOptimize = false)
            MainUiEvent.OnForceOptimizationClicked -> onStartOptimizationRequested(forceOptimize = true)
            MainUiEvent.OnStopOptimizationClicked -> onStopOptimizationRequested()
            MainUiEvent.OnDismissOptimizationResultClicked -> onDismissOptimizationResultRequested()
            MainUiEvent.OnAnalyzeAppsClicked -> triggerAnalysis()
            MainUiEvent.OnStopAnalysisClicked -> onStopAnalysisRequested()
            MainUiEvent.OnScreenResumed -> refreshStaleAnalysis()
            is MainUiEvent.OnModeSelected -> save { setAppOptimizationTypeUseCase(event.type) }
            is MainUiEvent.OnPreferenceChanged -> save { setPreferenceUseCase(event.toggle, event.enabled) }
        }
    }

    /** Checks the apps again when the dashboard comes back with an old analysis. */
    private fun refreshStaleAnalysis() {
        val model = uiState.value.data ?: return
        val scannedAt = model.optimizationAnalysis.lastScanTimeMs ?: return
        val busy = model.optimizationProgress.isRunning || model.isStartingOptimization ||
            model.optimizationAnalysis.isScanning
        val showingResult = model.optimizationProgress.result != OptimizationResult.None
        if (busy || showingResult || System.currentTimeMillis() - scannedAt < ANALYSIS_MAX_AGE_MS) return
        triggerAnalysis()
    }

    private fun save(write: suspend () -> Resource<Unit>) {
        viewModelScope.launch(exceptionHandler) {
            val result = write()
            if (result is Resource.Error) showErrorSnackbar(result.data)
        }
    }

    private fun onStopAnalysisRequested() {
        launchUiStateUpdate(
            dataFetchBlock = { stopAnalysisUseCase() },
            skipLoading = true,
            processSuccess = { uiState.value.data ?: MainUiModel() }
        )
    }

    private fun onDismissOptimizationResultRequested() {
        val runId = uiState.value.data?.optimizationProgress?.runId ?: 0L
        if (runId == 0L) return

        viewModelScope.launch(exceptionHandler) {
            when (val result = dismissOptimizationResultUseCase()) {
                is Resource.Success -> Unit
                is Resource.Error -> showErrorSnackbar(result.data)
            }
        }

        // Keep an in-memory guard for the active run in case background state re-emits briefly.
        dismissedResultRunIds.update { current ->
            if (current.contains(runId)) current else current + runId
        }
    }

    private fun onStartOptimizationRequested(forceOptimize: Boolean = false) {
        val optimizationMode = uiState.value.data?.optimizationMode
        if (optimizationMode == null) {
            emitEffect(
                MainUiEffect.ShowSnackbar(
                    appContext.getString(R.string.error_select_optimization_mode_first)
                )
            )
            return
        }

        cancelStart()
        val attempt = startAttempt
        isStartingOptimization.value = true
        val previousRunId = uiState.value.data?.optimizationProgress?.runId

        startJob = viewModelScope.launch(exceptionHandler) {
            try {
                // Let a scan already in progress finish: the run reuses its result.
                observeOptimizationAnalysisUseCase().first { !it.isScanning }
                when (val result = startOptimizationUseCase(optimizationMode, forceOptimize)) {
                    is Resource.Success -> awaitRunStart(previousRunId)
                    is Resource.Error -> showErrorSnackbar(result.data)
                }
            } finally {
                // A newer attempt, or a stop, already owns the flag.
                if (attempt == startAttempt) isStartingOptimization.value = false
            }
        }
    }

    /** Suspends until the worker reports the new run, or for as long as it is reasonable to wait. */
    private suspend fun awaitRunStart(previousRunId: Long?) {
        do {
            val started = withTimeoutOrNull(RUN_START_TIMEOUT_MS) {
                observeOptimizationProgressUseCase().first {
                    it.runId != previousRunId && (it.isRunning || it.result != OptimizationResult.None)
                }
            }
            // The run may first need a full scan, which can take longer than the timeout.
        } while (started == null && observeOptimizationAnalysisUseCase().first().isScanning)
    }

    /** Abandons a run that has not started yet, at whatever point it is. */
    private fun cancelStart() {
        startAttempt++
        startJob?.cancel()
        isStartingOptimization.value = false
    }

    private fun onStopOptimizationRequested() {
        cancelStart()
        launchUiStateUpdate(
            dataFetchBlock = { stopOptimizationUseCase() },
            skipLoading = true,
            processSuccess = { uiState.value.data ?: MainUiModel() }
        )
    }

    /**
     * Internal dashboard-only state that is combined into [MainUiModel].
     *
     * Keeping these fields grouped avoids threading multiple loosely-related primitives
     * through nested `combine` lambdas.
     */
    private data class DashboardMetaState(
        val analysis: com.tony.appbooster.domain.model.common.OptimizationAnalysis,
        val dismissedRunIds: Set<Long>,
        val optimizationMode: AppOptimizationType,
        val isStartingOptimization: Boolean
    )

    private companion object {
        const val RUN_START_TIMEOUT_MS = 20_000L
        const val ANALYSIS_MAX_AGE_MS = 30 * 60_000L
    }
}
