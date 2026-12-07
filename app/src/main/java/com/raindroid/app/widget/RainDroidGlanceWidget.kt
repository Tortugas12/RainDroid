package com.raindroid.app.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.widget.RemoteViews
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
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
class RainDroidGlanceWidget(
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
            // Read KEY_SYNC_REVISION and live StateFlows INSIDE provideContent so active Glance
            // sessions (~45s window) immediately push fresh RemoteViews on every media/state change!
            val prefsState = currentState<Preferences>()
            val syncRev = prefsState[WidgetSyncCoordinator.KEY_SYNC_REVISION] ?: 0L
            val expandedFolderId = prefsState[WidgetSyncCoordinator.KEY_EXPANDED_FOLDER_ID]

            val liveMedia by container.mediaPlaybackController.state.collectAsState()
            val liveSleep by container.sleepTimerManager.state.collectAsState()
            val livePrefs by container.preferencesRepository.preferencesFlow.collectAsState(initial = prefs)

            val liveArtwork = remember(syncRev, liveMedia.artworkKey, liveMedia.sourcePackage) {
                container.liveMediaArtworkCache.currentBitmap()
            }
            val liveBlurred = remember(syncRev, liveArtwork, needsBlurredBackdrop) {
                if (needsBlurredBackdrop) WidgetBitmapMemory.renderSoftArtworkBackdrop(liveArtwork) else null
            }

            val liveSnapshot = baseSnapshot.copy(
                preferences = livePrefs,
                mediaTrack = liveMedia,
                sleepTimer = liveSleep,
                focusTimer = FocusTimerSnapshot(
                    isRunning = livePrefs.focusTimerRunning,
                    endEpochMs = livePrefs.focusTimerEndEpochMs,
                    remainingSeconds = livePrefs.focusTimerRemainingSeconds,
                    durationSeconds = livePrefs.focusTimerDurationSeconds,
                ),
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
) {
    val size = LocalSize.current
    val isDesktopWidth = size.width >= 420.dp
    val config = snapshot.config
    val tokens = config.themeTokens
    val isFramelessContainer = config.containerSurfaceStyle == SurfaceStyle.FRAMELESS
    val padDp = if (isFramelessContainer) 4f else 8f
    val innerWidthDp = (size.width.value - padDp * 2f).coerceAtLeast(80f)
    val innerHeightDp = (size.height.value - padDp * 2f).coerceAtLeast(60f)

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
        containerHeightDp = innerHeightDp,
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
    modifier: GlanceModifier = GlanceModifier,
) {
    val activeModule = tile.effectiveModuleType()
    val isStacked = tile.stackedModules.size > 1
    val innerMod = if (isStacked) GlanceModifier.fillMaxSize() else modifier

    val tileBody: @Composable (GlanceModifier) -> Unit = { mod ->
        when (activeModule) {
            WidgetModuleType.CLOCK -> ClockGlanceTile(
                appearance = appearance,
                use24Hour = snapshot.preferences.use24HourClock,
                clockStyle = snapshot.preferences.clockStyle,
                appWidgetId = snapshot.config.appWidgetId,
                tileId = tile.id,
                packageName = snapshot.packageName,
                modifier = mod,
            )
            WidgetModuleType.ANALOG_CLOCK -> AnalogClockGlanceTile(
                appearance = appearance,
                dialBitmap = snapshot.bitmaps.analogClockDial,
                appWidgetId = snapshot.config.appWidgetId,
                tileId = tile.id,
                locale = snapshot.locale,
                modifier = mod,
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
                    locale = snapshot.locale,
                    modifier = mod,
                )
            }
            WidgetModuleType.CALENDAR -> CalendarGlanceTile(
                appearance = appearance,
                events = snapshot.calendarEvents,
                hasPermission = snapshot.hasCalendarPermission,
                use24Hour = snapshot.preferences.use24HourClock,
                appWidgetId = snapshot.config.appWidgetId,
                tileId = tile.id,
                locale = snapshot.locale,
                modifier = mod,
            )
            WidgetModuleType.MEDIA -> {
                val mediaCfg = TileConfigCodec.decodeMedia(tile.customConfigJson)
                MediaGlanceTile(
                    appearance = appearance,
                    track = snapshot.mediaTrack,
                    artworkBitmap = snapshot.bitmaps.albumArt,
                    blurredBackdropBitmap = if (mediaCfg.showBlurredArtworkBackdrop) snapshot.bitmaps.blurredAlbumBackdrop else null,
                    appWidgetId = snapshot.config.appWidgetId,
                    modifier = mod,
                )
            }
            WidgetModuleType.NOTIFICATIONS -> NotificationsGlanceTile(
                appearance = appearance,
                notifications = snapshot.notifications,
                listenerConnected = snapshot.notificationListenerConnected,
                appWidgetId = snapshot.config.appWidgetId,
                tileId = tile.id,
                modifier = mod,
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
                    modifier = mod,
                )
            }
            WidgetModuleType.COUNTDOWN -> CountdownGlanceTile(
                appearance = appearance,
                config = TileConfigCodec.decodeCountdown(tile.customConfigJson),
                appWidgetId = snapshot.config.appWidgetId,
                tileId = tile.id,
                modifier = mod,
            )
            WidgetModuleType.FOCUS_TIMER -> FocusTimerGlanceTile(
                appearance = appearance,
                timer = snapshot.focusTimer,
                modifier = mod,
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
                    modifier = mod,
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
                modifier = mod,
            )
            WidgetModuleType.BATTERY_DETAIL -> BatteryDetailGlanceTile(
                appearance = appearance,
                telemetry = snapshot.telemetry,
                batteryRingBitmap = snapshot.bitmaps.batteryDetailRing,
                appWidgetId = snapshot.config.appWidgetId,
                tileId = tile.id,
                modifier = mod,
            )
            WidgetModuleType.CUSTOM_BANNER -> CustomBannerGlanceTile(
                appearance = appearance,
                config = TileConfigCodec.decodeBanner(tile.customConfigJson),
                appWidgetId = snapshot.config.appWidgetId,
                tileId = tile.id,
                modifier = mod,
            )
            WidgetModuleType.COMMAND_PILL -> CommandPillTile(
                appearance = appearance,
                modifier = mod,
            )
            WidgetModuleType.WEBHOOK -> com.raindroid.app.widget.modules.WebhookGlanceTile(
                appearance = appearance,
                tileId = tile.id,
                appWidgetId = snapshot.config.appWidgetId,
                config = TileConfigCodec.decodeWebhook(tile.customConfigJson),
                modifier = mod,
            )
        }
    }

    if (!isStacked) {
        tileBody(innerMod)
    } else {
        val stack = tile.effectiveStack()
        val activeIdx = ((tile.activeStackIndex % stack.size) + stack.size) % stack.size
        val alignment = if (tile.stackPagerStyle == StackPagerStyle.BOTTOM_INLINE) {
            Alignment.BottomCenter
        } else {
            Alignment.BottomEnd
        }
        Box(modifier = modifier, contentAlignment = alignment) {
            tileBody(GlanceModifier.fillMaxSize())
            StackedCardPagerOverlay(
                tile = tile,
                activeIdx = activeIdx,
                stackCount = stack.size,
                appearance = appearance,
                appWidgetId = snapshot.config.appWidgetId,
            )
        }
    }
}

@Composable
private fun StackedCardPagerOverlay(
    tile: GridTileSpec,
    activeIdx: Int,
    stackCount: Int,
    appearance: ResolvedCardAppearance,
    appWidgetId: Int,
) {
    val prevAction = actionRunCallback<CycleStackedTileActionCallback>(
        actionParametersOf(
            WidgetActionKeys.APP_WIDGET_ID to appWidgetId,
            WidgetActionKeys.TILE_ID to tile.id,
            WidgetActionKeys.STACK_DELTA to -1,
        ),
    )
    val nextAction = actionRunCallback<CycleStackedTileActionCallback>(
        actionParametersOf(
            WidgetActionKeys.APP_WIDGET_ID to appWidgetId,
            WidgetActionKeys.TILE_ID to tile.id,
            WidgetActionKeys.STACK_DELTA to 1,
        ),
    )

    when (tile.stackPagerStyle) {
        StackPagerStyle.CORNER_STACKED -> {
            Column(
                modifier = GlanceModifier
                    .padding(4.dp)
                    .cornerRadius(12.dp)
                    .background(Color(ColorMath.withAlpha(0xFF0A0E14.toInt(), 0.78f)))
                    .padding(horizontal = 4.dp, vertical = 3.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PagerArrowButton(
                        iconRes = RainDroidIcons.ChevronLeft,
                        contentDescription = "Previous card",
                        appearance = appearance,
                        action = prevAction,
                    )
                    Spacer(modifier = GlanceModifier.width(4.dp))
                    PagerArrowButton(
                        iconRes = RainDroidIcons.ChevronRight,
                        contentDescription = "Next card",
                        appearance = appearance,
                        action = nextAction,
                    )
                }
                Spacer(modifier = GlanceModifier.height(3.dp))
                PagerDotsRow(
                    activeIdx = activeIdx,
                    stackCount = stackCount,
                    appearance = appearance,
                )
            }
        }
        StackPagerStyle.BOTTOM_INLINE -> {
            Row(
                modifier = GlanceModifier
                    .padding(bottom = 4.dp)
                    .cornerRadius(999.dp)
                    .background(Color(ColorMath.withAlpha(0xFF0A0E14.toInt(), 0.78f)))
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PagerArrowButton(
                    iconRes = RainDroidIcons.ChevronLeft,
                    contentDescription = "Previous card",
                    appearance = appearance,
                    action = prevAction,
                )
                Spacer(modifier = GlanceModifier.width(5.dp))
                PagerDotsRow(
                    activeIdx = activeIdx,
                    stackCount = stackCount,
                    appearance = appearance,
                )
                Spacer(modifier = GlanceModifier.width(5.dp))
                PagerArrowButton(
                    iconRes = RainDroidIcons.ChevronRight,
                    contentDescription = "Next card",
                    appearance = appearance,
                    action = nextAction,
                )
            }
        }
    }
}

@Composable
private fun PagerArrowButton(
    iconRes: Int,
    contentDescription: String,
    appearance: ResolvedCardAppearance,
    action: androidx.glance.action.Action,
) {
    Box(
        modifier = GlanceModifier
            .width(26.dp)
            .height(22.dp)
            .cornerRadius(8.dp)
            .background(Color(ColorMath.withAlpha(appearance.onSurfaceArgb, 0.14f)))
            .clickable(action),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            provider = ImageProvider(iconRes),
            contentDescription = contentDescription,
            colorFilter = ColorFilter.tint(0xFFF8FAFC.toInt().toGlanceColorProvider()),
            modifier = GlanceModifier.size(13.dp),
        )
    }
}

@Composable
private fun PagerDotsRow(
    activeIdx: Int,
    stackCount: Int,
    appearance: ResolvedCardAppearance,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        for (idx in 0 until stackCount) {
            if (idx > 0) Spacer(modifier = GlanceModifier.width(3.dp))
            Box(
                modifier = GlanceModifier
                    .size(if (idx == activeIdx) 6.dp else 4.dp)
                    .cornerRadius(3.dp)
                    .background(
                        Color(
                            if (idx == activeIdx) {
                                appearance.accentArgb
                            } else {
                                ColorMath.withAlpha(appearance.onSurfaceArgb, 0.45f)
                            },
                        ),
                    ),
            ) {}
        }
    }
}
