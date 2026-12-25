package com.tony.appbooster.presentation.worker

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.ForegroundInfo
import com.tony.appbooster.R
import com.tony.appbooster.presentation.activity.MainActivity
import kotlin.math.roundToInt

/**
 * Builds and manages the foreground notification used by long-running WorkManager jobs.
 *
 * Business purpose:
 * - Provides a single, consistent notification style for "analysis" and "optimization" workers.
 * - Avoids duplicated notification/channel code across workers.
 * - Centralizes Stop-action wiring through [OptimizationWorkerStopReceiver].
 */
object WorkForegroundNotificationHelper {

    /**
     * Ensures the foreground notification channel exists.
     *
     * @param context Context used to register the notification channel.
     */
    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val channel = NotificationChannel(
            NOTIFICATION_CHANNEL_ID,
            context.getString(R.string.optimization_notification_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = context.getString(R.string.optimization_notification_channel_description)
        }

        manager.createNotificationChannel(channel)
    }

    /**
     * Creates a [ForegroundInfo] configured for WorkManager foreground execution.
     *
     * @param context Context used to resolve resources.
     * @param workId WorkManager work id used for the Stop action.
     * @param currentLabel Optional label to show as the notification content text.
     * @param progressPercent Optional 0..100 progress value.
     * @param progressCurrent Optional current step index (e.g., processed apps).
     * @param progressTotal Optional total steps.
     * @return [ForegroundInfo] ready to be passed to `setForeground()`.
     */
    fun createForegroundInfo(
        context: Context,
        workId: String,
        currentLabel: String?,
        progressPercent: Int? = null,
        progressCurrent: Int? = null,
        progressTotal: Int? = null
    ): ForegroundInfo {
        val notification = buildNotification(
            context = context,
            workId = workId,
            currentLabel = currentLabel,
            progressPercent = progressPercent,
            progressCurrent = progressCurrent,
            progressTotal = progressTotal
        )

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(
                NOTIFICATION_ID,
                notification,
                android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            ForegroundInfo(NOTIFICATION_ID, notification)
        }
    }

    /**
     * Builds the notification used for long running work.
     *
     * @param context Context used to resolve strings and create intents.
     * @param workId WorkManager work id used by the Stop action receiver.
     * @param currentLabel Optional label shown as notification content.
     * @param progressPercent Optional 0..100 progress value.
     * @param progressCurrent Optional current step index.
     * @param progressTotal Optional total steps.
     */
    fun buildNotification(
        context: Context,
        workId: String,
        currentLabel: String?,
        progressPercent: Int? = null,
        progressCurrent: Int? = null,
        progressTotal: Int? = null
    ): Notification {
        val title = context.getString(R.string.app_name)

        val progressPrefix = when {
            progressPercent != null -> "${progressPercent.coerceIn(0, 100)}%"
            progressCurrent != null && progressTotal != null && progressTotal > 0 -> "$progressCurrent/$progressTotal"
            else -> null
        }

        val baseText = currentLabel?.takeIf { it.isNotBlank() }
            ?: context.getString(R.string.optimization_notification_preparing)

        val contentText = progressPrefix?.let { "$it • $baseText" } ?: baseText

        val contentIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(context, OptimizationWorkerStopReceiver::class.java)
            .putExtra(OptimizationWorkerStopReceiver.EXTRA_WORK_ID, workId)

        val stopPendingIntent = PendingIntent.getBroadcast(
            context,
            0,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(contentText)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(contentIntent)
            .addAction(
                NotificationCompat.Action(
                    0,
                    context.getString(R.string.optimization_notification_stop),
                    stopPendingIntent
                )
            )

        // Determinate progress bar when we have a usable percentage.
        // Note: Notification progress bars are not shown in all OEM skins, but it's the standard API.
        progressPercent?.let { percent ->
            builder.setProgress(100, percent.coerceIn(0, 100), false)
        }

        // If we do NOT have a percent but we do have current/total, we can still render a percent.
        if (progressPercent == null && progressCurrent != null && progressTotal != null && progressTotal > 0) {
            val derivedPercent = ((progressCurrent.toFloat() / progressTotal.toFloat()) * 100f).roundToInt()
                .coerceIn(0, 100)
            builder.setProgress(100, derivedPercent, false)
        }

        return builder.build()
    }

    /**
     * Tells the user that a run has finished, on its own channel so it can be silenced separately.
     * Does nothing when notifications are not allowed.
     *
     * @param context Context used to post the notification.
     * @param optimizedCount Apps compiled in the run.
     */
    fun notifyDone(context: Context, optimizedCount: Int) {
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return

        manager.createNotificationChannel(
            NotificationChannel(
                DONE_CHANNEL_ID,
                context.getString(R.string.done_notification_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            )
        )
        val openApp = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, DONE_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(context.getString(R.string.done_notification_title))
            .setContentText(
                context.resources.getQuantityString(R.plurals.done_notification_text, optimizedCount, optimizedCount)
            )
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .build()
        try {
            manager.notify(DONE_NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
            // Permission revoked in the meantime: the result is still visible in the app.
        }
    }

    private const val NOTIFICATION_CHANNEL_ID = "optimization"
    private const val DONE_CHANNEL_ID = "optimization_done"
    private const val DONE_NOTIFICATION_ID = 1002
    private const val NOTIFICATION_ID = 1001
}
