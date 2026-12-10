package com.raindroid.app.media

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationManagerCompat
import com.raindroid.app.RainDroidApplication

/**
 * Unified Notification + Media Session listener (declared android:exported="true" in AndroidManifest.xml).
 * Supports automatic rebind on startup, 1-tap forceRebind (with 1.5s PackageManager component toggle fallback),
 * dual 300ms + 900ms post-command session sync with AudioManager.isMusicActive reconciliation, and immediate
 * un-debounced Glance updates for active media widgets.
 */
class RainNotificationListenerService : NotificationListenerService() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var mediaSessionManager: MediaSessionManager? = null
    private var serviceEventObserver: SystemVolumeObserver? = null

    private val activeSessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        handleControllersChanged(controllers)
    }

    private val postCommandSyncRunnable = Runnable {
        refreshActiveSessions()
        syncNotificationsNow()
        appContainerOrNull()?.let { container ->
            container.activeMediaSessionRegistry.reconcileAudioManagerTruth()
            container.widgetSyncCoordinator.requestImmediateMediaRefresh("post_command_sync_300ms")
        }
    }

    private val followUpSyncRunnable = Runnable {
        refreshActiveSessions()
        syncNotificationsNow()
        appContainerOrNull()?.let { container ->
            container.activeMediaSessionRegistry.reconcileAudioManagerTruth()
            container.widgetSyncCoordinator.requestImmediateMediaRefresh("post_command_sync_900ms")
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        activeInstance = this
        isRebinding = false
        val container = appContainerOrNull() ?: return
        container.activeMediaSessionRegistry.setListenerConnected(true)

        serviceEventObserver = SystemVolumeObserver(
            context = applicationContext,
            onScreenStateChanged = { _ -> },
            onVolumeChanged = {
                container.systemVolumeObserver.refreshVolume()
                container.widgetSyncCoordinator.requestImmediateMediaRefresh("volume_changed")
            },
            onExternalMediaBroadcast = {
                refreshActiveSessions()
                syncNotificationsNow()
                container.widgetSyncCoordinator.requestImmediateMediaRefresh("external_media_broadcast")
            },
        ).also { it.start() }

        val component = ComponentName(this, RainNotificationListenerService::class.java)
        val manager = getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager
        mediaSessionManager = manager
        runCatching {
            manager?.addOnActiveSessionsChangedListener(activeSessionsListener, component, mainHandler)
            refreshActiveSessions()
        }

        syncNotificationsNow()
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        cleanupListener()
        requestRebindIfPermitted(applicationContext)
    }

    override fun onDestroy() {
        super.onDestroy()
        cleanupListener()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        refreshActiveSessions()
        syncNotificationsNow()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        super.onNotificationRemoved(sbn)
        refreshActiveSessions()
        syncNotificationsNow()
    }

    override fun onNotificationRankingUpdate(rankingMap: RankingMap?) {
        super.onNotificationRankingUpdate(rankingMap)
        syncNotificationsNow(rankingMap)
    }

    fun refreshActiveSessions() {
        val manager = mediaSessionManager ?: (getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager)
        val component = ComponentName(this, RainNotificationListenerService::class.java)
        runCatching {
            handleControllersChanged(manager?.getActiveSessions(component))
        }
    }

    private fun handleControllersChanged(controllers: List<MediaController>?) {
        val container = appContainerOrNull() ?: return
        container.activeMediaSessionRegistry.updateActiveControllers(controllers)
    }

    private fun syncNotificationsNow(explicitRanking: RankingMap? = null) {
        val container = appContainerOrNull() ?: return
        val active = runCatching { activeNotifications }.getOrNull()
        val ranking = explicitRanking ?: runCatching { currentRanking }.getOrNull()
        container.activeMediaSessionRegistry.syncFromNotifications(active)
        container.notificationSummaryRepository.onActiveNotificationsUpdated(active, ranking)
    }

    private fun cleanupListener() {
        if (activeInstance === this) activeInstance = null
        mainHandler.removeCallbacks(postCommandSyncRunnable)
        mainHandler.removeCallbacks(followUpSyncRunnable)
        runCatching { mediaSessionManager?.removeOnActiveSessionsChangedListener(activeSessionsListener) }
        serviceEventObserver?.stop()
        serviceEventObserver = null
        appContainerOrNull()?.activeMediaSessionRegistry?.release()
    }

    private fun appContainerOrNull() = (applicationContext as? RainDroidApplication)?.container

    companion object {
        private const val FOLLOW_UP_SYNC_DELAY_MS = 900L
        private const val FORCE_REBIND_FALLBACK_DELAY_MS = 1_500L

        @Volatile
        private var activeInstance: RainNotificationListenerService? = null

        @Volatile
        var isRebinding: Boolean = false
            private set

        private val companionHandler = Handler(Looper.getMainLooper())

        fun isConnected(): Boolean = activeInstance != null

        fun isPermissionGranted(context: Context): Boolean {
            return runCatching {
                NotificationManagerCompat.getEnabledListenerPackages(context.applicationContext)
                    .contains(context.applicationContext.packageName)
            }.getOrDefault(false)
        }

        /**
         * Requests Android's NotificationManagerService to rebind this listener if permission is granted.
         */
        fun requestRebindIfPermitted(context: Context): Boolean {
            val appCtx = context.applicationContext
            if (!isPermissionGranted(appCtx)) {
                isRebinding = false
                return false
            }
            if (activeInstance != null) {
                isRebinding = false
                return true
            }
            isRebinding = true
            val component = ComponentName(appCtx, RainNotificationListenerService::class.java)
            return runCatching {
                requestRebind(component)
                true
            }.getOrDefault(false)
        }

        /**
         * Forces an immediate listener rebind. Calls requestRebind(), and if still disconnected after
         * 1.5s, toggles PackageManager component state DISABLED -> ENABLED to kick NotificationManagerService.
         */
        fun forceRebind(context: Context) {
            val appCtx = context.applicationContext
            if (!isPermissionGranted(appCtx)) {
                isRebinding = false
                return
            }
            isRebinding = true
            val component = ComponentName(appCtx, RainNotificationListenerService::class.java)
            runCatching { requestRebind(component) }

            companionHandler.postDelayed({
                if (activeInstance == null && isPermissionGranted(appCtx)) {
                    runCatching {
                        val pm = appCtx.packageManager
                        pm.setComponentEnabledSetting(
                            component,
                            PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                            PackageManager.DONT_KILL_APP,
                        )
                        pm.setComponentEnabledSetting(
                            component,
                            PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                            PackageManager.DONT_KILL_APP,
                        )
                        requestRebind(component)
                    }
                }
                companionHandler.postDelayed({
                    if (activeInstance != null) {
                        isRebinding = false
                    }
                }, 1_000L)
            }, FORCE_REBIND_FALLBACK_DELAY_MS)
        }

        /**
         * Schedules a post-command session + notification sync (default 300ms) plus a 900ms follow-up
         * verification so players finishing STATE_BUFFERING -> STATE_PLAYING update widgets automatically.
         */
        fun schedulePostCommandSync(delayMs: Long = 300L) {
            val service = activeInstance ?: return
            val primaryDelay = delayMs.coerceAtLeast(0L)
            service.mainHandler.removeCallbacks(service.postCommandSyncRunnable)
            service.mainHandler.postDelayed(service.postCommandSyncRunnable, primaryDelay)

            if (primaryDelay < FOLLOW_UP_SYNC_DELAY_MS) {
                service.mainHandler.removeCallbacks(service.followUpSyncRunnable)
                service.mainHandler.postDelayed(service.followUpSyncRunnable, FOLLOW_UP_SYNC_DELAY_MS)
            }
        }

        /**
         * Cancels a single active notification in Android's notification shade by its SBN key.
         * Returns true if the connected listener accepted the cancel call.
         */
        fun cancelNotificationByKey(key: String): Boolean {
            if (key.isBlank()) return false
            val service = activeInstance ?: return false
            return runCatching {
                service.cancelNotification(key)
                true
            }.getOrDefault(false)
        }

        /**
         * Cancels a batch of active notifications in Android's notification shade by their SBN keys.
         * Returns true if the connected listener accepted the cancel call.
         */
        fun cancelNotificationsByKeys(keys: Collection<String>): Boolean {
            val distinctKeys = keys.asSequence().filter { it.isNotBlank() }.distinct().toList()
            if (distinctKeys.isEmpty()) return false
            val service = activeInstance ?: return false
            return runCatching {
                service.cancelNotifications(distinctKeys.toTypedArray())
                true
            }.getOrDefault(false)
        }
    }
}
