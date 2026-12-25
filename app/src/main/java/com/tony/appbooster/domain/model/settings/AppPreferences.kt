package com.tony.appbooster.domain.model.settings

/**
 * User choices about heat and alerts, plus the date of the last run.
 *
 * @property pauseWhenHot Whether optimization waits while the phone is hot.
 * @property showHeatReminder Whether the heat notice is shown before starting.
 * @property notifyWhenDone Whether to notify when a run ends in background.
 * @property lastOptimizedAtMs End of the last completed run, or null if there was none.
 */
data class AppPreferences(
    val pauseWhenHot: Boolean = true,
    val showHeatReminder: Boolean = true,
    val notifyWhenDone: Boolean = true,
    val lastOptimizedAtMs: Long? = null
)

/** On/off choices stored in [AppPreferences]. */
enum class PreferenceToggle { PAUSE_WHEN_HOT, HEAT_REMINDER, NOTIFY_WHEN_DONE }
