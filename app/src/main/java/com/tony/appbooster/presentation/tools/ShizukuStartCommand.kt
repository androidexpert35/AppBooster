package com.tony.appbooster.presentation.tools

import android.content.pm.PackageManager
import java.io.File

private const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
private const val STARTER_LIBRARY = "libshizuku.so"

/** Start script written by Shizuku up to 13.5; later versions no longer create it. */
internal const val LEGACY_START_COMMAND = "adb shell sh /sdcard/Android/data/$SHIZUKU_PACKAGE/start.sh"

/**
 * Command that starts the installed Shizuku from a computer.
 *
 * The path differs on every phone and changes when Shizuku is updated, so it is looked up each time.
 *
 * @param packageManager Used to find where Shizuku is installed.
 * @return The full `adb` command.
 */
internal fun shizukuStartCommand(packageManager: PackageManager): String = runCatching {
    shizukuStartCommand(packageManager.getApplicationInfo(SHIZUKU_PACKAGE, 0).nativeLibraryDir)
}.getOrDefault(LEGACY_START_COMMAND)

/**
 * @param nativeLibraryDir Folder with the native libraries of Shizuku.
 * @return The command for the starter in that folder, or [LEGACY_START_COMMAND] when it is missing.
 */
internal fun shizukuStartCommand(nativeLibraryDir: String): String =
    if (File(nativeLibraryDir, STARTER_LIBRARY).exists()) "adb shell $nativeLibraryDir/$STARTER_LIBRARY"
    else LEGACY_START_COMMAND
