package com.tony.appbooster.domain.usecase.thermal

import com.tony.appbooster.domain.client.ThermalMonitor
import com.tony.appbooster.domain.model.thermal.ThermalLevel
import kotlinx.coroutines.flow.Flow

/** Observes how warm the phone is. */
class ObserveThermalLevelUseCase(private val thermalMonitor: ThermalMonitor) {

    /** @return Flow starting with the current level. */
    operator fun invoke(): Flow<ThermalLevel> = thermalMonitor.level
}
