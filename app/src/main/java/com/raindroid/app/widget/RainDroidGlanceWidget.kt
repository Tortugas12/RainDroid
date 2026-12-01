package com.raindroid.app.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.res.Configuration
import android.widget.RemoteViews
import androidx.compose.runtime.Composable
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
import com.raindroid.app.R
import com.raindroid.app.RainDroidApplication
import com.raindroid.app.core.design.BuiltInSkinPacks
import com.raindroid.app.core.design.ColorMath
import com.raindroid.app.core.design.MeterStyle
import com.raindroid.app.core.design.RainDroidIcons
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
import com.raindroid.app.widget.modules.CalendarGlanceTile
import com.raindroid.app.widget.modules.ClockGlanceTile
import com.raindroid.app.widget.modules.CommandPillTile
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
import java.util.Locale

data class WidgetRenderSnapshot(
    val config: DecodedWidgetConfig,
    val preferences: AppPreferencesSnapshot,
    val weather: WeatherSnapshot?,
    val calendarEvents: List<CalendarEventItem>,
    val hasCalendarPermission: Boolean,
    val mediaTrack: MediaTrackState,
    val sleepTimer: SleepTimerState,
    val notifications: List<NotificationSummaryItem>,
    val notificationListenerConnected: Boolean,
    val notes: List<GlanceNoteDisplay>,
    val folders: Map<String, GlanceFolderDisplay>,
    val telemetry: DeviceTelemetrySnapshot,
    val bitmaps: WidgetHoistedBitmaps,
    val locale: Locale = Locale.US,
)

/**
 * Unified Rainmeter-style Jetpack Glance 1.2.0 widget supporting all 4 archetypes,
 * SurfaceStyle.FRAMELESS wallpaper HUDs, per-card CardStyleOverride, pre-provideContent
 * bitmap hoisting (Android 17 memory safe), and zero-bitmap onCompositionError fallback.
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
        val rawConfig = container.widgetConfigRepository.getOrCreateConfig(
            appWidgetId = appWidgetId,
            archetype = defaultArchetype,
            skinPack = activePack,
            defaultFolderId = foldersRaw.firstOrNull()?.folderId,
        )

        val isNightMode = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        val artworkColors = container.liveMediaArtworkCache.currentColors()
        val effectiveTokens = if (rawConfig.themeTokens.presetId == ThemePresetId.FOLLOW_SYSTEM ||
            rawConfig.themeTokens.presetId == ThemePresetId.ALBUM_ADAPTIVE
        ) {
            BuiltInSkinPacks.resolveTokens(
                presetId = rawConfig.themeTokens.presetId,
                isSystemDark = isNightMode,
                customTokens = rawConfig.themeTokens,
                albumAccentHex = artworkColors?.accentHex,
                albumSurfaceHex = artworkColors?.dominantHex,
            )
        } else {
            rawConfig.themeTokens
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
        val mediaTrack = container.mediaPlaybackController.state.value
        val sleepTimer = container.sleepTimerManager.state.value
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

        foldersRaw.forEach { folder ->
            val mode = runCatching { FolderPresentationMode.valueOf(folder.presentationMode) }
                .getOrDefault(FolderPresentationMode.POPUP_OVERLAY)
            val displayItems = itemsByFolder[folder.folderId].orEmpty().map { entity ->
                val type = runCatching { DeckItemType.valueOf(entity.itemType) }.getOrDefault(DeckItemType.APP)
                val appPayload = if (type == DeckItemType.APP) container.appLauncherRepository.decodeAppPayload(entity.payloadJson) else null
                val shortcutPayload = if (type == DeckItemType.SHORTCUT) container.appLauncherRepository.decodeShortcutPayload(entity.payloadJson) else null
                if (appPayload != null && mode == FolderPresentationMode.INLINE_EXPANSION) {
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
        val needsCircularGauges = config.canvasSpec.tiles.any { tile ->
            tile.moduleType == WidgetModuleType.TELEMETRY &&
                (tile.styleOverride?.meterStyle ?: config.themeTokens.meterStyle) == MeterStyle.CIRCULAR_GAUGE
        }
        val gauges = if (needsCircularGauges) {
            WidgetBitmapMemory.hoistTelemetryGauges(
                telemetry = telemetry,
                accentArgb = ColorMath.parseHex(config.themeTokens.accentHex, 0xFF38BDF8.toInt()),
                secondaryAccentArgb = ColorMath.parseHex(config.themeTokens.secondaryAccentHex, 0xFF6366F1.toInt()),
                textArgb = ColorMath.parseHex(config.themeTokens.onSurfaceHex, 0xFFF8FAFC.toInt()),
            )
        } else {
            null
        }

        val appIcons = LinkedHashMap<String, android.graphics.Bitmap>()
        packagesToLoadIcons.take(8).forEach { pkg ->
            WidgetBitmapMemory.renderAppIconBitmap(context, pkg, sizePx = 64)?.let { bmp ->
                appIcons[pkg] = bmp
            }
        }

        val hoisted = WidgetHoistedBitmaps(
            albumArt = container.liveMediaArtworkCache.currentBitmap(),
            batteryGauge = gauges?.first,
            ramGauge = gauges?.second,
            storageGauge = gauges?.third,
            appIcons = appIcons,
        )

        val renderSnapshot = WidgetRenderSnapshot(
            config = config,
            preferences = prefs,
            weather = weather,
            calendarEvents = calEvents,
            hasCalendarPermission = hasCalPerm,
            mediaTrack = mediaTrack,
            sleepTimer = sleepTimer,
            notifications = notifications,
            notificationListenerConnected = listenerConnected,
            notes = notes,
            folders = folderDisplays,
            telemetry = telemetry,
            bitmaps = hoisted,
            locale = context.resources.configuration.locales[0] ?: Locale.US,
        )

        provideContent {
            val prefsState = currentState<Preferences>()
            val expandedFolderId = prefsState[WidgetSyncCoordinator.KEY_EXPANDED_FOLDER_ID]
            RainDroidWidgetBody(
                snapshot = renderSnapshot,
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

    val containerBgColor = when (config.containerSurfaceStyle) {
        SurfaceStyle.FRAMELESS -> Color.Transparent
        SurfaceStyle.FROSTED_GLASS -> Color(
            ColorMath.withAlpha(ColorMath.parseHex(tokens.backgroundHex), tokens.surfaceAlpha.coerceIn(0.35f, 0.85f)),
        )
        SurfaceStyle.SOLID_CARD, SurfaceStyle.GRADIENT, SurfaceStyle.IMAGE_BACKDROP -> Color(
            ColorMath.withAlpha(ColorMath.parseHex(tokens.backgroundHex), tokens.surfaceAlpha.coerceIn(0.85f, 1f)),
        )
    }

    val targetColumns = GridLayoutReducer.effectiveColumns(config.canvasSpec, isDesktop = isDesktopWidth)
    val layoutSpec = GridLayoutReducer.reflowToColumns(config.canvasSpec, targetColumns)
    val rows = layoutSpec.tiles.groupBy { it.row }.toSortedMap()

    val rootMod = if (isFramelessContainer) {
        GlanceModifier
            .fillMaxSize()
            .padding(4.dp)
    } else {
        GlanceModifier
            .fillMaxSize()
            .cornerRadius(tokens.cornerRadiusDp.dp)
            .background(containerBgColor)
            .padding(8.dp)
    }

    Box(modifier = rootMod) {
        Column(modifier = GlanceModifier.fillMaxSize()) {
            if (rows.isEmpty()) {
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
                rows.entries.forEachIndexed { rowIdx, (_, rowTiles) ->
                    if (rowIdx > 0) Spacer(modifier = GlanceModifier.height(6.dp))
                    Row(
                        modifier = GlanceModifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top,
                    ) {
                        rowTiles.sortedBy { it.col }.forEachIndexed { tileIdx, tile ->
                            if (tileIdx > 0) Spacer(modifier = GlanceModifier.width(6.dp))
                            val appearance = ColorMath.resolveCardAppearance(
                                tokens = tokens,
                                containerStyle = config.containerSurfaceStyle,
                                override = tile.styleOverride,
                            )
                            Box(modifier = GlanceModifier.defaultWeight()) {
                                RenderGlanceTile(
                                    tile = tile,
                                    appearance = appearance,
                                    snapshot = snapshot,
                                    expandedFolderId = expandedFolderId,
                                )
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
                Box(
                    modifier = GlanceModifier
                        .clickable(
                            actionRunCallback<OpenWidgetCanvasActionCallback>(
                                actionParametersOf(WidgetActionKeys.APP_WIDGET_ID to config.appWidgetId),
                            ),
                        )
                        .padding(4.dp),
                ) {
                    Image(
                        provider = ImageProvider(RainDroidIcons.Gear),
                        contentDescription = "Customize widget",
                        colorFilter = ColorFilter.tint(
                            ColorMath.parseHex(tokens.mutedTextHex).toGlanceColorProvider(),
                        ),
                        modifier = GlanceModifier.size(14.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun RenderGlanceTile(
    tile: GridTileSpec,
    appearance: com.raindroid.app.core.design.ResolvedCardAppearance,
    snapshot: WidgetRenderSnapshot,
    expandedFolderId: String?,
) {
    when (tile.moduleType) {
        WidgetModuleType.CLOCK -> ClockGlanceTile(
            appearance = appearance,
            use24Hour = snapshot.preferences.use24HourClock,
            clockStyle = snapshot.preferences.clockStyle,
            locale = snapshot.locale,
        )
        WidgetModuleType.WEATHER -> WeatherGlanceTile(
            appearance = appearance,
            snapshot = snapshot.weather,
            useCelsius = snapshot.preferences.weatherUseCelsius,
            lastError = snapshot.preferences.weatherLastError,
            locale = snapshot.locale,
        )
        WidgetModuleType.CALENDAR -> CalendarGlanceTile(
            appearance = appearance,
            events = snapshot.calendarEvents,
            hasPermission = snapshot.hasCalendarPermission,
            use24Hour = snapshot.preferences.use24HourClock,
            locale = snapshot.locale,
        )
        WidgetModuleType.MEDIA -> MediaGlanceTile(
            appearance = appearance,
            track = snapshot.mediaTrack,
            artworkBitmap = snapshot.bitmaps.albumArt,
            sleepTimer = snapshot.sleepTimer,
            enableShuffle = snapshot.preferences.enableMediaShuffle,
            enableLike = snapshot.preferences.enableMediaLike,
        )
        WidgetModuleType.NOTIFICATIONS -> NotificationsGlanceTile(
            appearance = appearance,
            notifications = snapshot.notifications,
            listenerConnected = snapshot.notificationListenerConnected,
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
            )
        }
        WidgetModuleType.SMART_FOLDER -> {
            val folder = tile.folderId?.let { snapshot.folders[it] } ?: snapshot.folders.values.firstOrNull()
            FolderGlanceTile(
                appearance = appearance,
                folder = folder,
                appWidgetId = snapshot.config.appWidgetId,
                expandedFolderId = expandedFolderId,
                appIcons = snapshot.bitmaps.appIcons,
            )
        }
        WidgetModuleType.TELEMETRY -> TelemetryGlanceTile(
            appearance = appearance,
            telemetry = snapshot.telemetry,
            batteryGaugeBitmap = snapshot.bitmaps.batteryGauge,
            ramGaugeBitmap = snapshot.bitmaps.ramGauge,
            storageGaugeBitmap = snapshot.bitmaps.storageGauge,
        )
        WidgetModuleType.COMMAND_PILL -> CommandPillTile(appearance = appearance)
    }
}
