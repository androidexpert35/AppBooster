package com.tony.appbooster.data.client

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import android.util.Log
import androidx.core.net.toUri
import com.tony.appbooster.BuildConfig
import com.tony.appbooster.IShellService
import com.tony.appbooster.domain.client.ShizukuShellClient
import com.tony.appbooster.domain.model.shizuku.ShellResult
import com.tony.appbooster.domain.model.shizuku.ShizukuState
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku
import rikka.shizuku.ShizukuProvider
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Implementation of [ShizukuShellClient] that uses Shizuku API for privileged shell access.
 *
 * Uses Shizuku's UserService mechanism to run a shell service with elevated privileges.
 * Commands executed through this service run with shell (ADB) UID, enabling system-level
 * operations like app optimization.
 */
@Singleton
class ShizukuShellClientImpl @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val ioDispatcher: CoroutineDispatcher
) : ShizukuShellClient {

    private val _state = MutableStateFlow<ShizukuState>(ShizukuState.NotRunning)
    override val state: StateFlow<ShizukuState> = _state.asStateFlow()

    @Volatile
    private var shellService: IShellService? = null
    private val serviceMutex = Mutex()

    /** Set after a bind timeout so that following commands do not each wait the full time. */
    @Volatile
    private var lastBindTimedOut = false

    /** Cause of the last failed bind request, reported to the user. */
    @Volatile
    private var lastBindError: String? = null

    private val userServiceArgs = Shizuku.UserServiceArgs(
        ComponentName(BuildConfig.APPLICATION_ID, ShellService::class.java.name)
    )
        .daemon(false)
        .processNameSuffix("shell")
        .debuggable(BuildConfig.DEBUG)
        .version(BuildConfig.VERSION_CODE)

    private val userServiceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            Log.d(TAG, "ShellService connected")
            shellService = IShellService.Stub.asInterface(service)
            lastBindTimedOut = false
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            Log.d(TAG, "ShellService disconnected")
            shellService = null
        }
    }

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        Log.d(TAG, "Shizuku binder received")
        updateState()
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        Log.d(TAG, "Shizuku binder dead")
        shellService = null
        // Recompute state instead of forcing a value, so we don't mask "NotInstalled" etc.
        updateState()
    }

    private val permissionResultListener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
        val granted = grantResult == PackageManager.PERMISSION_GRANTED
        Log.d(TAG, "Permission result received: requestCode=$requestCode, granted=$granted")
        if (requestCode == PERMISSION_REQUEST_CODE) {
            // Recompute state using live checks (binder may have died while the dialog was open).
            updateState()

            // If permission was granted and we're truly ready, bind the user service.
            if (granted && _state.value == ShizukuState.Ready) {
                bindShellService()
            }
        }
    }

    init {
        // Sticky variant fires immediately if the binder was already received before this
        // Singleton was constructed (common when Shizuku is already running at app start),
        // avoiding a race where a non-sticky listener would miss the initial delivery.
        Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
        Shizuku.addBinderDeadListener(binderDeadListener)
        Shizuku.addRequestPermissionResultListener(permissionResultListener)
        updateState()
    }

    override suspend fun refreshState() {
        withContext(ioDispatcher) {
            updateState()
        }
    }

    private fun updateState() {
        val newState = computeStateSafely()
        if (_state.value != newState) {
            Log.d(TAG, "Shizuku state updated: ${_state.value} -> $newState")
        }
        _state.value = newState

        // Keep the user service binding consistent with state to avoid stale "Ready" behavior.
        if (newState == ShizukuState.Ready) {
            if (shellService == null) {
                bindShellService()
            }
        } else {
            shellService = null
            unbindShellService()
        }
    }

    /**
     * Computes the current Shizuku availability state.
     *
     * A live binder is treated as authoritative proof that Shizuku is both installed and running:
     * the Shizuku server pushes the binder into our [rikka.shizuku.ShizukuProvider], so [isBinderAlive]
     * succeeds regardless of PackageManager package-visibility filtering. We therefore check the
     * binder FIRST and only fall back to [isShizukuInstalled] (a PackageManager query, which can be
     * blocked by package visibility on API 30+) when the binder is dead, to distinguish
     * "not installed" from "installed but not running".
     *
     * Ordering:
     * 1) Binder alive + permission granted  -> Ready
     * 2) Binder alive + permission missing  -> PermissionRequired
     * 3) Binder dead + package present      -> NotRunning
     * 4) Binder dead + package absent       -> NotInstalled
     */
    private fun computeStateSafely(): ShizukuState {
        if (isBinderAlive()) {
            // Binder is alive => Shizuku is installed and running. Only permission remains.
            val granted = hasPermissionWhenBinderAlive()
            return if (granted) ShizukuState.Ready else ShizukuState.PermissionRequired
        }

        // Binder is dead: use PackageManager to tell "not installed" from "not running".
        return if (isShizukuInstalled()) ShizukuState.NotRunning else ShizukuState.NotInstalled
    }

    private fun isBinderAlive(): Boolean {
        return runCatching { Shizuku.pingBinder() }
            .onFailure { e -> Log.w(TAG, "Failed to ping Shizuku binder", e) }
            .getOrDefault(false)
    }

    /**
     * Checks whether this app currently has Shizuku permission.
     *
     * This method must only be called when the binder is alive; otherwise, Shizuku APIs can
     * throw or return misleading values.
     */
    private fun hasPermissionWhenBinderAlive(): Boolean {
        return runCatching {
            if (Shizuku.isPreV11()) {
                // AppBooster requires the v11+ runtime-permission workflow. For older Shizuku,
                // treat as permission missing so UI can guide the user to update.
                false
            } else {
                Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
            }
        }
            .onFailure { e -> Log.w(TAG, "Failed to check Shizuku permission", e) }
            .getOrDefault(false)
    }

    private fun bindShellService() {
        lastBindError = null
        try {
            Shizuku.bindUserService(userServiceArgs, userServiceConnection)
            Log.d(TAG, "Binding ShellService...")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to bind ShellService", e)
            lastBindError = e.message ?: e.javaClass.simpleName
        }
    }

    private fun unbindShellService() {
        try {
            Shizuku.unbindUserService(userServiceArgs, userServiceConnection, true)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to unbind ShellService", e)
        }
    }

    private fun isShizukuInstalled(): Boolean = installedShizukuPackages().isNotEmpty()

    /**
     * Finds the installed Shizuku apps, the official package name first.
     *
     * Some forks can rename their package (e.g. to hide it from other apps) but still define the
     * Shizuku permission, so the package that defines it is also accepted. Recent Android versions
     * return it only for visible packages, which the launcher `<queries>` entry covers. Permissions
     * are global on older versions, so the package must also be installed in this profile.
     */
    private fun installedShizukuPackages(): List<String> {
        val packageManager = context.packageManager
        val permissionOwner = runCatching {
            packageManager.getPermissionInfo(ShizukuProvider.PERMISSION, 0).packageName
        }.getOrNull()
        return listOfNotNull(SHIZUKU_PACKAGE, permissionOwner, SHIZAKO_PACKAGE)
            .distinct()
            .filter { runCatching { packageManager.getPackageInfo(it, 0) }.isSuccess }
    }

    override suspend fun requestPermission() {
        Log.d(TAG, "requestPermission() called")

        // A live binder proves Shizuku is installed and running, even if a PackageManager query
        // would be blocked by package visibility. Check it first; only when it is dead do we fall
        // back to a package lookup to distinguish "not installed" from "not running".
        if (!isBinderAlive()) {
            if (!isShizukuInstalled()) {
                _state.value = ShizukuState.NotInstalled
            } else {
                Log.w(TAG, "Shizuku binder not alive, cannot request permission")
                _state.value = ShizukuState.NotRunning
            }
            return
        }

        // Check if already have permission.
        if (hasPermissionWhenBinderAlive()) {
            Log.d(TAG, "Already have Shizuku permission")
            _state.value = ShizukuState.Ready
            bindShellService()
            return
        }

        if (Shizuku.isPreV11()) {
            Log.w(TAG, "Shizuku version is pre-v11, not supported")
            _state.value = ShizukuState.Error("Shizuku version too old. Please update Shizuku.")
            return
        }

        Log.d(TAG, "Requesting Shizuku permission with request code: $PERMISSION_REQUEST_CODE")

        try {
            Shizuku.requestPermission(PERMISSION_REQUEST_CODE)
            Log.d(TAG, "Permission request sent to Shizuku successfully")
        } catch (e: Exception) {
            Log.e(TAG, "Error requesting Shizuku permission", e)
            _state.value = ShizukuState.Error(e.message ?: "Failed to request permission")
        }
    }

    override fun isReady(): Boolean = _state.value == ShizukuState.Ready

    /**
     * Waits for the shell service to be bound and ready.
     *
     * @param timeoutMs Maximum time to wait in milliseconds.
     * @return true if service is connected, false on timeout.
     */
    private suspend fun waitForServiceConnection(timeoutMs: Long): Boolean {
        val startTime = System.currentTimeMillis()
        while (shellService == null && (System.currentTimeMillis() - startTime) < timeoutMs) {
            delay(50)
        }
        return shellService != null
    }

    override suspend fun execute(command: String): ShellResult = withContext(ioDispatcher) {
        if (!isReady()) {
            throw IllegalStateException("Shizuku is not ready. Current state: ${_state.value}")
        }

        // If service is null (e.g. fresh start or race condition), try to bind and wait.
        if (shellService == null) {
            bindShellService()
            val connected = lastBindError == null && waitForServiceConnection(
                if (lastBindTimedOut) SERVICE_REBIND_TIMEOUT_MS else SERVICE_BIND_TIMEOUT_MS
            )
            if (!connected) {
                val bindError = lastBindError
                lastBindTimedOut = true
                // Double-check permission status if binding fails
                updateState()
                if (!isReady()) {
                    throw IllegalStateException("Shizuku permission or state invalid during connection.")
                }
                return@withContext ShellResult(
                    exitCode = -1,
                    output = "",
                    error = bindError?.let { "Shizuku service binding failed: $it" }
                        ?: "Shizuku service binding timed out. Please ensure Shizuku is running and permission is granted."
                )
            }
        }

        serviceMutex.withLock {
            // NOTE: Avoid duplicate logging. AdbShellClientImpl already logs the command.
            // Log.d(TAG, "Executing command: $command")

            val service = shellService
            if (service != null) {
                try {
                    val result = service.executeCommand(command)
                    ShellResult(
                        exitCode = result[0].toIntOrNull() ?: -1,
                        output = result[1],
                        error = result[2]
                    )
                } catch (e: Exception) {
                    Log.e(TAG, "Command execution via service failed", e)
                    // Fallback cleanup
                    shellService = null
                    bindShellService()
                    ShellResult(
                        exitCode = -1,
                        output = "",
                        error = "Service connection lost: ${e.message}"
                    )
                }
            } else {
                ShellResult(
                    exitCode = -1,
                    output = "",
                    error = "ShellService lost unexpectedly."
                )
            }
        }
    }

    override fun executeStreaming(command: String): Flow<Result<String>> = flow {
        if (!isReady()) {
            emit(Result.failure(IllegalStateException("Shizuku is not ready")))
            return@flow
        }

        // For streaming, execute once and emit lines.
        val result = runCatching { execute(command) }
            .getOrElse { throwable ->
                emit(Result.failure(throwable))
                return@flow
            }

        if (!result.isSuccess) {
            emit(Result.failure(IllegalStateException(result.error.ifBlank { "Command failed" })))
            return@flow
        }

        result.output
            .lineSequence()
            .map { it.trimEnd() }
            .filter { it.isNotBlank() }
            .forEach { line -> emit(Result.success(line)) }
    }

    override fun openShizukuApp() {
        val intent = installedShizukuPackages()
            .firstNotNullOfOrNull { context.packageManager.getLaunchIntentForPackage(it) }
        if (intent != null) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } else {
            openShizukuInstallPage()
        }
    }

    override fun openShizukuInstallPage() {
        val intent = Intent(Intent.ACTION_VIEW, "market://details?id=$SHIZUKU_PACKAGE".toUri())
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
            .onFailure {
                val webIntent = Intent(
                    Intent.ACTION_VIEW,
                    "https://play.google.com/store/apps/details?id=$SHIZUKU_PACKAGE".toUri()
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(webIntent)
            }
    }

    companion object {
        private const val TAG = "ShizukuShellClient"
        private const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
        private const val SHIZAKO_PACKAGE = "com.churan.shizako"
        private const val PERMISSION_REQUEST_CODE = 1001

        /** Shizuku starts a new process for the service, which can take seconds on slow devices. */
        private const val SERVICE_BIND_TIMEOUT_MS = 10_000L
        private const val SERVICE_REBIND_TIMEOUT_MS = 2_000L
    }
}

