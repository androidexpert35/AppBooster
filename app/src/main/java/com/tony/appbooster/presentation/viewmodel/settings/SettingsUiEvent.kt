package com.tony.appbooster.presentation.viewmodel.settings

import com.tony.appbooster.domain.model.settings.AppOptimizationType
import com.tony.appbooster.domain.model.settings.PreferenceToggle

/**
 * User intents originating from the Settings screen.
 *
 * Each variant represents a discrete action the user can take on the
 * Settings screen and is dispatched to [SettingsViewModel.handleEvent].
 */
sealed interface SettingsUiEvent {

    /**
     * Requests persisting a new optimization type selected by the user.
     *
     * @property type New optimization mode chosen in the UI.
     */
    data class OnOptimizationTypeSelected(val type: AppOptimizationType) : SettingsUiEvent

    /**
     * Turns a heat or alert preference on or off.
     *
     * @property toggle Preference to change.
     * @property enabled New value.
     */
    data class OnPreferenceChanged(val toggle: PreferenceToggle, val enabled: Boolean) : SettingsUiEvent
}

