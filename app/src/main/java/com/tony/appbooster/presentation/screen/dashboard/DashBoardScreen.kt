package com.tony.appbooster.presentation.screen.dashboard

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tony.appbooster.R
import com.tony.appbooster.domain.model.common.OptimizationAnalysis
import com.tony.appbooster.domain.model.common.OptimizationProgress
import com.tony.appbooster.domain.model.common.OptimizationResult
import com.tony.appbooster.domain.model.settings.AppPreferences
import com.tony.appbooster.domain.model.settings.PreferenceToggle
import com.tony.appbooster.domain.model.thermal.ThermalLevel
import com.tony.appbooster.presentation.permission.NotificationPermissionGate
import com.tony.appbooster.presentation.screen.common.basescreen.AppBaseScreen
import com.tony.appbooster.presentation.screen.common.basescreen.ErrorDialogConfig
import com.tony.appbooster.presentation.screen.dashboard.components.HeatSheet
import com.tony.appbooster.presentation.screen.dashboard.components.IdleActions
import com.tony.appbooster.presentation.screen.dashboard.components.IdleContent
import com.tony.appbooster.presentation.screen.dashboard.components.LiveContent
import com.tony.appbooster.presentation.screen.dashboard.components.ResultActions
import com.tony.appbooster.presentation.screen.dashboard.components.ResultContent
import com.tony.appbooster.presentation.ui.components.ExpressiveScreen
import com.tony.appbooster.presentation.ui.components.RoundIconButton
import com.tony.appbooster.presentation.ui.components.ScreenHeader
import com.tony.appbooster.presentation.ui.components.SecondaryButton
import com.tony.appbooster.presentation.ui.theme.AppBoosterTheme
import com.tony.appbooster.presentation.viewmodel.main.MainUiEffect
import com.tony.appbooster.presentation.viewmodel.main.MainUiEvent
import com.tony.appbooster.presentation.viewmodel.main.MainUiModel
import com.tony.appbooster.presentation.viewmodel.main.MainViewModel
import kotlinx.coroutines.flow.collectLatest

/**
 * Entry point of the dashboard: home, run, pause and outcome.
 *
 * @param viewModel Shared [MainViewModel] providing optimization state and event callbacks.
 * @param onOpenSettings Called by the button in the header.
 */
@Composable
fun DashboardScreen(viewModel: MainViewModel, onOpenSettings: () -> Unit = {}) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    NotificationPermissionGate { runWithNotificationPermission ->
        LaunchedEffect(viewModel) {
            viewModel.uiEffect.collectLatest { effect ->
                when (effect) {
                    is MainUiEffect.ShowSnackbar -> snackbarHostState.showSnackbar(effect.message)
                }
            }
        }

        LifecycleResumeEffect(viewModel) {
            viewModel.onEvent(MainUiEvent.OnScreenResumed)
            onPauseOrDispose {}
        }

        Box(Modifier.fillMaxSize()) {
            uiState.data?.let { model ->
                DashboardContent(
                    model = model,
                    onEvent = viewModel::onEvent,
                    onLaunch = { forced ->
                        runWithNotificationPermission {
                            viewModel.onEvent(
                                if (forced) MainUiEvent.OnForceOptimizationClicked
                                else MainUiEvent.OnStartOptimizationClicked
                            )
                        }
                    },
                    onOpenSettings = onOpenSettings
                )
            }
            SnackbarHost(snackbarHostState, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
            // Only for its loading and error overlays. It rebuilds its content whenever the status
            // changes, which would replace the rocket instead of animating it.
            AppBaseScreen(
                uiState = uiState,
                errorDialogConfig = ErrorDialogConfig(onCancel = { viewModel.showErrorPopup(false) })
            ) {}
        }
    }
}

private data class Shown(val phase: DashboardPhase, val model: MainUiModel)

/** Running and paused share one content, so it updates in place instead of cross-fading. */
private val DashboardPhase.contentKey: DashboardPhase
    get() = if (this == DashboardPhase.COOLING) DashboardPhase.RUNNING else this

/**
 * Stateless dashboard. One [ExpressiveScreen] is kept for every phase, so the rocket moves from one
 * to the next.
 *
 * @param model State to draw.
 * @param onEvent Events for the ViewModel.
 * @param onLaunch Starts a run; the argument forces already optimized apps too.
 * @param onOpenSettings Called by the button in the header.
 * @param initialHeatSheet Opens the heat warning straight away, for previews.
 */
@Composable
private fun DashboardContent(
    model: MainUiModel,
    onEvent: (MainUiEvent) -> Unit,
    onLaunch: (forced: Boolean) -> Unit,
    onOpenSettings: () -> Unit,
    initialHeatSheet: Boolean = false
) {
    val phase = model.toDashboardPhase()
    val running = phase == DashboardPhase.RUNNING || phase == DashboardPhase.COOLING
    // Not null while the heat warning is open: whether the run it guards is a forced one.
    var pendingForced by rememberSaveable { mutableStateOf(if (initialHeatSheet) false else null) }
    var hideNextTime by rememberSaveable { mutableStateOf(false) }
    var tipIndex by rememberSaveable { mutableIntStateOf(0) }
    val sheetOpen = pendingForced != null

    LaunchedEffect(running) { if (running) pendingForced = null }

    val requestLaunch: (Boolean) -> Unit = { forced ->
        if (model.preferences.showHeatReminder) {
            hideNextTime = false
            pendingForced = forced
        } else {
            onLaunch(forced)
        }
    }

    Box(Modifier.fillMaxSize()) {
        Box(if (sheetOpen) Modifier.clearAndSetSemantics {} else Modifier) {
            ExpressiveScreen(
                phase = phase.rocket,
                sceneSize = when {
                    running -> 246.dp
                    phase == DashboardPhase.COMPLETED -> 288.dp
                    else -> 266.dp
                },
                header = {
                    ScreenHeader(stringResource(R.string.app_name), trailing = {
                        RoundIconButton(Icons.Rounded.Tune, stringResource(R.string.dash_settings), onOpenSettings)
                    })
                },
                actions = {
                    AnimatedContent(Shown(phase, model), label = "actions", contentKey = { it.phase.contentKey }) {
                        Column(Modifier.fillMaxWidth()) {
                            when (it.phase) {
                                DashboardPhase.RUNNING, DashboardPhase.COOLING -> SecondaryButton(
                                    stringResource(R.string.dash_stop_here),
                                    { onEvent(MainUiEvent.OnStopOptimizationClicked) }
                                )

                                DashboardPhase.COMPLETED, DashboardPhase.STOPPED, DashboardPhase.FAILED ->
                                    ResultActions(
                                        phase = it.phase,
                                        appsLeft = it.model.optimizationAnalysis.appsNeedingOptimization,
                                        onDone = { onEvent(MainUiEvent.OnDismissOptimizationResultClicked) },
                                        onLaunch = requestLaunch
                                    )

                                else -> IdleActions(
                                    phase = it.phase,
                                    mode = it.model.optimizationMode,
                                    onModeSelected = { mode -> onEvent(MainUiEvent.OnModeSelected(mode)) },
                                    onLaunch = requestLaunch,
                                    onAnalyze = { onEvent(MainUiEvent.OnAnalyzeAppsClicked) },
                                    onStopAnalysis = { onEvent(MainUiEvent.OnStopAnalysisClicked) }
                                )
                            }
                        }
                    }
                }
            ) {
                AnimatedContent(Shown(phase, model), label = "content", contentKey = { it.phase.contentKey }) {
                    Column(Modifier.fillMaxWidth()) {
                        when (it.phase) {
                            DashboardPhase.RUNNING, DashboardPhase.COOLING ->
                                LiveContent(it.model, tipIndex) { tipIndex = (tipIndex + 1).coerceAtLeast(0) }

                            DashboardPhase.COMPLETED, DashboardPhase.STOPPED, DashboardPhase.FAILED ->
                                ResultContent(
                                    phase = it.phase,
                                    progress = it.model.optimizationProgress,
                                    appsLeft = it.model.optimizationAnalysis.appsNeedingOptimization
                                )

                            else -> IdleContent(it.phase, it.model)
                        }
                    }
                }
            }
        }

        HeatSheet(
            visible = sheetOpen,
            pauseWhenHot = model.preferences.pauseWhenHot
                .takeIf { model.thermalLevel != ThermalLevel.UNAVAILABLE },
            onPauseWhenHotChange = {
                onEvent(MainUiEvent.OnPreferenceChanged(PreferenceToggle.PAUSE_WHEN_HOT, it))
            },
            hideNextTime = hideNextTime,
            onHideNextTimeChange = { hideNextTime = it },
            onLaunch = {
                pendingForced?.let { forced ->
                    pendingForced = null
                    // Saved only now: closing the warning must not silence it.
                    if (hideNextTime) {
                        onEvent(MainUiEvent.OnPreferenceChanged(PreferenceToggle.HEAT_REMINDER, false))
                    }
                    onLaunch(forced)
                }
            },
            onDismiss = { pendingForced = null }
        )
    }
}

// ── Previews ────────────────────────────────────────────────────────────────

private val PreviewAnalysis = OptimizationAnalysis(
    totalAppsScanned = 142,
    totalAppsToScan = 142,
    appsNeedingOptimization = 96,
    appsAlreadyOptimized = 37,
    appsWithNoProfile = 9,
    lastScanTimeMs = 1L
)

private val PreviewRun = OptimizationProgress(
    isRunning = true,
    currentAppPackage = "com.google.android.calendar",
    processedCount = 38,
    totalCount = 96,
    skippedCount = 9,
    activeDurationMs = 5 * 60_000L
)

private fun previewModel(
    analysis: OptimizationAnalysis = PreviewAnalysis,
    progress: OptimizationProgress = OptimizationProgress()
) = MainUiModel(
    optimizationAnalysis = analysis,
    optimizationProgress = progress,
    thermalLevel = ThermalLevel.MODERATE,
    preferences = AppPreferences(lastOptimizedAtMs = System.currentTimeMillis() - 12 * 86_400_000L)
)

private fun previewResult(result: OptimizationResult, processed: Int = 96, failed: Int = 0) = previewModel(
    progress = PreviewRun.copy(
        isRunning = false,
        result = result,
        processedCount = processed,
        failedCount = failed,
        activeDurationMs = 13 * 60_000L
    )
)

@Composable
private fun PreviewDashboard(model: MainUiModel, dark: Boolean = true, heatSheet: Boolean = false) {
    AppBoosterTheme(darkTheme = dark) {
        DashboardContent(model, onEvent = {}, onLaunch = {}, onOpenSettings = {}, initialHeatSheet = heatSheet)
    }
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun ReadyPreview() = PreviewDashboard(previewModel())

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun ReadyLightPreview() = PreviewDashboard(previewModel(), dark = false)

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun NotAnalyzedPreview() = PreviewDashboard(previewModel(analysis = OptimizationAnalysis()))

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun AnalyzingPreview() = PreviewDashboard(
    previewModel(analysis = OptimizationAnalysis(totalAppsScanned = 58, totalAppsToScan = 142, isScanning = true))
)

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun AllOptimizedPreview() = PreviewDashboard(
    previewModel(analysis = PreviewAnalysis.copy(appsNeedingOptimization = 0, appsAlreadyOptimized = 133))
)

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun HeatSheetPreview() = PreviewDashboard(previewModel(), heatSheet = true)

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun RunningPreview() = PreviewDashboard(previewModel(progress = PreviewRun))

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun RunningLightPreview() = PreviewDashboard(previewModel(progress = PreviewRun), dark = false)

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun CoolingPreview() = PreviewDashboard(
    previewModel(progress = PreviewRun.copy(processedCount = 48, isCoolingDown = true))
)

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun CompletedPreview() = PreviewDashboard(previewResult(OptimizationResult.Completed))

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun StoppedPreview() = PreviewDashboard(previewResult(OptimizationResult.Canceled, processed = 38))

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun FailedPreview() =
    PreviewDashboard(previewResult(OptimizationResult.Failed("Shizuku stopped responding."), processed = 12, failed = 2))
