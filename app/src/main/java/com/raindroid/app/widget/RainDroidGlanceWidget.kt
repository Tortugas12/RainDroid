package com.raindroid.app.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.widget.RemoteViews
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.AndroidRemoteViews
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.raindroid.app.BuildConfig
import com.raindroid.app.R
import com.raindroid.app.RainDroidApplication
import com.raindroid.app.core.design.BuiltInSkinPacks
import com.raindroid.app.core.design.ColorMath
import com.raindroid.app.core.design.MeterStyle
import com.raindroid.app.core.design.RainDroidIcons
import com.raindroid.app.core.design.ResolvedCardAppearance
import com.raindroid.app.core.design.SurfaceStyle
import com.raindroid.app.core.design.ThemePresetId
import com.raindroid.app.core.design.ThemeTokens
import com.raindroid.app.data.db.DeckItemType
import com.raindroid.app.data.db.FolderPresentationMode
import com.raindroid.app.data.prefs.AppPreferencesSnapshot
import com.raindroid.app.data.repo.CalendarEventItem
import com.raindroid.app.data.repo.DeviceTelemetrySnapshot
import com.raindroid.app.data.repo.NotificationSummaryItem
import com.raindroid.app.data.repo.WeatherSnapshot
import com.raindroid.app.media.MediaTrackState
import com.raindroid.app.media.SleepTimerState
import com.raindroid.app.widget.modules.AnalogClockGlanceTile
import com.raindroid.app.widget.modules.BatteryDetailGlanceTile
import com.raindroid.app.widget.modules.CalendarGlanceTile
import com.raindroid.app.widget.modules.ClockGlanceTile
import com.raindroid.app.widget.modules.CommandPillTile
import com.raindroid.app.widget.modules.CountdownGlanceTile
import com.raindroid.app.widget.modules.CustomBannerGlanceTile
import com.raindroid.app.widget.modules.FocusTimerGlanceTile
import com.raindroid.app.widget.modules.FocusTimerSnapshot
import com.raindroid.app.widget.modules.FolderGlanceTile
import com.raindroid.app.widget.modules.GlanceFolderDisplay
import com.raindroid.app.widget.modules.GlanceFolderItemDisplay
import com.raindroid.app.widget.modules.GlanceNoteDisplay
import com.raindroid.app.widget.modules.MediaGlanceTile
import com.raindroid.app.widget.modules.NotesGlanceTile
import com.raindroid.app.widget.modules.NotificationsGlanceTile
import com.raindroid.app.widget.modules.TelemetryGlanceTile
import com.raindroid.app.widget.modules.WeatherGlanceTile
import com.raindroid.app.widget.modules.toGlanceColorProvider
import java.time.LocalDateTime
import java.util.Locale

data class WidgetRenderSnapshot(
    val config: DecodedWidgetConfig,
    val preferences: AppPreferencesSnapshot,
    val weather: WeatherSnapshot?,
    val calendarEvents: List<CalendarEventItem>,
    val hasCalendarPermission: Boolean,
    val mediaTrack: MediaTrackState,
    val sleepTimer: SleepTimerState,
    val focusTimer: FocusTimerSnapshot,
    val notifications: List<NotificationSummaryItem>,
    val notificationListenerConnected: Boolean,
    val notes: List<GlanceNoteDisplay>,
    val folders: Map<String, GlanceFolderDisplay>,
    val telemetry: DeviceTelemetrySnapshot,
    val bitmaps: WidgetHoistedBitmaps,
    val locale: Locale = Locale.US,
    val syncRevision: Long = 0L,
    val packageName: String = BuildConfig.APPLICATION_ID,
)

/**
 * Unified Rainmeter-style Jetpack Glance 1.2.0 widget supporting:
 * - All 15 built-in cards & 4 archetypes
 * - Live updates inside provideContent via KEY_SYNC_REVISION + StateFlow observation
 * - True proportional 2D grid layout via GridGeometryCalculator (equal sibling heights, zero bottom dead space)
 * - Pre-provideContent bitmap hoisting (Android 17 safe) + zero-bitmap onCompositionError fallback
 */
open class RainDroidGlanceWidget(
    private val defaultArchetype: WidgetArchetype = WidgetArchetype.FULL_DECK,
) : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Exact
    override val stateDefinition = PreferencesGlanceStateDefinition

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as RainDroidApplication
        val container = app.container
        val appWidgetId = runCatching { GlanceAppWidgetManager(context).getAppWidgetId(id) }
            .getOrDefault(AppWidgetManager.INVALID_APPWIDGET_ID)

        val prefs = container.preferencesRepository.snapshot()
        val foldersRaw = container.appLauncherRepository.getFolders()
        val activePack = BuiltInSkinPacks.byId(prefs.activeSkinPackId) ?: BuiltInSkinPacks.frostedGlassDeck
        val rawConfig = PinWidgetConfirmedReceiver.tryApplyPendingPinDesign(app, appWidgetId)
            ?: container.widgetConfigRepository.getOrCreateConfig(
                appWidgetId = appWidgetId,
                archetype = defaultArchetype,
                skinPack = activePack,
                defaultFolderId = foldersRaw.firstOrNull()?.folderId,
            )

        val isNightMode = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        val artworkColors = container.liveMediaArtworkCache.currentColors()
        val effectiveTokens = when (rawConfig.themeTokens.presetId) {
            ThemePresetId.FOLLOW_SYSTEM,
            ThemePresetId.ALBUM_ADAPTIVE,
            -> BuiltInSkinPacks.resolveTokens(
                presetId = rawConfig.themeTokens.presetId,
                isSystemDark = isNightMode,
                customTokens = rawConfig.themeTokens,
                albumAccentHex = artworkColors?.accentHex,
                albumSurfaceHex = artworkColors?.dominantHex,
            )
            ThemePresetId.WALLPAPER_CHAMELEON -> BuiltInSkinPacks.resolveTokens(
                presetId = ThemePresetId.WALLPAPER_CHAMELEON,
                isSystemDark = isNightMode,
                customTokens = rawConfig.themeTokens,
                wallpaperTokens = com.raindroid.app.core.design.WallpaperChameleonExtractor.extractTokens(context, isNightMode),
            )
            else -> rawConfig.themeTokens
        }
        val config = rawConfig.copy(themeTokens = effectiveTokens)

        val telemetry = container.deviceTelemetryRepository.readSnapshot()
        val weather = container.weatherRepository.loadCachedSnapshot()
        val hasCalPerm = container.calendarRepository.hasCalendarPermission()
        val calEvents = if (hasCalPerm) {
            container.calendarRepository.queryAgenda(prefs.visibleCalendarIds, daysAhead = 7)
        } else {
            emptyList()
        }
        val listenerConnected = container.activeMediaSessionRegistry.diagnosticState.value.listenerConnected
        val notifications = container.notificationSummaryRepository.filteredSnapshot(
            privacyMode = prefs.privacyModeEnabled,
            filterMode = prefs.notificationFilterMode,
            filterPackages = prefs.notificationFilterPackages,
            limit = 4,
        )
        val notes = container.notesRepository.getAll()
            .filter { it.isPinned }
            .map { entity ->
                GlanceNoteDisplay(
                    id = entity.id,
                    title = entity.title,
                    body = entity.body,
                    checklist = container.notesRepository.decodeChecklist(entity.checklistJson),
                )
            }

        val allItems = container.appLauncherRepository.getAllItems()
        val itemsByFolder = allItems.groupBy { it.folderId }
        val folderDisplays = LinkedHashMap<String, GlanceFolderDisplay>()
        val packagesToLoadIcons = LinkedHashSet<String>()
        val hasQuickDock = config.canvasSpec.tiles.any { tile ->
            tile.effectiveModuleType() == WidgetModuleType.SMART_FOLDER ||
                WidgetModuleType.SMART_FOLDER in tile.stackedModules
        }

        foldersRaw.forEach { folder ->
            val mode = runCatching { FolderPresentationMode.valueOf(folder.presentationMode) }
                .getOrDefault(FolderPresentationMode.POPUP_OVERLAY)
            val displayItems = itemsByFolder[folder.folderId].orEmpty().map { entity ->
                val type = runCatching { DeckItemType.valueOf(entity.itemType) }.getOrDefault(DeckItemType.APP)
                val appPayload = if (type == DeckItemType.APP) container.appLauncherRepository.decodeAppPayload(entity.payloadJson) else null
                val shortcutPayload = if (type == DeckItemType.SHORTCUT) container.appLauncherRepository.decodeShortcutPayload(entity.payloadJson) else null
                if (appPayload != null && (mode == FolderPresentationMode.INLINE_EXPANSION || hasQuickDock)) {
                    packagesToLoadIcons += appPayload.packageName
                }
                GlanceFolderItemDisplay(
                    itemId = entity.itemId,
                    itemType = type,
                    label = entity.label,
                    packageName = appPayload?.packageName.orEmpty(),
                    activityName = appPayload?.activityName.orEmpty(),
                    shortcutUri = shortcutPayload?.uriOrIntent.orEmpty(),
                    iconKey = shortcutPayload?.iconName ?: when (type) {
                        DeckItemType.INTERNAL_WIDGET -> "widget_drawer"
                        DeckItemType.EXTERNAL_APPWIDGET_HOOK -> "widgets"
                        else -> "shortcut"
                    },
                )
            }
            folderDisplays[folder.folderId] = GlanceFolderDisplay(
                folderId = folder.folderId,
                name = folder.name,
                iconName = folder.iconName,
                tintHex = folder.tintHex,
                presentationMode = mode,
                items = displayItems,
            )
        }

        // HOIST ALL BITMAPS ONCE BEFORE provideContent (Android 17 SizeMode.Exact deduplication)
        val accentArgb = ColorMath.parseHex(config.themeTokens.accentHex, 0xFF38BDF8.toInt())
        val secondaryAccentArgb = ColorMath.parseHex(config.themeTokens.secondaryAccentHex, 0xFF6366F1.toInt())
        val textArgb = ColorMath.parseHex(config.themeTokens.onSurfaceHex, 0xFFF8FAFC.toInt())

        val needsCircularGauges = config.canvasSpec.tiles.any { tile ->
            tile.effectiveModuleType() == WidgetModuleType.TELEMETRY &&
                (tile.styleOverride?.meterStyle ?: config.themeTokens.meterStyle) == MeterStyle.CIRCULAR_GAUGE
        }
        val gauges = if (needsCircularGauges) {
            WidgetBitmapMemory.hoistTelemetryGauges(
                telemetry = telemetry,
                accentArgb = accentArgb,
                secondaryAccentArgb = secondaryAccentArgb,
                textArgb = textArgb,
            )
        } else {
            null
        }

        val needsBatteryDetail = config.canvasSpec.tiles.any { it.effectiveModuleType() == WidgetModuleType.BATTERY_DETAIL }
        val batteryDetailRing = if (needsBatteryDetail) {
            WidgetBitmapMemory.renderCircularArcGaugeBitmap(
                percent = telemetry.batteryPercent,
                label = if (telemetry.isCharging) "CHG" else "BAT",
                accentArgb = accentArgb,
                textArgb = textArgb,
                sizePx = 120,
            )
        } else {
            null
        }

        val needsAnalogClock = config.canvasSpec.tiles.any { it.effectiveModuleType() == WidgetModuleType.ANALOG_CLOCK }
        val analogDial = if (needsAnalogClock) {
            WidgetBitmapMemory.renderAnalogClockBitmap(
                now = LocalDateTime.now(),
                accentArgb = accentArgb,
                textArgb = textArgb,
            )
        } else {
            null
        }

        val needsBlurredBackdrop = config.canvasSpec.tiles.any { tile ->
            tile.effectiveModuleType() == WidgetModuleType.MEDIA &&
                TileConfigCodec.decodeMedia(tile.customConfigJson).showBlurredArtworkBackdrop
        }
        val initialArt = container.liveMediaArtworkCache.currentBitmap()
        val initialBlurred = if (needsBlurredBackdrop) {
            WidgetBitmapMemory.renderSoftArtworkBackdrop(initialArt)
        } else {
            null
        }

        val appIcons = LinkedHashMap<String, Bitmap>()
        packagesToLoadIcons.take(8).forEach { pkg ->
            WidgetBitmapMemory.renderAppIconBitmap(context, pkg, sizePx = 64)?.let { bmp ->
                appIcons[pkg] = bmp
            }
        }

        val baseHoisted = WidgetHoistedBitmaps(
            albumArt = initialArt,
            blurredAlbumBackdrop = initialBlurred,
            batteryGauge = gauges?.first,
            ramGauge = gauges?.second,
            storageGauge = gauges?.third,
            batteryDetailRing = batteryDetailRing,
            analogClockDial = analogDial,
            appIcons = appIcons,
        )

        val baseSnapshot = WidgetRenderSnapshot(
            config = config,
            preferences = prefs,
            weather = weather,
            calendarEvents = calEvents,
            hasCalendarPermission = hasCalPerm,
            mediaTrack = container.mediaPlaybackController.state.value,
            sleepTimer = container.sleepTimerManager.state.value,
            focusTimer = FocusTimerSnapshot(
                isRunning = prefs.focusTimerRunning,
                endEpochMs = prefs.focusTimerEndEpochMs,
                remainingSeconds = prefs.focusTimerRemainingSeconds,
                durationSeconds = prefs.focusTimerDurationSeconds,
            ),
            notifications = notifications,
            notificationListenerConnected = listenerConnected,
            notes = notes,
            folders = folderDisplays,
            telemetry = telemetry,
            bitmaps = baseHoisted,
            locale = context.resources.configuration.locales[0] ?: Locale.US,
            packageName = context.packageName,
        )

        provideContent {
            // Read KEY_SYNC_REVISION and live Flows INSIDE provideContent so active Glance
            // sessions (~45s window) immediately push fresh RemoteViews on every save/page/state change!
            val prefsState = currentState<Preferences>()
            val syncRev = prefsState[WidgetSyncCoordinator.KEY_SYNC_REVISION] ?: 0L
            val expandedFolderId = prefsState[WidgetSyncCoordinator.KEY_EXPANDED_FOLDER_ID]

            val liveRawConfig by container.widgetConfigRepository
                .observeConfig(appWidgetId)
                .collectAsState(initial = rawConfig)
            val resolvedRawConfig = liveRawConfig ?: rawConfig

            val liveFoldersRaw by container.appLauncherRepository.foldersFlow.collectAsState(initial = foldersRaw)
            val liveItemsRaw by container.appLauncherRepository.allItemsFlow.collectAsState(initial = allItems)
            val liveNotesRaw by container.notesRepository.notesFlow.collectAsState(initial = emptyList())
            val liveMedia by container.mediaPlaybackController.state.collectAsState()
            val liveSleep by container.sleepTimerManager.state.collectAsState()
            val livePrefs by container.preferencesRepository.preferencesFlow.collectAsState(initial = prefs)
            val liveDiagnostics by container.activeMediaSessionRegistry.diagnosticState.collectAsState()
            val liveRawNotifications by container.notificationSummaryRepository.rawNotifications.collectAsState()

            val liveEffectiveTokens = remember(resolvedRawConfig, liveMedia.artworkKey, isNightMode) {
                val artColors = container.liveMediaArtworkCache.currentColors()
                when (resolvedRawConfig.themeTokens.presetId) {
                    ThemePresetId.FOLLOW_SYSTEM,
                    ThemePresetId.ALBUM_ADAPTIVE,
                    -> BuiltInSkinPacks.resolveTokens(
                        presetId = resolvedRawConfig.themeTokens.presetId,
                        isSystemDark = isNightMode,
                        customTokens = resolvedRawConfig.themeTokens,
                        albumAccentHex = artColors?.accentHex,
                        albumSurfaceHex = artColors?.dominantHex,
                    )
                    ThemePresetId.WALLPAPER_CHAMELEON -> BuiltInSkinPacks.resolveTokens(
                        presetId = ThemePresetId.WALLPAPER_CHAMELEON,
                        isSystemDark = isNightMode,
                        customTokens = resolvedRawConfig.themeTokens,
                        wallpaperTokens = com.raindroid.app.core.design.WallpaperChameleonExtractor.extractTokens(context, isNightMode),
                    )
                    else -> resolvedRawConfig.themeTokens
                }
            }
            val liveConfig = remember(resolvedRawConfig, liveEffectiveTokens) {
                resolvedRawConfig.copy(themeTokens = liveEffectiveTokens)
            }

            val liveFolders = remember(liveFoldersRaw, liveItemsRaw) {
                val grouped = liveItemsRaw.groupBy { it.folderId }
                val map = LinkedHashMap<String, GlanceFolderDisplay>()
                liveFoldersRaw.forEach { folder ->
                    val mode = runCatching { FolderPresentationMode.valueOf(folder.presentationMode) }
                        .getOrDefault(FolderPresentationMode.POPUP_OVERLAY)
                    val displayItems = grouped[folder.folderId].orEmpty().map { entity ->
                        val type = runCatching { DeckItemType.valueOf(entity.itemType) }.getOrDefault(DeckItemType.APP)
                        val appPayload = if (type == DeckItemType.APP) container.appLauncherRepository.decodeAppPayload(entity.payloadJson) else null
                        val shortcutPayload = if (type == DeckItemType.SHORTCUT) container.appLauncherRepository.decodeShortcutPayload(entity.payloadJson) else null
                        GlanceFolderItemDisplay(
                            itemId = entity.itemId,
                            itemType = type,
                            label = entity.label,
                            packageName = appPayload?.packageName.orEmpty(),
                            activityName = appPayload?.activityName.orEmpty(),
                            shortcutUri = shortcutPayload?.uriOrIntent.orEmpty(),
                            iconKey = shortcutPayload?.iconName ?: when (type) {
                                DeckItemType.INTERNAL_WIDGET -> "widget_drawer"
                                DeckItemType.EXTERNAL_APPWIDGET_HOOK -> "widgets"
                                else -> "shortcut"
                            },
                        )
                    }
                    map[folder.folderId] = GlanceFolderDisplay(
                        folderId = folder.folderId,
                        name = folder.name,
                        iconName = folder.iconName,
                        tintHex = folder.tintHex,
                        presentationMode = mode,
                        items = displayItems,
                    )
                }
                map.ifEmpty { folderDisplays }
            }

            val liveNotes = remember(liveNotesRaw) {
                if (liveNotesRaw.isEmpty()) {
                    notes
                } else {
                    liveNotesRaw.filter { it.isPinned }.map { entity ->
                        GlanceNoteDisplay(
                            id = entity.id,
                            title = entity.title,
                            body = entity.body,
                            checklist = container.notesRepository.decodeChecklist(entity.checklistJson),
                        )
                    }
                }
            }

            val liveTelemetry = remember(syncRev) {
                container.deviceTelemetryRepository.readSnapshot()
            }
            val liveWeather by produceState(
                initialValue = weather,
                key1 = syncRev,
                key2 = livePrefs.weatherUseCelsius,
            ) {
                value = container.weatherRepository.loadCachedSnapshot()
            }
            val liveHasCalPerm = remember(syncRev) {
                container.calendarRepository.hasCalendarPermission()
            }
            val liveCalEvents by produceState(
                initialValue = calEvents,
                key1 = syncRev,
                key2 = livePrefs.visibleCalendarIds,
                key3 = liveHasCalPerm,
            ) {
                value = if (liveHasCalPerm) {
                    container.calendarRepository.queryAgenda(livePrefs.visibleCalendarIds, daysAhead = 7)
                } else {
                    emptyList()
                }
            }
            val liveNotifications = remember(
                syncRev,
                liveRawNotifications,
                livePrefs.privacyModeEnabled,
                livePrefs.notificationFilterMode,
                livePrefs.notificationFilterPackages,
            ) {
                container.notificationSummaryRepository.filteredSnapshot(
                    privacyMode = livePrefs.privacyModeEnabled,
                    filterMode = livePrefs.notificationFilterMode,
                    filterPackages = livePrefs.notificationFilterPackages,
                    limit = 4,
                )
            }

            val liveArtwork = remember(syncRev, liveMedia.artworkKey, liveMedia.sourcePackage) {
                container.liveMediaArtworkCache.currentBitmap()
            }
            val liveBlurred = remember(syncRev, liveArtwork, needsBlurredBackdrop) {
                if (needsBlurredBackdrop) WidgetBitmapMemory.renderSoftArtworkBackdrop(liveArtwork) else null
            }

            val liveSnapshot = baseSnapshot.copy(
                config = liveConfig,
                preferences = livePrefs,
                weather = liveWeather,
                calendarEvents = liveCalEvents,
                hasCalendarPermission = liveHasCalPerm,
                mediaTrack = liveMedia,
                sleepTimer = liveSleep,
                focusTimer = FocusTimerSnapshot(
                    isRunning = livePrefs.focusTimerRunning,
                    endEpochMs = livePrefs.focusTimerEndEpochMs,
                    remainingSeconds = livePrefs.focusTimerRemainingSeconds,
                    durationSeconds = livePrefs.focusTimerDurationSeconds,
                ),
                notifications = liveNotifications,
                notificationListenerConnected = liveDiagnostics.listenerConnected,
                notes = liveNotes,
                folders = liveFolders,
                telemetry = liveTelemetry,
                bitmaps = baseHoisted.copy(
                    albumArt = liveArtwork,
                    blurredAlbumBackdrop = liveBlurred,
                ),
                syncRevision = syncRev,
            )

            RainDroidWidgetBody(
                snapshot = liveSnapshot,
                expandedFolderId = expandedFolderId,
            )
        }
    }

    override fun onCompositionError(
        context: Context,
        glanceId: GlanceId,
        appWidgetId: Int,
        throwable: Throwable,
    ) {
        val fallback = RemoteViews(context.packageName, R.layout.widget_error_fallback)
        AppWidgetManager.getInstance(context).updateAppWidget(appWidgetId, fallback)
    }
}

@Composable
fun RainDroidWidgetBody(
    snapshot: WidgetRenderSnapshot,
    expandedFolderId: String?,
    useViewFlipperTransitions: Boolean = true,
) {
    val size = LocalSize.current
    val isDesktopWidth = size.width >= 420.dp
    val config = snapshot.config
    val tokens = config.themeTokens
    val isFramelessContainer = config.containerSurfaceStyle == SurfaceStyle.FRAMELESS
    val padDp = if (isFramelessContainer) 4f else 8f
    val innerWidthDp = (size.width.value - padDp * 2f).coerceAtLeast(80f)
    val innerHeightDp = (size.height.value - padDp * 2f).coerceAtLeast(60f)

    val maxStackDepth = GridLayoutReducer.maxStackDepth(config.canvasSpec)
    val showGlobalPager = maxStackDepth > 1
    val pagerReserveDp = if (showGlobalPager) 50f else 0f

    val containerBgColor = when (config.containerSurfaceStyle) {
        SurfaceStyle.FRAMELESS -> Color.Transparent
        SurfaceStyle.FROSTED_GLASS -> Color(
            ColorMath.withAlpha(ColorMath.parseHex(tokens.backgroundHex), tokens.surfaceAlpha.coerceIn(0.35f, 0.85f)),
        )
        SurfaceStyle.SOLID_CARD, SurfaceStyle.GRADIENT, SurfaceStyle.IMAGE_BACKDROP -> Color(
            ColorMath.withAlpha(ColorMath.parseHex(tokens.backgroundHex), tokens.surfaceAlpha.coerceIn(0.85f, 1f)),
        )
    }

    val proportionalGrid = GridGeometryCalculator.computeGlanceGrid(
        spec = config.canvasSpec,
        containerWidthDp = innerWidthDp,
        containerHeightDp = (innerHeightDp - pagerReserveDp).coerceAtLeast(60f),
        isDesktop = isDesktopWidth,
        gapDp = 6f,
    )

    val rootMod = if (isFramelessContainer) {
        GlanceModifier
            .fillMaxSize()
            .padding(padDp.dp)
    } else {
        GlanceModifier
            .fillMaxSize()
            .cornerRadius(tokens.cornerRadiusDp.dp)
            .background(containerBgColor)
            .padding(padDp.dp)
    }

    Box(modifier = rootMod) {
        Column(modifier = GlanceModifier.fillMaxSize()) {
            if (proportionalGrid.bands.isEmpty()) {
                Box(
                    modifier = GlanceModifier
                        .fillMaxSize()
                        .clickable(
                            actionRunCallback<OpenWidgetCanvasActionCallback>(
                                actionParametersOf(WidgetActionKeys.APP_WIDGET_ID to config.appWidgetId),
                            ),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Tap to customize ${config.displayName}",
                        style = TextStyle(
                            color = ColorMath.parseHex(tokens.onSurfaceHex).toGlanceColorProvider(),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                    )
                }
            } else {
                proportionalGrid.bands.forEachIndexed { bandIdx, band ->
                    if (bandIdx > 0) Spacer(modifier = GlanceModifier.height(proportionalGrid.gapDp.dp))
                    Row(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .height(band.bandHeightDp.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        band.columns.forEachIndexed { colIdx, colStack ->
                            if (colIdx > 0) Spacer(modifier = GlanceModifier.width(proportionalGrid.gapDp.dp))
                            if (colStack.slots.size == 1) {
                                val slot = colStack.slots.first()
                                val appearance = ColorMath.resolveCardAppearance(
                                    tokens = tokens,
                                    containerStyle = config.containerSurfaceStyle,
                                    override = slot.tile.styleOverride,
                                )
                                RenderGlanceTile(
                                    tile = slot.tile,
                                    appearance = appearance,
                                    snapshot = snapshot,
                                    expandedFolderId = expandedFolderId,
                                    slotWidthDp = slot.widthDp,
                                    slotHeightDp = slot.heightDp,
                                    useViewFlipperTransitions = useViewFlipperTransitions,
                                    modifier = GlanceModifier
                                        .width(slot.widthDp.dp)
                                        .height(slot.heightDp.dp),
                                )
                            } else {
                                Column(
                                    modifier = GlanceModifier
                                        .width(colStack.widthDp.dp)
                                        .height(band.bandHeightDp.dp),
                                ) {
                                    colStack.slots.forEachIndexed { slotIdx, slot ->
                                        if (slotIdx > 0) Spacer(modifier = GlanceModifier.height(proportionalGrid.gapDp.dp))
                                        val appearance = ColorMath.resolveCardAppearance(
                                            tokens = tokens,
                                            containerStyle = config.containerSurfaceStyle,
                                            override = slot.tile.styleOverride,
                                        )
                                        RenderGlanceTile(
                                            tile = slot.tile,
                                            appearance = appearance,
                                            snapshot = snapshot,
                                            expandedFolderId = expandedFolderId,
                                            slotWidthDp = slot.widthDp,
                                            slotHeightDp = slot.heightDp,
                                            useViewFlipperTransitions = useViewFlipperTransitions,
                                            modifier = GlanceModifier
                                                .width(slot.widthDp.dp)
                                                .height(slot.heightDp.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                if (showGlobalPager) {
                    Spacer(modifier = GlanceModifier.height(6.dp))
                    GlobalWidgetPagerDock(
                        activePage = config.canvasSpec.activePageIndex.coerceIn(0, (maxStackDepth - 1).coerceAtLeast(0)),
                        pageCount = maxStackDepth,
                        tokens = tokens,
                        appWidgetId = config.appWidgetId,
                    )
                }
            }
        }

        if (config.showSettingsGear) {
            Box(
                modifier = GlanceModifier.fillMaxSize(),
                contentAlignment = Alignment.TopEnd,
            ) {
                Image(
                    provider = ImageProvider(RainDroidIcons.Gear),
                    contentDescription = "Customize widget",
                    colorFilter = ColorFilter.tint(
                        ColorMath.parseHex(tokens.mutedTextHex).toGlanceColorProvider(),
                    ),
                    modifier = GlanceModifier
                        .size(22.dp)
                        .clickable(
                            actionRunCallback<OpenWidgetCanvasActionCallback>(
                                actionParametersOf(WidgetActionKeys.APP_WIDGET_ID to config.appWidgetId),
                            ),
                        )
                        .padding(4.dp),
                )
            }
        }
    }
}

@Composable
private fun RenderGlanceTile(
    tile: GridTileSpec,
    appearance: ResolvedCardAppearance,
    snapshot: WidgetRenderSnapshot,
    expandedFolderId: String?,
    slotWidthDp: Float,
    slotHeightDp: Float,
    useViewFlipperTransitions: Boolean,
    modifier: GlanceModifier = GlanceModifier,
) {
    val sizeClass = TileSizeClass.fromDimensions(slotWidthDp, slotHeightDp)
    val activePageIndex = snapshot.config.canvasSpec.activePageIndex

    if (tile.stackedModules.size <= 1 || !useViewFlipperTransitions) {
        RenderSingleModule(
            moduleType = tile.effectiveModuleTypeForPage(activePageIndex),
            tile = tile,
            appearance = appearance,
            snapshot = snapshot,
            expandedFolderId = expandedFolderId,
            sizeClass = sizeClass,
            modifier = modifier,
        )
    } else {
        val stack = tile.effectiveStack()
        val layoutRes = if (snapshot.config.canvasSpec.lastPageDirection < 0) {
            R.layout.glance_stacked_flipper_prev
        } else {
            R.layout.glance_stacked_flipper_next
        }
        val rv = RemoteViews(snapshot.packageName, layoutRes).apply {
            setInt(R.id.stacked_flipper, "setDisplayedChild", tile.clampedStackIndexForPage(activePageIndex))
        }
        AndroidRemoteViews(
            remoteViews = rv,
            containerViewId = R.id.stacked_flipper,
            modifier = modifier,
        ) {
            stack.forEach { moduleType ->
                RenderSingleModule(
                    moduleType = moduleType,
                    tile = tile,
                    appearance = appearance,
                    snapshot = snapshot,
                    expandedFolderId = expandedFolderId,
                    sizeClass = sizeClass,
                    modifier = GlanceModifier
                        .width(slotWidthDp.dp)
                        .height(slotHeightDp.dp),
                )
            }
        }
    }
}

@Composable
private fun RenderSingleModule(
    moduleType: WidgetModuleType,
    tile: GridTileSpec,
    appearance: ResolvedCardAppearance,
    snapshot: WidgetRenderSnapshot,
    expandedFolderId: String?,
    sizeClass: TileSizeClass,
    modifier: GlanceModifier,
) {
    when (moduleType) {
        WidgetModuleType.CLOCK -> ClockGlanceTile(
            appearance = appearance,
            use24Hour = snapshot.preferences.use24HourClock,
            clockStyle = snapshot.preferences.clockStyle,
            appWidgetId = snapshot.config.appWidgetId,
            tileId = tile.id,
            packageName = snapshot.packageName,
            modifier = modifier,
        )
        WidgetModuleType.ANALOG_CLOCK -> AnalogClockGlanceTile(
            appearance = appearance,
            dialBitmap = snapshot.bitmaps.analogClockDial,
            appWidgetId = snapshot.config.appWidgetId,
            tileId = tile.id,
            locale = snapshot.locale,
            modifier = modifier,
        )
        WidgetModuleType.WEATHER -> {
            val weatherCfg = TileConfigCodec.decodeWeather(tile.customConfigJson)
            WeatherGlanceTile(
                appearance = appearance,
                snapshot = snapshot.weather,
                useCelsius = snapshot.preferences.weatherUseCelsius,
                lastError = snapshot.preferences.weatherLastError,
                appWidgetId = snapshot.config.appWidgetId,
                tileId = tile.id,
                showForecast = weatherCfg.showForecast,
                sizeClass = sizeClass,
                locale = snapshot.locale,
                modifier = modifier,
            )
        }
        WidgetModuleType.CALENDAR -> CalendarGlanceTile(
            appearance = appearance,
            events = snapshot.calendarEvents,
            hasPermission = snapshot.hasCalendarPermission,
            use24Hour = snapshot.preferences.use24HourClock,
            appWidgetId = snapshot.config.appWidgetId,
            tileId = tile.id,
            sizeClass = sizeClass,
            locale = snapshot.locale,
            modifier = modifier,
        )
        WidgetModuleType.MEDIA -> {
            val mediaCfg = TileConfigCodec.decodeMedia(tile.customConfigJson)
            MediaGlanceTile(
                appearance = appearance,
                track = snapshot.mediaTrack,
                artworkBitmap = snapshot.bitmaps.albumArt,
                blurredBackdropBitmap = if (mediaCfg.showBlurredArtworkBackdrop) snapshot.bitmaps.blurredAlbumBackdrop else null,
                appWidgetId = snapshot.config.appWidgetId,
                sizeClass = sizeClass,
                modifier = modifier,
            )
        }
        WidgetModuleType.NOTIFICATIONS -> NotificationsGlanceTile(
            appearance = appearance,
            notifications = snapshot.notifications,
            listenerConnected = snapshot.notificationListenerConnected,
            appWidgetId = snapshot.config.appWidgetId,
            tileId = tile.id,
            sizeClass = sizeClass,
            modifier = modifier,
        )
        WidgetModuleType.NOTES -> {
            val filtered = if (tile.noteIds.isNotEmpty()) {
                snapshot.notes.filter { it.id in tile.noteIds }
            } else {
                snapshot.notes
            }
            NotesGlanceTile(
                appearance = appearance,
                notes = filtered,
                appWidgetId = snapshot.config.appWidgetId,
                tileId = tile.id,
                modifier = modifier,
            )
        }
        WidgetModuleType.COUNTDOWN -> CountdownGlanceTile(
            appearance = appearance,
            config = TileConfigCodec.decodeCountdown(tile.customConfigJson),
            appWidgetId = snapshot.config.appWidgetId,
            tileId = tile.id,
            modifier = modifier,
        )
        WidgetModuleType.FOCUS_TIMER -> FocusTimerGlanceTile(
            appearance = appearance,
            timer = snapshot.focusTimer,
            appWidgetId = snapshot.config.appWidgetId,
            tileId = tile.id,
            sizeClass = sizeClass,
            modifier = modifier,
        )
        WidgetModuleType.SMART_FOLDER -> {
            val dockCfg = TileConfigCodec.decodeQuickDock(tile.customConfigJson)
            val folder = tile.folderId?.let { snapshot.folders[it] } ?: snapshot.folders.values.firstOrNull()
            FolderGlanceTile(
                appearance = appearance,
                folder = folder,
                dockConfig = dockCfg,
                appWidgetId = snapshot.config.appWidgetId,
                expandedFolderId = expandedFolderId,
                appIcons = snapshot.bitmaps.appIcons,
                sizeClass = sizeClass,
                modifier = modifier,
            )
        }
        WidgetModuleType.TELEMETRY -> TelemetryGlanceTile(
            appearance = appearance,
            telemetry = snapshot.telemetry,
            batteryGaugeBitmap = snapshot.bitmaps.batteryGauge,
            ramGaugeBitmap = snapshot.bitmaps.ramGauge,
            storageGaugeBitmap = snapshot.bitmaps.storageGauge,
            appWidgetId = snapshot.config.appWidgetId,
            tileId = tile.id,
            modifier = modifier,
        )
        WidgetModuleType.BATTERY_DETAIL -> BatteryDetailGlanceTile(
            appearance = appearance,
            telemetry = snapshot.telemetry,
            batteryRingBitmap = snapshot.bitmaps.batteryDetailRing,
            appWidgetId = snapshot.config.appWidgetId,
            tileId = tile.id,
            modifier = modifier,
        )
        WidgetModuleType.CUSTOM_BANNER -> CustomBannerGlanceTile(
            appearance = appearance,
            config = TileConfigCodec.decodeBanner(tile.customConfigJson),
            appWidgetId = snapshot.config.appWidgetId,
            tileId = tile.id,
            modifier = modifier,
        )
        WidgetModuleType.COMMAND_PILL -> CommandPillTile(
            appearance = appearance,
            modifier = modifier,
        )
        WidgetModuleType.WEBHOOK -> com.raindroid.app.widget.modules.WebhookGlanceTile(
            appearance = appearance,
            tileId = tile.id,
            appWidgetId = snapshot.config.appWidgetId,
            config = TileConfigCodec.decodeWebhook(tile.customConfigJson),
            modifier = modifier,
        )
    }
}

@Composable
private fun GlobalWidgetPagerDock(
    activePage: Int,
    pageCount: Int,
    tokens: ThemeTokens,
    appWidgetId: Int,
) {
    val accentArgb = ColorMath.parseHex(tokens.accentHex, 0xFF38BDF8.toInt())
    val borderArgb = ColorMath.parseHex(tokens.borderHex, 0xFF334155.toInt())
    val bgArgb = ColorMath.parseHex(tokens.backgroundHex, 0xFF0F172A.toInt())
    val onSurfaceArgb = ColorMath.parseHex(tokens.onSurfaceHex, 0xFFF8FAFC.toInt())

    val rimColor = Color(ColorMath.withAlpha(borderArgb, 0.45f))
    val innerBg = Color(ColorMath.withAlpha(bgArgb, tokens.surfaceAlpha.coerceIn(0.65f, 0.94f)))
    val outerRadius = tokens.cornerRadiusDp.dp
    val innerRadius = (tokens.cornerRadiusDp - 1).coerceAtLeast(0).dp

    val prevAction = actionRunCallback<CycleWidgetPageActionCallback>(
        actionParametersOf(
            WidgetActionKeys.APP_WIDGET_ID to appWidgetId,
            WidgetActionKeys.STACK_DELTA to -1,
        ),
    )
    val nextAction = actionRunCallback<CycleWidgetPageActionCallback>(
        actionParametersOf(
            WidgetActionKeys.APP_WIDGET_ID to appWidgetId,
            WidgetActionKeys.STACK_DELTA to 1,
        ),
    )

    Box(
        modifier = GlanceModifier
            .fillMaxWidth()
            .height(44.dp)
            .cornerRadius(outerRadius)
            .background(rimColor)
            .padding(1.dp),
    ) {
        Row(
            modifier = GlanceModifier
                .fillMaxSize()
                .cornerRadius(innerRadius)
                .background(innerBg)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlobalPagerArrowButton(
                iconRes = RainDroidIcons.ChevronLeft,
                contentDescription = "Previous page",
                onSurfaceArgb = onSurfaceArgb,
                action = prevAction,
            )
            Spacer(modifier = GlanceModifier.defaultWeight())
            Row(verticalAlignment = Alignment.CenterVertically) {
                for (idx in 0 until pageCount) {
                    if (idx > 0) Spacer(modifier = GlanceModifier.width(5.dp))
                    Box(
                        modifier = GlanceModifier
                            .size(if (idx == activePage) 8.dp else 5.dp)
                            .cornerRadius(4.dp)
                            .background(
                                Color(
                                    if (idx == activePage) {
                                        accentArgb
                                    } else {
                                        ColorMath.withAlpha(onSurfaceArgb, 0.42f)
                                    },
                                ),
                            ),
                    ) {}
                }
            }
            Spacer(modifier = GlanceModifier.defaultWeight())
            GlobalPagerArrowButton(
                iconRes = RainDroidIcons.ChevronRight,
                contentDescription = "Next page",
                onSurfaceArgb = onSurfaceArgb,
                action = nextAction,
            )
        }
    }
}

@Composable
private fun GlobalPagerArrowButton(
    iconRes: Int,
    contentDescription: String,
    onSurfaceArgb: Int,
    action: Action,
) {
    Box(
        modifier = GlanceModifier
            .width(44.dp)
            .height(34.dp)
            .cornerRadius(10.dp)
            .background(Color(ColorMath.withAlpha(onSurfaceArgb, 0.12f)))
            .clickable(action),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            provider = ImageProvider(iconRes),
            contentDescription = contentDescription,
            colorFilter = ColorFilter.tint(onSurfaceArgb.toGlanceColorProvider()),
            modifier = GlanceModifier.size(16.dp),
        )
    }
}
