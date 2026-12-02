package com.raindroid.app.media

import android.content.ComponentName
import android.content.Context
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.raindroid.app.RainDroidApplication

/**
 * Unified Notification + Media Session listener (declared android:exported="true" in AndroidManifest.xml).
 * Calls refreshActiveSessions() on onNotificationPosted/Removed, external media broadcasts, and
 * schedulePostCommandSync(300L) after widget transport taps so media widgets always stay live.
 */
class RainNotificationListenerService : NotificationListenerService() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var mediaSessionManager: MediaSessionManager? = null
    private var volumeObserver: SystemVolumeObserver? = null

    @Volatile
    private var isScreenOn: Boolean = true

    private val activeSessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        handleControllersChanged(controllers)
    }

    private val postCommandSyncRunnable = Runnable {
        refreshActiveSessions()
        syncNotificationsNow()
    }

    private val progressTicker = object : Runnable {
        override fun run() {
            val container = appContainerOrNull() ?: return
            val track = container.activeMediaSessionRegistry.trackState.value
            if (isScreenOn && track.isPlaying) {
                container.widgetSyncCoordinator.requestRefresh("media_progress_tick")
                mainHandler.postDelayed(this, TICK_INTERVAL_MS)
            }
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        activeInstance = this
        val container = appContainerOrNull() ?: return
        container.activeMediaSessionRegistry.setListenerConnected(true)

        val powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager
        isScreenOn = powerManager?.isInteractive ?: true

        volumeObserver = SystemVolumeObserver(
            context = applicationContext,
            onScreenStateChanged = { screenOn ->
                isScreenOn = screenOn
                rescheduleTicker()
            },
            onVolumeChanged = {
                container.widgetSyncCoordinator.requestRefresh("volume_changed")
            },
            onExternalMediaBroadcast = {
                refreshActiveSessions()
                syncNotificationsNow()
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
        rescheduleTicker()
    }

    private fun syncNotificationsNow() {
        val container = appContainerOrNull() ?: return
        val active = runCatching { activeNotifications }.getOrNull()
        container.activeMediaSessionRegistry.syncFromNotifications(active)
        container.notificationSummaryRepository.onActiveNotificationsUpdated(active)
        rescheduleTicker()
    }

    private fun rescheduleTicker() {
        mainHandler.removeCallbacks(progressTicker)
        val container = appContainerOrNull() ?: return
        if (isScreenOn && container.activeMediaSessionRegistry.trackState.value.isPlaying) {
            mainHandler.postDelayed(progressTicker, TICK_INTERVAL_MS)
        }
    }

    private fun cleanupListener() {
        if (activeInstance === this) activeInstance = null
        mainHandler.removeCallbacks(progressTicker)
        mainHandler.removeCallbacks(postCommandSyncRunnable)
        runCatching { mediaSessionManager?.removeOnActiveSessionsChangedListener(activeSessionsListener) }
        volumeObserver?.stop()
        volumeObserver = null
        appContainerOrNull()?.activeMediaSessionRegistry?.release()
    }

    private fun appContainerOrNull() = (applicationContext as? RainDroidApplication)?.container

    companion object {
        private const val TICK_INTERVAL_MS = 10_000L

        @Volatile
        private var activeInstance: RainNotificationListenerService? = null

        fun schedulePostCommandSync(delayMs: Long = 300L) {
            val service = activeInstance ?: return
            service.mainHandler.removeCallbacks(service.postCommandSyncRunnable)
            service.mainHandler.postDelayed(service.postCommandSyncRunnable, delayMs.coerceAtLeast(0L))
        }
    }
}
