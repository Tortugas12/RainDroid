package com.raindroid.app.ui.onboarding

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.raindroid.app.core.design.RainDroidIcons
import com.raindroid.app.core.design.SurfaceStyle
import com.raindroid.app.core.ui.RainCard

data class PermissionAuditSnapshot(
    val notificationListenerGranted: Boolean,
    val calendarGranted: Boolean,
    val coarseLocationGranted: Boolean,
) {
    val coreMissingCount: Int
        get() = listOf(!notificationListenerGranted, !calendarGranted).count { it }
}

fun readPermissionAudit(context: Context): PermissionAuditSnapshot {
    val enabledListeners = NotificationManagerCompat.getEnabledListenerPackages(context)
    val notifGranted = context.packageName in enabledListeners
    val calGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) ==
        PackageManager.PERMISSION_GRANTED
    val locGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED
    return PermissionAuditSnapshot(
        notificationListenerGranted = notifGranted,
        calendarGranted = calGranted,
        coarseLocationGranted = locGranted,
    )
}

@Composable
fun PermissionChecklistDialog(
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var refreshTick by remember { mutableIntStateOf(0) }
    val audit = remember(refreshTick) { readPermissionAudit(context) }

    val calendarLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { refreshTick++ }

    val locationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { refreshTick++ }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = "Permissions Setup Checklist") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Grant only the integrations you use. RainDroid works offline and never uploads personal data.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                PermissionRowCard(
                    iconRes = RainDroidIcons.Notifications,
                    title = "Media & Notification Access",
                    detail = "Powers live Media Player sessions, track progress, and Notification summaries.",
                    granted = audit.notificationListenerGranted,
                    actionLabel = "Open Access",
                    onAction = {
                        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                        runCatching { context.startActivity(intent) }
                        refreshTick++
                    },
                )

                PermissionRowCard(
                    iconRes = RainDroidIcons.Calendar,
                    title = "Calendar Access",
                    detail = "Displays upcoming agenda and interactive Month Calendar inside Smart Folders.",
                    granted = audit.calendarGranted,
                    actionLabel = "Grant",
                    onAction = { calendarLauncher.launch(Manifest.permission.READ_CALENDAR) },
                )

                PermissionRowCard(
                    iconRes = RainDroidIcons.WeatherPartly,
                    title = "Coarse Location (Optional)",
                    detail = "Optional local weather coordinates. Manual city/ZIP search works without this.",
                    granted = audit.coarseLocationGranted,
                    actionLabel = "Grant",
                    onAction = { locationLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION) },
                )
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text(text = "Done")
            }
        },
        dismissButton = {
            TextButton(onClick = { refreshTick++ }) {
                Text(text = "Refresh Status")
            }
        },
    )
}

@Composable
private fun PermissionRowCard(
    iconRes: Int,
    title: String,
    detail: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit,
) {
    RainCard(
        surfaceStyle = SurfaceStyle.SOLID_CARD,
        cornerRadius = 14.dp,
        contentPadding = 12.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(if (granted) RainDroidIcons.Check else iconRes),
                contentDescription = null,
                tint = if (granted) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleSmall)
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            if (granted) {
                Text(
                    text = "Active",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                )
            } else {
                OutlinedButton(onClick = onAction) {
                    Text(text = actionLabel)
                }
            }
        }
    }
}
