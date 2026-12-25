package com.tony.appbooster.di

import com.tony.appbooster.data.client.ThermalMonitorImpl
import com.tony.appbooster.domain.client.ThermalMonitor
import com.tony.appbooster.domain.usecase.thermal.ObserveThermalLevelUseCase
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** Provides temperature monitoring. */
@Module
@InstallIn(SingletonComponent::class)
abstract class ThermalModule {

    /** Binds the [android.os.PowerManager]-based monitor. */
    @Binds
    @Singleton
    abstract fun bindThermalMonitor(impl: ThermalMonitorImpl): ThermalMonitor

    companion object {

        /** Provides the use case that exposes the current level to the UI. */
        @Provides
        @Singleton
        fun provideObserveThermalLevelUseCase(monitor: ThermalMonitor): ObserveThermalLevelUseCase =
            ObserveThermalLevelUseCase(monitor)
    }
}
