package com.tony.appbooster.domain.repository

import com.tony.appbooster.domain.model.common.Resource
import com.tony.appbooster.domain.model.settings.AppOptimizationType
import com.tony.appbooster.domain.model.settings.AppPreferences
import com.tony.appbooster.domain.model.settings.PreferenceToggle
import kotlinx.coroutines.flow.Flow

/**
 * Provides access to user-facing runtime configuration.
 *
 * Business purpose:
 * - Persist and observe the selected optimization mode.
 *
 * Note: Legacy ADB host/port/pairing-code configuration has been removed.
 */
interface SettingsRepository {

    /**
     * Observes the currently selected optimization mode so the UI can react
     * to changes, wrapping every emission into [Resource].
     *
     * @return A cold [Flow] emitting [Resource] instances representing the
     * active [AppOptimizationType].
     */
    fun observeAppOptimizationType(): Flow<Resource<AppOptimizationType>>

    /**
     * Persists the chosen optimization mode to durable storage so it is
     * restored on next launch.
     *
     * @param type The [AppOptimizationType] selected by the user.
     * @return A [Resource] describing the success or error of the operation.
     */
    suspend fun setAppOptimizationType(
        type: AppOptimizationType
    ): Resource<Unit>

    /**
     * Observes heat and alert preferences.
     *
     * @return A cold [Flow] that falls back to defaults when storage cannot be read, so a broken
     * preference file never blocks an optimization.
     */
    fun observePreferences(): Flow<AppPreferences>

    /**
     * Turns one preference on or off.
     *
     * @param toggle Preference to change.
     * @param enabled New value.
     * @return Outcome of the write.
     */
    suspend fun setPreference(toggle: PreferenceToggle, enabled: Boolean): Resource<Unit>

    /**
     * Stores when the last run completed.
     *
     * @param timeMs Wall-clock time in milliseconds.
     * @return Outcome of the write.
     */
    suspend fun setLastOptimizedAt(timeMs: Long): Resource<Unit>
}
