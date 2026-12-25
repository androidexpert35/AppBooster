package com.tony.appbooster.presentation.permission

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import com.tony.appbooster.presentation.ui.theme.DesignScale
import androidx.compose.ui.res.stringResource
import com.tony.appbooster.R

/**
 * Explains why notification permission is requested.
 *
 * The business purpose is to build user trust: the optimization runs in the foreground
 * and needs a notification to stay alive in background and to provide a Stop action.
 *
 * @param onConfirm Invoked when the user agrees to grant the permission.
 * @param onDismiss Invoked when the user declines; optimization will continue in-app only.
 */
@Composable
fun NotificationPermissionRationaleDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            // Dialogs restore the system density, so each slot needs the design scale again.
            DesignScale {
                Text(
                    text = stringResource(R.string.notification_permission_rationale_title),
                    style = MaterialTheme.typography.titleLarge
                )
            }
        },
        text = {
            DesignScale {
                Text(
                    text = stringResource(R.string.notification_permission_rationale_message),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        },
        confirmButton = {
            DesignScale {
                TextButton(onClick = onConfirm) { Text(stringResource(R.string.action_allow)) }
            }
        },
        dismissButton = {
            DesignScale {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_not_now)) }
            }
        }
    )
}
