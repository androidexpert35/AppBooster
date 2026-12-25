package com.tony.appbooster.data.repository

import android.content.Context
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.tony.appbooster.domain.model.common.Resource
import com.tony.appbooster.domain.model.common.ResourceError
import com.tony.appbooster.domain.model.settings.AppOptimizationType
import com.tony.appbooster.domain.model.settings.AppPreferences
import com.tony.appbooster.domain.model.settings.PreferenceToggle
import com.tony.appbooster.domain.repository.SettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private const val SETTINGS_DATA_STORE_NAME = "app_settings"


private val Context.settingsDataStore by preferencesDataStore(
    name = SETTINGS_DATA_STORE_NAME
)

/**
 * DataStore-backed implementation of [SettingsRepository] that persists user
 * configuration.
 *
 * The app currently persists only the selected [AppOptimizationType]. Legacy
 * ADB host/port/pairing-code configuration has been removed.
 *
 * @param applicationContext Application-level [Context] used to access DataStore.
 */
@Singleton
class SettingsDataStoreRepository @Inject constructor(
    @param:ApplicationContext private val applicationContext: Context
) : SettingsRepository {

    private object Keys {
        val APP_OPTIMIZATION_TYPE: Preferences.Key<String> =
            stringPreferencesKey("app_optimization_type")
        val PAUSE_WHEN_HOT = booleanPreferencesKey("pause_when_hot")
        val SHOW_HEAT_REMINDER = booleanPreferencesKey("show_heat_reminder")
        val NOTIFY_WHEN_DONE = booleanPreferencesKey("notify_when_done")
        val LAST_OPTIMIZED_AT_MS = longPreferencesKey("last_optimized_at_ms")
    }

    override fun observeAppOptimizationType(): Flow<Resource<AppOptimizationType>> {
        return applicationContext.settingsDataStore
            .data
            .map { preferences ->
                val rawValue = preferences[Keys.APP_OPTIMIZATION_TYPE]
                val type = rawValue
                    ?.let { stored ->
                        runCatching { AppOptimizationType.valueOf(stored) }
                            .getOrDefault(AppOptimizationType.SPEED_PROFILE)
                    }
                    ?: AppOptimizationType.SPEED_PROFILE

                Resource.Success(type) as Resource<AppOptimizationType>
            }
            .catch { throwable ->
                emit(
                    Resource.Error(
                        ResourceError.DatabaseError(
                            message = throwable.message ?: "Unable to read optimization type"
                        )
                    )
                )
            }
    }

    override suspend fun setAppOptimizationType(
        type: AppOptimizationType
    ): Resource<Unit> = write { it[Keys.APP_OPTIMIZATION_TYPE] = type.name }

    override fun observePreferences(): Flow<AppPreferences> = applicationContext.settingsDataStore.data
        .map { stored ->
            val defaults = AppPreferences()
            AppPreferences(
                pauseWhenHot = stored[Keys.PAUSE_WHEN_HOT] ?: defaults.pauseWhenHot,
                showHeatReminder = stored[Keys.SHOW_HEAT_REMINDER] ?: defaults.showHeatReminder,
                notifyWhenDone = stored[Keys.NOTIFY_WHEN_DONE] ?: defaults.notifyWhenDone,
                lastOptimizedAtMs = stored[Keys.LAST_OPTIMIZED_AT_MS]
            )
        }
        .catch { emit(AppPreferences()) }
        .distinctUntilChanged()

    override suspend fun setPreference(toggle: PreferenceToggle, enabled: Boolean): Resource<Unit> {
        val key = when (toggle) {
            PreferenceToggle.PAUSE_WHEN_HOT -> Keys.PAUSE_WHEN_HOT
            PreferenceToggle.HEAT_REMINDER -> Keys.SHOW_HEAT_REMINDER
            PreferenceToggle.NOTIFY_WHEN_DONE -> Keys.NOTIFY_WHEN_DONE
        }
        return write { it[key] = enabled }
    }

    override suspend fun setLastOptimizedAt(timeMs: Long): Resource<Unit> =
        write { it[Keys.LAST_OPTIMIZED_AT_MS] = timeMs }

    private suspend fun write(change: (MutablePreferences) -> Unit): Resource<Unit> = try {
        applicationContext.settingsDataStore.edit { change(it) }
        Resource.Success(Unit)
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (throwable: Throwable) {
        Resource.Error(ResourceError.DatabaseError(message = throwable.message ?: "Unable to save the setting"))
    }
}
