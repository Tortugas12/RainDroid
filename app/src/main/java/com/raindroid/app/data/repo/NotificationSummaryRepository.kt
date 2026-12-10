package com.raindroid.app.data.repo

import android.app.ActivityOptions
import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.os.Build
import android.service.notification.StatusBarNotification
import com.raindroid.app.data.prefs.NotificationFilterMode
import com.raindroid.app.media.RainNotificationListenerService
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class NotificationSummaryItem(
    val key: String,
    val packageName: String,
    val appLabel: String,
    val title: String,
    val preview: String,
    val postTimeEpochMs: Long,
    val isRedacted: Boolean = false,
    val isClearable: Boolean = true,
    val shadeRank: Int = Int.MAX_VALUE,
    val isAutoCancel: Boolean = false,
)

data class NotificationAppGroup(
    val packageName: String,
    val appLabel: String,
    val items: List<NotificationSummaryItem>,
    val latestPostTimeEpochMs: Long,
    val bestShadeRank: Int = Int.MAX_VALUE,
) {
    val count: Int get() = items.size
    val latestItem: NotificationSummaryItem get() = items.first()
    val clearableKeys: List<String> get() = items.filter { it.isClearable }.map { it.key }
    val hasClearable: Boolean get() = items.any { it.isClearable }
}

/**
 * Pure filter, grouping, badge formatting, and Privacy Mode redaction engine for notifications.
 */
object NotificationFilterEngine {
    fun apply(
        rawItems: List<NotificationSummaryItem>,
        privacyMode: Boolean,
        filterMode: NotificationFilterMode,
        filterPackages: Set<String>,
    ): List<NotificationSummaryItem> {
        return rawItems
            .filter { item ->
                when (filterMode) {
                    NotificationFilterMode.ALLOW_ALL_EXCEPT_BLOCKED -> item.packageName !in filterPackages
                    NotificationFilterMode.ONLY_ALLOWED -> filterPackages.isEmpty() || item.packageName in filterPackages
                }
            }
            .map { item ->
                if (privacyMode) {
                    item.copy(
                        title = item.appLabel,
                        preview = "Notification content hidden (Privacy Mode)",
                        isRedacted = true,
                    )
                } else {
                    item
                }
            }
            .sortedWith(
                compareBy<NotificationSummaryItem> { it.shadeRank }
                    .thenByDescending { it.postTimeEpochMs },
            )
    }

    fun groupByApp(items: List<NotificationSummaryItem>): List<NotificationAppGroup> {
        if (items.isEmpty()) return emptyList()
        return items
            .groupBy { it.packageName }
            .map { (pkg, pkgItems) ->
                val sorted = pkgItems.sortedWith(
                    compareBy<NotificationSummaryItem> { it.shadeRank }
                        .thenByDescending { it.postTimeEpochMs },
                )
                val latest = sorted.first()
                NotificationAppGroup(
                    packageName = pkg,
                    appLabel = latest.appLabel,
                    items = sorted,
                    latestPostTimeEpochMs = sorted.maxOf { it.postTimeEpochMs },
                    bestShadeRank = sorted.minOf { it.shadeRank },
                )
            }
            .sortedWith(
                compareBy<NotificationAppGroup> { it.bestShadeRank }
                    .thenByDescending { it.latestPostTimeEpochMs }
                    .thenBy { it.packageName },
            )
    }

    fun formatBadgeCount(count: Int): String = when {
        count <= 0 -> "0"
        count > 99 -> "99+"
        else -> count.toString()
    }
}

class NotificationSummaryRepository(
    private val context: Context,
) {
    private val _rawNotifications = MutableStateFlow<List<NotificationSummaryItem>>(emptyList())
    val rawNotifications: StateFlow<List<NotificationSummaryItem>> = _rawNotifications.asStateFlow()

    private val contentIntents = ConcurrentHashMap<String, PendingIntent>()
    private var onUpdatedCallback: (() -> Unit)? = null

    fun setOnUpdatedCallback(callback: () -> Unit) {
        onUpdatedCallback = callback
    }

    fun onActiveNotificationsUpdated(
        active: Array<StatusBarNotification>?,
        rankingMap: android.service.notification.NotificationListenerService.RankingMap? = null,
    ) {
        val pm = context.packageManager
        val activeIntents = HashMap<String, PendingIntent>()
        val ranking = android.service.notification.NotificationListenerService.Ranking()
        val parsed = active.orEmpty()
            .filter { sbn ->
                val flags = sbn.notification.flags
                val isGroupSummary = (flags and Notification.FLAG_GROUP_SUMMARY) != 0
                val isOngoing = (flags and Notification.FLAG_ONGOING_EVENT) != 0
                val isTransport = sbn.notification.category == Notification.CATEGORY_TRANSPORT
                !isGroupSummary && !isOngoing && !isTransport && sbn.packageName != context.packageName
            }
            .map { sbn ->
                val extras = sbn.notification.extras
                val appLabel = runCatching {
                    val info = pm.getApplicationInfo(sbn.packageName, 0)
                    pm.getApplicationLabel(info).toString()
                }.getOrDefault(sbn.packageName)
                val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
                val text = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
                sbn.notification.contentIntent?.let { pi ->
                    activeIntents[sbn.key] = pi
                }
                val rank = if (rankingMap != null && rankingMap.getRanking(sbn.key, ranking)) {
                    ranking.rank
                } else {
                    Int.MAX_VALUE
                }
                val isAutoCancel = (sbn.notification.flags and Notification.FLAG_AUTO_CANCEL) != 0
                NotificationSummaryItem(
                    key = sbn.key,
                    packageName = sbn.packageName,
                    appLabel = appLabel,
                    title = title.ifBlank { appLabel },
                    preview = text,
                    postTimeEpochMs = sbn.postTime,
                    isClearable = sbn.isClearable,
                    shadeRank = rank,
                    isAutoCancel = isAutoCancel,
                )
            }
            .distinctBy { it.key }
            .sortedWith(
                compareBy<NotificationSummaryItem> { it.shadeRank }
                    .thenByDescending { it.postTimeEpochMs },
            )

        contentIntents.clear()
        contentIntents.putAll(activeIntents)
        _rawNotifications.value = parsed
        onUpdatedCallback?.invoke()
    }

    fun filteredSnapshot(
        privacyMode: Boolean,
        filterMode: NotificationFilterMode,
        filterPackages: Set<String>,
        limit: Int = 100,
    ): List<NotificationSummaryItem> {
        return NotificationFilterEngine.apply(
            rawItems = _rawNotifications.value,
            privacyMode = privacyMode,
            filterMode = filterMode,
            filterPackages = filterPackages,
        ).take(limit)
    }

    fun groupedSnapshot(
        privacyMode: Boolean,
        filterMode: NotificationFilterMode,
        filterPackages: Set<String>,
    ): List<NotificationAppGroup> {
        return NotificationFilterEngine.groupByApp(
            filteredSnapshot(
                privacyMode = privacyMode,
                filterMode = filterMode,
                filterPackages = filterPackages,
                limit = 100,
            ),
        )
    }

    /**
     * Fires the notification's exact PendingIntent deep-link with Android 14-17 Background Activity
     * Launch (BAL) opt-in from the foreground sender context, falling back to launching the source
     * app's main activity. Auto-cancels clearable FLAG_AUTO_CANCEL notifications when [autoCancel] is true.
     */
    fun launchNotification(
        key: String,
        packageName: String,
        senderContext: Context = context,
        autoCancel: Boolean = false,
        fallbackLaunch: (String) -> Boolean,
    ): Boolean {
        val pending = contentIntents[key]
        val sentPending = if (pending != null) {
            sendPendingIntentWithBalOptIn(senderContext, pending)
        } else {
            false
        }
        val launched = sentPending || fallbackLaunch(packageName)
        if (launched && autoCancel) {
            dismissNotification(key)
        }
        return launched
    }

    private fun sendPendingIntentWithBalOptIn(
        senderContext: Context,
        pending: PendingIntent,
    ): Boolean = runCatching {
        if (Build.VERSION.SDK_INT >= 36) {
            val options = ActivityOptions.makeBasic()
                .setPendingIntentBackgroundActivityStartMode(
                    ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOW_IF_VISIBLE,
                )
                .toBundle()
            pending.send(senderContext, 0, null, null, null, null, options)
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            @Suppress("DEPRECATION")
            val options = ActivityOptions.makeBasic()
                .setPendingIntentBackgroundActivityStartMode(
                    ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED,
                )
                .toBundle()
            pending.send(senderContext, 0, null, null, null, null, options)
        } else {
            pending.send()
        }
        true
    }.getOrDefault(false)

    /**
     * Clears a single clearable notification from Android and optimistically removes it locally.
     */
    fun dismissNotification(key: String): Boolean {
        val target = _rawNotifications.value.firstOrNull { it.key == key }
        if (target != null && !target.isClearable) return false
        val cancelled = RainNotificationListenerService.cancelNotificationByKey(key)
        if (cancelled) {
            contentIntents.remove(key)
            _rawNotifications.value = _rawNotifications.value.filterNot { it.key == key }
            onUpdatedCallback?.invoke()
        }
        return cancelled
    }

    /**
     * Clears multiple clearable notifications from Android in one batch and optimistically removes them locally.
     */
    fun dismissNotifications(keys: Collection<String>): Boolean {
        val current = _rawNotifications.value
        val clearableSet = current.filter { it.isClearable }.map { it.key }.toSet()
        val eligibleKeys = keys.filter { it in clearableSet }.distinct()
        if (eligibleKeys.isEmpty()) return false
        val cancelled = RainNotificationListenerService.cancelNotificationsByKeys(eligibleKeys)
        if (cancelled) {
            val removed = eligibleKeys.toSet()
            removed.forEach { contentIntents.remove(it) }
            _rawNotifications.value = current.filterNot { it.key in removed }
            onUpdatedCallback?.invoke()
        }
        return cancelled
    }
}
