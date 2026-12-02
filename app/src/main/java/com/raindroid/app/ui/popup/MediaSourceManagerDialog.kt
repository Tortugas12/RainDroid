package com.raindroid.app.ui.popup

import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.raindroid.app.core.design.RainDroidIcons
import com.raindroid.app.data.prefs.AppPreferencesSnapshot
import com.raindroid.app.di.AppContainer
import com.raindroid.app.media.InstalledMediaApp
import com.raindroid.app.media.RainNotificationListenerService
import kotlinx.coroutines.launch

/**
 * Compact 1-tap Listener Health & Rebind indicator chip shared by MediaHubPopupActivity and SettingsScreen.
 * Shows:
 * - "Listener Connected" (emerald)
 * - "Rebinding..." (amber)
 * - "Grant Access" (opens Notification Listener settings)
 * Plus a 1-tap Reconnect Listener action calling RainNotificationListenerService.forceRebind(context).
 */
@Composable
fun ListenerHealthStatusRow(
    listenerConnected: Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val hasPermission = remember(listenerConnected) {
        RainNotificationListenerService.isPermissionGranted(context)
    }
    var rebindClicked by remember { mutableStateOf(false) }

    val (dotColor, statusText) = when {
        listenerConnected -> Color(0xFF10B981) to "Listener Connected"
        hasPermission && (RainNotificationListenerService.isRebinding || rebindClicked) ->
            Color(0xFFF59E0B) to "Rebinding..."
        hasPermission -> Color(0xFFF59E0B) to "Listener Paused"
        else -> Color(0xFFEF4444) to "Grant Access"
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = dotColor.copy(alpha = 0.14f),
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = BorderStroke(1.dp, dotColor.copy(alpha = 0.45f)),
            modifier = Modifier.clickable {
                if (!hasPermission) {
                    runCatching {
                        context.startActivity(
                            Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    }
                } else {
                    rebindClicked = true
                    RainNotificationListenerService.forceRebind(context)
                    Toast.makeText(context, "Reconnecting Media Listener…", Toast.LENGTH_SHORT).show()
                }
            },
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(dotColor),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }

        TextButton(
            onClick = {
                if (!hasPermission) {
                    runCatching {
                        context.startActivity(
                            Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    }
                } else {
                    rebindClicked = true
                    RainNotificationListenerService.forceRebind(context)
                    Toast.makeText(context, "Forcing listener rebind…", Toast.LENGTH_SHORT).show()
                }
            },
        ) {
            Icon(
                painter = painterResource(RainDroidIcons.Refresh),
                contentDescription = null,
                modifier = Modifier.size(14.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(text = if (hasPermission) "Reconnect Listener" else "Open Settings")
        }
    }
}

/**
 * Manual Media Source Manager dialog allowing users to:
 * - Remove (×) any source (adds to hiddenMediaPackages, removes from pinnedMediaPackages)
 * - Reorder sources via Up/Down buttons
 * - Add any launchable installed app via searchable picker (+ Add Source)
 */
@Composable
fun MediaSourceManagerDialog(
    container: AppContainer,
    prefs: AppPreferencesSnapshot,
    currentSources: List<InstalledMediaApp>,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val installedApps by container.appLauncherRepository.installedApps.collectAsState()
    var showAddPicker by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    LaunchedEffect(showAddPicker) {
        if (showAddPicker && installedApps.isEmpty()) {
            container.appLauncherRepository.loadInstalledApps()
        }
    }

    val currentOrderPackages = remember(currentSources) {
        currentSources.map { it.packageName }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(text = if (showAddPicker) "Add Media Source" else "Manage Media Sources")
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (!showAddPicker) {
                    Text(
                        text = "Reorder, hide, or manually pin any installed app to your Media Hub.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = { showAddPicker = true },
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                painter = painterResource(RainDroidIcons.Add),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(text = "Add Source")
                        }
                        if (prefs.hiddenMediaPackages.isNotEmpty()) {
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        container.preferencesRepository.update { cur ->
                                            cur.copy(hiddenMediaPackages = emptySet())
                                        }
                                    }
                                },
                            ) {
                                Text(text = "Restore (${prefs.hiddenMediaPackages.size})")
                            }
                        }
                    }

                    if (currentSources.isEmpty()) {
                        Text(
                            text = "No sources active. Tap Add Source above to choose any installed audio app.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 300.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            itemsIndexed(currentSources, key = { _, app -> app.packageName }) { idx, app ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = app.displayName,
                                            style = MaterialTheme.typography.bodyMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = app.packageName,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    IconButton(
                                        enabled = idx > 0,
                                        onClick = {
                                            val nextOrder = currentOrderPackages.toMutableList()
                                            val moved = nextOrder.removeAt(idx)
                                            nextOrder.add(idx - 1, moved)
                                            scope.launch {
                                                container.preferencesRepository.update { cur ->
                                                    cur.copy(pinnedMediaPackages = nextOrder)
                                                }
                                            }
                                        },
                                        modifier = Modifier.size(30.dp),
                                    ) {
                                        Icon(
                                            painter = painterResource(RainDroidIcons.ArrowUp),
                                            contentDescription = "Move up",
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                    IconButton(
                                        enabled = idx < currentSources.lastIndex,
                                        onClick = {
                                            val nextOrder = currentOrderPackages.toMutableList()
                                            val moved = nextOrder.removeAt(idx)
                                            nextOrder.add(idx + 1, moved)
                                            scope.launch {
                                                container.preferencesRepository.update { cur ->
                                                    cur.copy(pinnedMediaPackages = nextOrder)
                                                }
                                            }
                                        },
                                        modifier = Modifier.size(30.dp),
                                    ) {
                                        Icon(
                                            painter = painterResource(RainDroidIcons.ArrowDown),
                                            contentDescription = "Move down",
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            scope.launch {
                                                container.preferencesRepository.update { cur ->
                                                    cur.copy(
                                                        pinnedMediaPackages = cur.pinnedMediaPackages.filterNot { it == app.packageName },
                                                        customMediaPackages = cur.customMediaPackages - app.packageName,
                                                        hiddenMediaPackages = cur.hiddenMediaPackages + app.packageName,
                                                    )
                                                }
                                            }
                                        },
                                        modifier = Modifier.size(30.dp),
                                    ) {
                                        Icon(
                                            painter = painterResource(RainDroidIcons.Close),
                                            contentDescription = "Remove source",
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text(text = "Search installed apps (${installedApps.size})…") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    val filtered = remember(installedApps, searchQuery, currentOrderPackages) {
                        val base = if (searchQuery.isBlank()) {
                            installedApps
                        } else {
                            installedApps.filter {
                                it.label.contains(searchQuery, ignoreCase = true) ||
                                    it.packageName.contains(searchQuery, ignoreCase = true)
                            }
                        }
                        base.filterNot { it.packageName in currentOrderPackages }
                    }
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 300.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        items(filtered, key = { it.packageName }) { app ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = app.label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = app.packageName,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                TextButton(
                                    onClick = {
                                        scope.launch {
                                            container.preferencesRepository.update { cur ->
                                                val basePinned = cur.pinnedMediaPackages.ifEmpty { currentOrderPackages }
                                                val nextPinned = (basePinned + app.packageName).distinct()
                                                cur.copy(
                                                    pinnedMediaPackages = nextPinned,
                                                    customMediaPackages = cur.customMediaPackages + app.packageName,
                                                    hiddenMediaPackages = cur.hiddenMediaPackages - app.packageName,
                                                )
                                            }
                                        }
                                        showAddPicker = false
                                        searchQuery = ""
                                    },
                                ) {
                                    Text(text = "Add")
                                }
                            }
                        }
                    }
                    TextButton(onClick = { showAddPicker = false }) {
                        Text(text = "Back to Sources")
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text(text = "Done")
            }
        },
    )
}
