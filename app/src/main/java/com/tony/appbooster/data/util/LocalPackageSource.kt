package com.tony.appbooster.data.util

import android.content.Context
import android.content.Intent
import android.os.Process
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Package information available to this app without privileged shell access.
 *
 * @property context Application context used to reach the PackageManager.
 */
@Singleton
class LocalPackageSource @Inject constructor(
    @param:ApplicationContext private val context: Context
) {

    /** Android user (profile) this app runs in; 0 for the device owner. */
    fun currentUserId(): Int = Process.myUid() / UIDS_PER_USER

    /**
     * Lists the apps that have a launcher icon.
     *
     * Relies on the MAIN/LAUNCHER `<queries>` entry in the manifest, so it does not need the
     * Play-restricted QUERY_ALL_PACKAGES permission.
     */
    fun launchablePackages(): List<String> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return context.packageManager.queryIntentActivities(intent, 0)
            .map { it.activityInfo.packageName }
            .distinct()
    }

    private companion object {
        /** Mirrors the hidden `UserHandle.PER_USER_RANGE`. */
        const val UIDS_PER_USER = 100_000
    }
}
