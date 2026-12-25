package com.tony.appbooster.data.util

import com.tony.appbooster.domain.client.ThermalMonitor
import com.tony.appbooster.domain.model.thermal.ThermalLevel
import com.tony.appbooster.domain.repository.SettingsRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

/**
 * Holds the compilation loop between two apps while the phone is too hot.
 *
 * @param thermalMonitor Source of the current temperature level.
 * @param settingsRepository Source of the "pause when hot" preference.
 */
class CoolingGate @Inject constructor(
    private val thermalMonitor: ThermalMonitor,
    private val settingsRepository: SettingsRepository
) {

    /**
     * Returns at once when the phone is cool enough or pausing is turned off. Otherwise suspends
     * until it cools down, the preference is turned off, or a stop is requested.
     *
     * @param stopRequested Emits true when the run has been stopped and waiting is pointless.
     * @param onPaused Called once, only if waiting is needed.
     */
    suspend fun awaitCool(stopRequested: Flow<Boolean>, onPaused: () -> Unit) {
        val conditions = combine(
            thermalMonitor.level,
            settingsRepository.observePreferences().map { it.pauseWhenHot },
            ::Pair
        )
        val (initialLevel, initiallyEnabled) = conditions.first()
        if (!initiallyEnabled || initialLevel != ThermalLevel.HOT) return

        onPaused()

        // Some phones never drop below MODERATE while charging: accept it after a fair wait.
        val waitedEnough = flow {
            emit(false)
            delay(MODERATE_RESUME_DELAY_MS)
            emit(true)
        }
        combine(conditions, waitedEnough, stopRequested) { (level, enabled), waited, stopped ->
            stopped || !enabled || level <= ThermalLevel.LIGHT || (waited && level == ThermalLevel.MODERATE)
        }.first { it }
    }

    internal companion object {
        const val MODERATE_RESUME_DELAY_MS = 120_000L
    }
}
