package com.tony.appbooster.presentation.viewmodel.main

import com.tony.appbooster.domain.model.settings.AppOptimizationType
import com.tony.appbooster.domain.model.settings.PreferenceToggle

/**
 * User intents originating from the Dashboard/Main screen.
 *
 * The business purpose of this contract is to enforce Unidirectional Data Flow:
 * UI emits events → [com.tony.appbooster.presentation.viewmodel.main.MainViewModel] handles them →
 * UI state/effects update.
 */
sealed interface MainUiEvent {

    /**
     * Requests establishing a wireless ADB connection.
     */
    data object OnConnectClicked : MainUiEvent

    /**
     * Requests starting the current optimization workflow.
     */
    data object OnStartOptimizationClicked : MainUiEvent

    /**
     * Requests starting a forced optimization that compiles every installed
     * package regardless of its current compilation status. Useful after
     * OTA updates or when the user wants to re-optimise all apps.
     */
    data object OnForceOptimizationClicked : MainUiEvent

    /**
     * Requests stopping the current optimization workflow.
     */
    data object OnStopOptimizationClicked : MainUiEvent

    /**
     * Requests stopping the current analysis workflow.
     */
    data object OnStopAnalysisClicked : MainUiEvent


    /**
     * Requests dismissing the optimization result card (completed/canceled) for the latest run.
     */
    data object OnDismissOptimizationResultClicked : MainUiEvent

    /**
     * Requests a pre-optimization analysis scan to determine which apps need optimization.
     */
    data object OnAnalyzeAppsClicked : MainUiEvent

    /**
     * The dashboard is visible again: an old analysis is refreshed, since apps may have changed.
     */
    data object OnScreenResumed : MainUiEvent

    /**
     * Changes the optimization mode; the analysis is refreshed for it.
     *
     * @property type New mode.
     */
    data class OnModeSelected(val type: AppOptimizationType) : MainUiEvent

    /**
     * Turns a heat or alert preference on or off.
     *
     * @property toggle Preference to change.
     * @property enabled New value.
     */
    data class OnPreferenceChanged(val toggle: PreferenceToggle, val enabled: Boolean) : MainUiEvent
}
