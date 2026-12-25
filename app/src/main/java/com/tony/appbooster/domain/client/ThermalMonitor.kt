package com.tony.appbooster.domain.client

import com.tony.appbooster.domain.model.thermal.ThermalLevel
import kotlinx.coroutines.flow.Flow

/** Reports how warm the phone is. */
interface ThermalMonitor {

    /** Cold flow that emits the current level at once and then every change. */
    val level: Flow<ThermalLevel>
}
