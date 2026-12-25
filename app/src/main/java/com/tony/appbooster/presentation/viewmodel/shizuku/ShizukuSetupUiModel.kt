package com.tony.appbooster.presentation.viewmodel.shizuku

import com.tony.appbooster.domain.model.shizuku.ShizukuState

/**
 * Immutable UI state for the Shizuku setup screen.
 *
 * @property shizukuState Current runtime state of the Shizuku service.
 * @property isCheckingState Whether a background status check is in progress.
 * @property isFirstCheckDone Whether the first status check has finished.
 * @property hasShownSetup Whether a state other than ready has been shown to the user.
 */
data class ShizukuSetupUiModel(
    val shizukuState: ShizukuState = ShizukuState.NotRunning,
    val isCheckingState: Boolean = false,
    val isFirstCheckDone: Boolean = false,
    val hasShownSetup: Boolean = false
) {

    /**
     * Step to draw. Stays [ShizukuSetupStep.CHECK_STATUS] until the first check is over, unless
     * Shizuku is already ready. Errors have no step of their own: check [shizukuState].
     */
    val step: ShizukuSetupStep
        get() = when {
            shizukuState == ShizukuState.Ready -> ShizukuSetupStep.READY
            !isFirstCheckDone -> ShizukuSetupStep.CHECK_STATUS
            else -> when (shizukuState) {
                ShizukuState.NotInstalled -> ShizukuSetupStep.INSTALL_SHIZUKU
                ShizukuState.NotRunning -> ShizukuSetupStep.START_SERVICE
                else -> ShizukuSetupStep.GRANT_PERMISSION
            }
        }

    /** How long the finished rocket stays on screen before leaving: none if setup never showed. */
    val completionDelayMillis: Long
        get() = if (hasShownSetup) COMPLETION_DELAY_MILLIS else 0L

    private companion object {
        const val COMPLETION_DELAY_MILLIS = 800L
    }
}
