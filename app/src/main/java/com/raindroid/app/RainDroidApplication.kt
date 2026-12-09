package com.raindroid.app

import android.app.Application
import android.content.res.Configuration
import com.raindroid.app.data.prefs.MediaPersistenceCodec
import com.raindroid.app.di.AppContainer
import com.raindroid.app.widget.WidgetPeriodicSyncWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class RainDroidApplication : Application() {

    lateinit var container: AppContainer
        private set

    internal val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)

        // Start global volume/media observer once for the process lifetime and auto-rebind listener
        container.systemVolumeObserver.start()
        com.raindroid.app.media.RainNotificationListenerService.requestRebindIfPermitted(this)

        appScope.launch {
            container.appLauncherRepository.ensureStarterFoldersSeeded()
            container.notesRepository.ensureStarterNoteSeeded()
            container.smartDeckEngine.ensureDefaultProfilesSeeded()
            val prefs = container.preferencesRepository.snapshot()

            // Restore persisted last-played media track & cached cover art on app startup
            val globalLast = MediaPersistenceCodec.decodeTrack(prefs.lastMediaTrackJson)
            val perSourceLast = MediaPersistenceCodec.decodePerSourceMap(prefs.lastTrackBySourceJson)
            if (globalLast != null) {
                container.activeMediaSessionRegistry.seedLastKnownTrack(globalLast)
            }
            container.mediaPlaybackController.seedPersistedTracks(globalLast, perSourceLast)
            container.liveMediaArtworkCache.restoreFromDisk(globalLast?.sourcePackage)

            container.activeMediaSessionRegistry.setUserSkipOverrideSeconds(prefs.mediaSkipIntervalSeconds)
            container.smartDeckEngine.startContextObservers()
            WidgetPeriodicSyncWorker.schedule(this@RainDroidApplication, prefs.periodicSyncIntervalMinutes)
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (::container.isInitialized) {
            container.smartDeckEngine.evaluateNow("configuration_changed")
            container.widgetSyncCoordinator.requestRefresh("configuration_changed", debounceMs = 100L)
        }
    }
}
