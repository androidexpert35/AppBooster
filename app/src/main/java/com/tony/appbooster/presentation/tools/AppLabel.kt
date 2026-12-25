package com.tony.appbooster.presentation.tools

import android.content.Context

/**
 * Human-readable name of an installed app.
 *
 * @param packageName Package to look up.
 * @return The app name, or [packageName] when the app is not visible or has been removed.
 */
fun Context.appLabel(packageName: String): String = runCatching {
    packageManager.getApplicationLabel(packageManager.getApplicationInfo(packageName, 0)).toString()
}.getOrNull()?.takeIf { it.isNotBlank() } ?: packageName
