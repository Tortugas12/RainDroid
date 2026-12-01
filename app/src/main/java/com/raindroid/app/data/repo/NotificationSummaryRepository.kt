package com.raindroid.app.data.repo

import android.app.Notification
import android.content.Context
import android.service.notification.StatusBarNotification
import com.raindroid.app.data.prefs.NotificationFilterMode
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
)

/**
 * Pure filter and Privacy Mode redaction engine for notifications.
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
            .sortedByDescending { it.postTimeEpochMs }
    }
}

class NotificationSummaryRepository(
    private val context: Context,
) {
    private val _rawNotifications = MutableStateFlow<List<NotificationSummaryItem>>(emptyList())
    val rawNotifications: StateFlow<List<NotificationSummaryItem>> = _rawNotifications.asStateFlow()

    private var onUpdatedCallback: (() -> Unit)? = null

    fun setOnUpdatedCallback(callback: () -> Unit) {
        onUpdatedCallback = callback
    }

    fun onActiveNotificationsUpdated(active: Array<StatusBarNotification>?) {
        val pm = context.packageManager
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
                NotificationSummaryItem(
                    key = sbn.key,
                    packageName = sbn.packageName,
                    appLabel = appLabel,
                    title = title.ifBlank { appLabel },
                    preview = text,
                    postTimeEpochMs = sbn.postTime,
                )
            }
            .distinctBy { it.key }
            .sortedByDescending { it.postTimeEpochMs }

        _rawNotifications.value = parsed
        onUpdatedCallback?.invoke()
    }

    fun filteredSnapshot(
        privacyMode: Boolean,
        filterMode: NotificationFilterMode,
        filterPackages: Set<String>,
        limit: Int = 8,
    ): List<NotificationSummaryItem> {
        return NotificationFilterEngine.apply(
            rawItems = _rawNotifications.value,
            privacyMode = privacyMode,
            filterMode = filterMode,
            filterPackages = filterPackages,
        ).take(limit)
    }
}
