package com.tony.appbooster.domain.usecase.settings

import com.tony.appbooster.domain.model.common.Resource
import com.tony.appbooster.domain.model.settings.PreferenceToggle
import com.tony.appbooster.domain.repository.SettingsRepository

/** Turns one heat or alert preference on or off. */
class SetPreferenceUseCase(private val settingsRepository: SettingsRepository) {

    /**
     * @param toggle Preference to change.
     * @param enabled New value.
     * @return Outcome of the write.
     */
    suspend operator fun invoke(toggle: PreferenceToggle, enabled: Boolean): Resource<Unit> =
        settingsRepository.setPreference(toggle, enabled)
}
