package com.tony.appbooster.domain.usecase.settings

import com.tony.appbooster.domain.model.settings.AppPreferences
import com.tony.appbooster.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow

/** Observes heat and alert preferences. */
class ObservePreferencesUseCase(private val settingsRepository: SettingsRepository) {

    /** @return Flow of current preferences; defaults are used if storage cannot be read. */
    operator fun invoke(): Flow<AppPreferences> = settingsRepository.observePreferences()
}
