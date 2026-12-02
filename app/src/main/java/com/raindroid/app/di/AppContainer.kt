package com.raindroid.app.di

import android.content.Context
import com.raindroid.app.core.decks.SmartDeckEngine
import com.raindroid.app.data.db.RainDroidDatabase
import com.raindroid.app.data.prefs.AppPreferencesRepository
import com.raindroid.app.data.repo.AppLauncherRepository
import com.raindroid.app.data.repo.CalendarRepository
import com.raindroid.app.data.repo.DeviceTelemetryRepository
import com.raindroid.app.data.repo.NotesRepository
import com.raindroid.app.data.repo.NotificationSummaryRepository
import com.raindroid.app.data.repo.WeatherRepository
import com.raindroid.app.media.ActiveMediaSessionRegistry
import com.raindroid.app.media.AndroidMediaSystemBridge
import com.raindroid.app.media.AndroidSleepAlarmScheduler
import com.raindroid.app.media.LiveMediaArtworkCache
import com.raindroid.app.media.MediaPlaybackController
import com.raindroid.app.media.MediaSourceAdapterRegistry
import com.raindroid.app.media.RainNotificationListenerService
import com.raindroid.app.media.SleepTimerManager
import com.raindroid.app.media.SystemVolumeObserver
import com.raindroid.app.ui.popup.ThirdPartyWidgetHostManager
import com.raindroid.app.widget.WidgetConfigRepository
import com.raindroid.app.widget.WidgetSyncCoordinator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Manual dependency injection container shared across Activities, Glance widgets, and Services.
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val persistScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database: RainDroidDatabase = RainDroidDatabase.create(appContext)
    val preferencesRepository: AppPreferencesRepository = AppPreferencesRepository(appContext)

    val widgetConfigRepository: WidgetConfigRepository = WidgetConfigRepository(
        widgetConfigDao = database.widgetConfigDao(),
        stylePresetDao = database.stylePresetDao(),
        savedWidgetDesignDao = database.savedWidgetDesignDao(),
    )
    val widgetSyncCoordinator: WidgetSyncCoordinator = WidgetSyncCoordinator(
        context = appContext,
        widgetConfigRepository = widgetConfigRepository,
    )

    val smartDeckEngine: SmartDeckEngine = SmartDeckEngine(
        context = appContext,
        profileDao = database.smartDeckProfileDao(),
        preferencesRepository = preferencesRepository,
        widgetConfigRepository = widgetConfigRepository,
        widgetSyncCoordinator = widgetSyncCoordinator,
    )

    val thirdPartyWidgetHostManager: ThirdPartyWidgetHostManager = ThirdPartyWidgetHostManager(appContext)

    val appLauncherRepository: AppLauncherRepository = AppLauncherRepository(
        context = appContext,
        smartFolderDao = database.smartFolderDao(),
    )
    val notesRepository: NotesRepository = NotesRepository(database.pinnedNoteDao())
    val calendarRepository: CalendarRepository = CalendarRepository(appContext)
    val notificationSummaryRepository: NotificationSummaryRepository = NotificationSummaryRepository(appContext)
    val weatherRepository: WeatherRepository = WeatherRepository(preferencesRepository)
    val deviceTelemetryRepository: DeviceTelemetryRepository = DeviceTelemetryRepository(appContext)

    val mediaSourceAdapterRegistry: MediaSourceAdapterRegistry = MediaSourceAdapterRegistry()
    val liveMediaArtworkCache: LiveMediaArtworkCache = LiveMediaArtworkCache(context = appContext)
    val activeMediaSessionRegistry: ActiveMediaSessionRegistry = ActiveMediaSessionRegistry(
        context = appContext,
        adapterRegistry = mediaSourceAdapterRegistry,
        artworkCache = liveMediaArtworkCache,
    )
    val mediaSystemBridge: AndroidMediaSystemBridge = AndroidMediaSystemBridge(
        context = appContext,
        sessionRegistry = activeMediaSessionRegistry,
        adapterRegistry = mediaSourceAdapterRegistry,
    )
    val mediaPlaybackController: MediaPlaybackController = MediaPlaybackController(
        bridge = mediaSystemBridge,
        adapterRegistry = mediaSourceAdapterRegistry,
        onPostCommandSync = { delayMs ->
            RainNotificationListenerService.schedulePostCommandSync(delayMs)
        },
    )
    val systemVolumeObserver: SystemVolumeObserver = SystemVolumeObserver(appContext)
    val sleepTimerManager: SleepTimerManager = SleepTimerManager(
        scheduler = AndroidSleepAlarmScheduler(appContext),
    )

    init {
        mediaPlaybackController.setOnPersistTrackListener { globalTrack, bySource ->
            persistScope.launch {
                preferencesRepository.persistLastPlayedMedia(globalTrack, bySource)
            }
        }
        activeMediaSessionRegistry.setOnStateChangedListener { trackState ->
            mediaPlaybackController.onExternalTrackState(trackState)
            widgetSyncCoordinator.requestImmediateMediaRefresh("media_state_changed")
        }
        notificationSummaryRepository.setOnUpdatedCallback {
            widgetSyncCoordinator.requestRefresh("notifications_changed")
        }
    }
}
