package com.raindroid.app

import android.app.Application
import android.content.res.Configuration
import com.raindroid.app.di.AppContainer
import com.raindroid.app.widget.WidgetPeriodicSyncWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class RainDroidApplication : Application() {

    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)

        appScope.launch {
            container.appLauncherRepository.ensureStarterFoldersSeeded()
            container.notesRepository.ensureStarterNoteSeeded()
            val prefs = container.preferencesRepository.snapshot()
            container.activeMediaSessionRegistry.setUserSkipOverrideSeconds(prefs.mediaSkipIntervalSeconds)
            WidgetPeriodicSyncWorker.schedule(this@RainDroidApplication, prefs.periodicSyncIntervalMinutes)
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (::container.isInitialized) {
            container.widgetSyncCoordinator.requestRefresh("configuration_changed", debounceMs = 100L)
        }
    }
}
