package com.raindroid.app.ui.popup

import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.raindroid.app.core.design.RainDroidIcons
import com.raindroid.app.core.design.SurfaceStyle
import com.raindroid.app.core.ui.RainCard
import com.raindroid.app.core.ui.RainEmptyState
import com.raindroid.app.data.prefs.AppPreferencesSnapshot
import com.raindroid.app.data.repo.NotificationAppGroup
import com.raindroid.app.data.repo.NotificationFilterEngine
import com.raindroid.app.data.repo.NotificationSummaryItem
import com.raindroid.app.di.AppContainer
import com.raindroid.app.widget.WidgetBitmapMemory
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
internal fun NotificationsDetailPanel(
    container: AppContainer,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val prefs by container.preferencesRepository.preferencesFlow.collectAsState(initial = AppPreferencesSnapshot())
    val diagnostic by container.activeMediaSessionRegistry.diagnosticState.collectAsState()
    val rawNotifications by container.notificationSummaryRepository.rawNotifications.collectAsState()
    val groups = remember(
        rawNotifications,
        prefs.privacyModeEnabled,
        prefs.notificationFilterMode,
        prefs.notificationFilterPackages,
    ) {
        val filtered = NotificationFilterEngine.apply(
            rawItems = rawNotifications,
            privacyMode = prefs.privacyModeEnabled,
            filterMode = prefs.notificationFilterMode,
            filterPackages = prefs.notificationFilterPackages,
        )
        NotificationFilterEngine.groupByApp(filtered)
    }
    var expandedPackages by rememberSaveable { mutableStateOf(emptyList<String>()) }

    if (!diagnostic.listenerConnected) {
        RainEmptyState(
            iconRes = RainDroidIcons.Notifications,
            title = "Notification Listener disconnected",
            message = "Enable RainDroid Notification Access so active alerts appear here.",
            primaryActionLabel = "Enable Notification Access",
            onPrimaryAction = {
                runCatching {
                    context.startActivity(
                        Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                }
                onDismiss()
            },
        )
    } else if (groups.isEmpty()) {
        RainEmptyState(
            iconRes = RainDroidIcons.Notifications,
            title = "All caught up",
            message = "No active notifications match your filter rules.",
        )
    } else {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            groups.forEach { group ->
                key(group.packageName) {
                    val isExpanded = group.packageName in expandedPackages
                    NotificationGroupCard(
                        group = group,
                        isExpanded = isExpanded,
                        onToggleExpand = {
                            expandedPackages = if (isExpanded) {
                                expandedPackages - group.packageName
                            } else {
                                expandedPackages + group.packageName
                            }
                        },
                        onDismissGroup = {
                            val keys = group.clearableKeys
                            if (keys.isNotEmpty() && container.notificationSummaryRepository.dismissNotifications(keys)) {
                                container.widgetSyncCoordinator.requestRefresh("notif_group_cleared", debounceMs = 0L)
                            }
                        },
                        onDismissItem = { item ->
                            if (item.isClearable && container.notificationSummaryRepository.dismissNotification(item.key)) {
                                container.widgetSyncCoordinator.requestRefresh("notif_item_cleared", debounceMs = 0L)
                            }
                        },
                        onOpenItem = { item ->
                            val shouldAutoCancel = item.isAutoCancel && item.isClearable
                            val launched = container.notificationSummaryRepository.launchNotification(
                                key = item.key,
                                packageName = item.packageName,
                                senderContext = context,
                                autoCancel = shouldAutoCancel,
                                fallbackLaunch = { pkg -> container.appLauncherRepository.launchApp(pkg) },
                            )
                            if (launched && shouldAutoCancel) {
                                container.widgetSyncCoordinator.requestRefresh("notif_opened_auto_cancel", debounceMs = 0L)
                            }
                            onDismiss()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun NotificationGroupCard(
    group: NotificationAppGroup,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onDismissGroup: () -> Unit,
    onDismissItem: (NotificationSummaryItem) -> Unit,
    onOpenItem: (NotificationSummaryItem) -> Unit,
) {
    val context = LocalContext.current
    val locale = LocalLocale.current.platformLocale
    val timeFormatter = remember(locale) { DateTimeFormatter.ofPattern("h:mm a", locale) }
    val appIcon = remember(group.packageName) {
        WidgetBitmapMemory.renderAppIconBitmap(context, group.packageName, sizePx = 96)
    }
    val groupDismissState = rememberSwipeToDismissBoxState()

    SwipeToDismissBox(
        state = groupDismissState,
        enableDismissFromStartToEnd = group.hasClearable,
        enableDismissFromEndToStart = group.hasClearable,
        onDismiss = { onDismissGroup() },
        backgroundContent = { SwipeClearBackground(direction = groupDismissState.dismissDirection, cornerRadiusDp = 16.dp) },
    ) {
        RainCard(surfaceStyle = SurfaceStyle.SOLID_CARD, contentPadding = 12.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.size(36.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (appIcon != null) {
                            Image(
                                bitmap = appIcon.asImageBitmap(),
                                contentDescription = group.appLabel,
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(RoundedCornerShape(7.dp)),
                            )
                        } else {
                            Icon(
                                painter = painterResource(RainDroidIcons.Notifications),
                                contentDescription = group.appLabel,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = group.appLabel,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                            ) {
                                Text(
                                    text = NotificationFilterEngine.formatBadgeCount(group.count),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                )
                            }
                        }
                        Text(
                            text = Instant.ofEpochMilli(group.latestPostTimeEpochMs)
                                .atZone(ZoneId.systemDefault())
                                .format(timeFormatter),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (!isExpanded) {
                        val latest = group.latestItem
                        val summaryLine = latest.preview.ifBlank { latest.title }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = summaryLine,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Icon(
                    painter = painterResource(if (isExpanded) RainDroidIcons.ArrowUp else RainDroidIcons.ArrowDown),
                    contentDescription = if (isExpanded) "Collapse ${group.appLabel}" else "Expand ${group.appLabel}",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
            }

            AnimatedVisibility(visible = isExpanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                ) {
                    group.items.forEach { item ->
                        key(item.key) {
                            HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                            NotificationChildRow(
                                item = item,
                                timeText = Instant.ofEpochMilli(item.postTimeEpochMs)
                                    .atZone(ZoneId.systemDefault())
                                    .format(timeFormatter),
                                onOpen = { onOpenItem(item) },
                                onDismiss = { onDismissItem(item) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationChildRow(
    item: NotificationSummaryItem,
    timeText: String,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
) {
    val itemDismissState = rememberSwipeToDismissBoxState()
    SwipeToDismissBox(
        state = itemDismissState,
        enableDismissFromStartToEnd = item.isClearable,
        enableDismissFromEndToStart = item.isClearable,
        onDismiss = { onDismiss() },
        backgroundContent = { SwipeClearBackground(direction = itemDismissState.dismissDirection, cornerRadiusDp = 8.dp) },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .clickable(onClick = onOpen)
                .padding(horizontal = 8.dp, vertical = 6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = timeText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (item.preview.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = item.preview,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun SwipeClearBackground(
    direction: SwipeToDismissBoxValue,
    cornerRadiusDp: androidx.compose.ui.unit.Dp = 16.dp,
) {
    if (direction == SwipeToDismissBoxValue.Settled) {
        Box(modifier = Modifier.fillMaxSize())
        return
    }
    val alignment = when (direction) {
        SwipeToDismissBoxValue.StartToEnd -> Alignment.CenterStart
        else -> Alignment.CenterEnd
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(cornerRadiusDp))
            .background(MaterialTheme.colorScheme.errorContainer)
            .padding(horizontal = 16.dp),
        contentAlignment = alignment,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                painter = painterResource(RainDroidIcons.Delete),
                contentDescription = "Clear",
                tint = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = "Clear",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
        }
    }
}
