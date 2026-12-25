package com.tony.appbooster.data.client

import android.content.Context
import android.os.Build
import android.os.PowerManager
import com.tony.appbooster.domain.client.ThermalMonitor
import com.tony.appbooster.domain.model.thermal.ThermalLevel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import javax.inject.Inject

/**
 * [ThermalMonitor] backed by [PowerManager], available from Android 10.
 *
 * @param context Application context used to reach the power service.
 */
class ThermalMonitorImpl @Inject constructor(
    @param:ApplicationContext private val context: Context
) : ThermalMonitor {

    override val level: Flow<ThermalLevel>
        get() {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return flowOf(ThermalLevel.UNAVAILABLE)
            return callbackFlow {
                val power = context.getSystemService(PowerManager::class.java)
                val listener = PowerManager.OnThermalStatusChangedListener { trySend(it.toThermalLevel()) }
                // Some vendor builds ship without a working thermal service.
                val registered = runCatching {
                    trySend(power.currentThermalStatus.toThermalLevel())
                    power.addThermalStatusListener(Runnable::run, listener)
                }.onFailure { trySend(ThermalLevel.UNAVAILABLE) }.isSuccess

                awaitClose { if (registered) runCatching { power.removeThermalStatusListener(listener) } }
            }.conflate().distinctUntilChanged()
        }

    private fun Int.toThermalLevel(): ThermalLevel = when {
        this >= PowerManager.THERMAL_STATUS_SEVERE -> ThermalLevel.HOT
        this == PowerManager.THERMAL_STATUS_MODERATE -> ThermalLevel.MODERATE
        this == PowerManager.THERMAL_STATUS_LIGHT -> ThermalLevel.LIGHT
        else -> ThermalLevel.NORMAL
    }
}
