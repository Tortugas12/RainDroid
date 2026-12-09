package com.raindroid.app.widget

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.testing.unit.runGlanceAppWidgetUnitTest
import androidx.glance.testing.unit.hasContentDescription
import androidx.glance.testing.unit.hasText
import com.raindroid.app.core.design.BuiltInSkinPacks
import com.raindroid.app.core.design.BuiltInWidgetTemplates
import com.raindroid.app.core.design.CardStyleOverride
import com.raindroid.app.core.design.MeterStyle
import com.raindroid.app.core.design.SurfaceStyle
import com.raindroid.app.data.db.ChecklistItem
import com.raindroid.app.data.db.DeckItemType
import com.raindroid.app.data.db.FolderPresentationMode
import com.raindroid.app.data.prefs.AppPreferencesSnapshot
import com.raindroid.app.data.repo.DailyForecastDay
import com.raindroid.app.data.repo.DeviceTelemetrySnapshot
import com.raindroid.app.data.repo.WeatherSnapshot
import com.raindroid.app.media.AudioSource
import com.raindroid.app.media.MediaTrackState
import com.raindroid.app.media.SleepTimerState
import com.raindroid.app.widget.modules.FocusTimerSnapshot
import com.raindroid.app.widget.modules.GlanceFolderDisplay
import com.raindroid.app.widget.modules.GlanceFolderItemDisplay
import com.raindroid.app.widget.modules.GlanceNoteDisplay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RainDroidGlanceWidgetTest {

    private val sampleTelemetry = DeviceTelemetrySnapshot(
        batteryPercent = 82,
        isCharging = false,
        ramUsedPercent = 54,
        ramUsedGb = 4.3f,
        ramTotalGb = 8.0f,
        storageUsedPercent = 41,
        storageFreeGb = 128.0f,
        storageTotalGb = 256.0f,
        networkLabel = "Wi-Fi",
    )

    private val sampleWeather = WeatherSnapshot(
        locationLabel = "Seattle, WA",
        latitude = 47.6,
        longitude = -122.3,
        currentTempC = 14.0,
        weatherCode = 2,
        isDay = true,
        conditionLabel = "Partly Cloudy",
        daily = listOf(
            DailyForecastDay("2026-12-01", 2, 16.0, 9.0),
            DailyForecastDay("2026-12-02", 61, 13.0, 8.0),
            DailyForecastDay("2026-12-03", 0, 17.0, 10.0),
        ),
        fetchedAtEpochMs = 1_700_000_000L,
    )

    private val sampleNote = GlanceNoteDisplay(
        id = "note_1",
        title = "Ship List",
        body = "",
        checklist = listOf(
            ChecklistItem("c1", "Verify Glance 1.2.0", false),
            ChecklistItem("c2", "Export skin pack", true),
        ),
    )

    private val sampleFolder = GlanceFolderDisplay(
        folderId = "fld_deck",
        name = "Quick Deck",
        iconName = "widget_drawer",
        tintHex = "#38BDF8",
        presentationMode = FolderPresentationMode.POPUP_OVERLAY,
        items = listOf(
            GlanceFolderItemDisplay("i1", DeckItemType.APP, "Spotify", packageName = "com.spotify.music"),
            GlanceFolderItemDisplay("i2", DeckItemType.SHORTCUT, "GitHub", shortcutUri = "https://github.com"),
        ),
    )

    private fun buildSnapshot(
        archetype: WidgetArchetype,
        surfaceStyle: SurfaceStyle,
        canvasSpec: GridCanvasSpec,
        meterStyle: MeterStyle = MeterStyle.LINEAR_BAR,
        syncRevision: Long = 1L,
        showSettingsGear: Boolean = false,
    ): WidgetRenderSnapshot {
        val pack = when (surfaceStyle) {
            SurfaceStyle.FRAMELESS -> BuiltInSkinPacks.obsidianHud
            else -> BuiltInSkinPacks.frostedGlassDeck
        }
        return WidgetRenderSnapshot(
            config = DecodedWidgetConfig(
                appWidgetId = 7,
                displayName = archetype.defaultDisplayName,
                archetype = archetype,
                canvasSpec = canvasSpec,
                themeTokens = pack.themeTokens.copy(meterStyle = meterStyle),
                containerSurfaceStyle = surfaceStyle,
                profileId = "default",
                showSettingsGear = showSettingsGear,
                updatedAtEpochMs = 1_700_000_000L,
            ),
            preferences = AppPreferencesSnapshot(weatherUseCelsius = true),
            weather = sampleWeather,
            calendarEvents = emptyList(),
            hasCalendarPermission = true,
            mediaTrack = MediaTrackState(
                source = AudioSource.SPOTIFY,
                sourcePackage = AudioSource.SPOTIFY.packageName,
                title = "Neon Rain",
                artist = "Synthwave Collective",
                isPlaying = true,
                positionMs = 45_000L,
                durationMs = 180_000L,
                supportsShuffle = true,
                supportsLike = true,
                hasActiveSession = true,
            ),
            sleepTimer = SleepTimerState(),
            focusTimer = FocusTimerSnapshot(isRunning = false, remainingSeconds = 25 * 60),
            notifications = emptyList(),
            notificationListenerConnected = true,
            notes = listOf(sampleNote),
            folders = mapOf(sampleFolder.folderId to sampleFolder),
            telemetry = sampleTelemetry,
            bitmaps = WidgetHoistedBitmaps(),
            syncRevision = syncRevision,
        )
    }

    @Test
    fun rendersFramelessObsidianHudWithCircularGaugeFallbackAndMedia() = runGlanceAppWidgetUnitTest {
        setAppWidgetSize(DpSize(360.dp, 300.dp))
        val snapshot = buildSnapshot(
            archetype = WidgetArchetype.FULL_DECK,
            surfaceStyle = SurfaceStyle.FRAMELESS,
            canvasSpec = BuiltInSkinPacks.obsidianHud.sampleCanvasSpec,
            meterStyle = MeterStyle.CIRCULAR_GAUGE,
        )
        provideComposable {
            RainDroidWidgetBody(snapshot = snapshot, expandedFolderId = null)
        }
        onNode(hasText("Neon Rain")).assertExists()
        onNode(hasText("Synthwave Collective")).assertExists()
        onNode(hasText("Spotify · Playing")).assertExists()
        onNode(hasContentDescription("Pause")).assertExists()
        onNode(hasContentDescription("Previous")).assertExists()
        onNode(hasContentDescription("Next")).assertExists()
        onNode(hasContentDescription("Customize widget")).assertDoesNotExist()
        onNode(hasText("Partly Cloudy")).assertExists()
        onNode(hasText("BAT")).assertExists()
        onNode(hasText("82%")).assertExists()
    }

    @Test
    fun rendersSiblingTwoColumnSlotsAndStackedModulesWithTextClock() = runGlanceAppWidgetUnitTest {
        setAppWidgetSize(DpSize(360.dp, 320.dp))
        val canvas = GridCanvasSpec(
            columnsPhone = 4,
            tiles = listOf(
                GridTileSpec("c_clk", WidgetModuleType.CLOCK, 0, 0, 2, 1),
                GridTileSpec("c_wth", WidgetModuleType.WEATHER, 2, 0, 2, 1),
                GridTileSpec(
                    id = "c_med",
                    moduleType = WidgetModuleType.MEDIA,
                    col = 0,
                    row = 1,
                    colSpan = 2,
                    rowSpan = 1,
                    stackedModules = listOf(WidgetModuleType.MEDIA, WidgetModuleType.NOTES),
                ),
                GridTileSpec("c_cal", WidgetModuleType.CALENDAR, 2, 1, 2, 1),
            ),
        )
        val snapshot = buildSnapshot(
            archetype = WidgetArchetype.FULL_DECK,
            surfaceStyle = SurfaceStyle.FROSTED_GLASS,
            canvasSpec = canvas,
        )
        provideComposable {
            RainDroidWidgetBody(
                snapshot = snapshot,
                expandedFolderId = null,
            )
        }
        onNode(hasText("Partly Cloudy")).assertExists()
        onNode(hasText("Neon Rain")).assertExists()
        onNode(hasText("Synthwave Collective")).assertExists()
        onNode(hasText("Clear schedule ahead")).assertExists()
        onNode(hasContentDescription("Pause")).assertExists()
    }

    @Test
    fun rendersFrostedGlassModularGridWithLinearMetersAndInteractiveChecklist() = runGlanceAppWidgetUnitTest {
        setAppWidgetSize(DpSize(360.dp, 260.dp))
        val canvas = GridCanvasSpec(
            columnsPhone = 4,
            tiles = listOf(
                GridTileSpec(
                    id = "t_tel",
                    moduleType = WidgetModuleType.TELEMETRY,
                    col = 0,
                    row = 0,
                    colSpan = 2,
                    rowSpan = 1,
                    styleOverride = CardStyleOverride(meterStyle = MeterStyle.LINEAR_BAR),
                ),
                GridTileSpec(
                    id = "t_notes",
                    moduleType = WidgetModuleType.NOTES,
                    col = 2,
                    row = 0,
                    colSpan = 2,
                    rowSpan = 1,
                ),
            ),
        )
        val snapshot = buildSnapshot(
            archetype = WidgetArchetype.MODULAR_GRID,
            surfaceStyle = SurfaceStyle.FROSTED_GLASS,
            canvasSpec = canvas,
            meterStyle = MeterStyle.LINEAR_BAR,
        )
        provideComposable {
            RainDroidWidgetBody(snapshot = snapshot, expandedFolderId = null)
        }
        onNode(hasText("Verify Glance 1.2.0")).assertExists()
        onNode(hasText("Export skin pack")).assertExists()
        onNode(hasText("82%")).assertExists()
    }

    @Test
    fun rendersAllSixNewBuiltInCardsInProportionalGrid() = runGlanceAppWidgetUnitTest {
        setAppWidgetSize(DpSize(380.dp, 420.dp))
        val canvas = GridCanvasSpec(
            columnsPhone = 4,
            tiles = listOf(
                GridTileSpec("c_analog", WidgetModuleType.ANALOG_CLOCK, 0, 0, 2, 1),
                GridTileSpec(
                    id = "c_countdown",
                    moduleType = WidgetModuleType.COUNTDOWN,
                    col = 2,
                    row = 0,
                    colSpan = 2,
                    rowSpan = 1,
                    customConfigJson = TileConfigCodec.encodeCountdown(CountdownTileConfig("Alpha Launch", "2027-06-01")),
                ),
                GridTileSpec("c_focus", WidgetModuleType.FOCUS_TIMER, 0, 1, 2, 1),
                GridTileSpec("c_bat", WidgetModuleType.BATTERY_DETAIL, 2, 1, 2, 1),
                GridTileSpec("c_dock", WidgetModuleType.SMART_FOLDER, 0, 2, 2, 1, folderId = "fld_deck"),
                GridTileSpec(
                    id = "c_banner",
                    moduleType = WidgetModuleType.CUSTOM_BANNER,
                    col = 2,
                    row = 2,
                    colSpan = 2,
                    rowSpan = 1,
                    customConfigJson = TileConfigCodec.encodeBanner(CustomBannerTileConfig("Deep Focus", "HUD Active")),
                ),
            ),
        )
        val snapshot = buildSnapshot(
            archetype = WidgetArchetype.FULL_DECK,
            surfaceStyle = SurfaceStyle.FROSTED_GLASS,
            canvasSpec = canvas,
            syncRevision = 42L,
        )
        provideComposable {
            RainDroidWidgetBody(snapshot = snapshot, expandedFolderId = null)
        }
        onNode(hasText("Alpha Launch")).assertExists()
        onNode(hasText("25:00")).assertExists()
        onNode(hasText("82%")).assertExists()
        onNode(hasText("Deep Focus")).assertExists()
        onNode(hasContentDescription("Spotify")).assertExists()
    }

    @Test
    fun rendersSmartFolderTile() = runGlanceAppWidgetUnitTest {
        setAppWidgetSize(DpSize(240.dp, 160.dp))
        val folderSnap = buildSnapshot(
            archetype = WidgetArchetype.SMART_FOLDER_TILE,
            surfaceStyle = SurfaceStyle.FROSTED_GLASS,
            canvasSpec = GridCanvasSpec(
                tiles = listOf(GridTileSpec("f1", WidgetModuleType.SMART_FOLDER, 0, 0, 2, 1, folderId = "fld_deck")),
            ),
        )
        provideComposable {
            RainDroidWidgetBody(snapshot = folderSnap, expandedFolderId = null)
        }
        onNode(hasContentDescription("Spotify")).assertExists()
        onNode(hasContentDescription("GitHub")).assertExists()
    }

    @Test
    fun rendersQuickDockLauncherStripExcludesInternalWidgetsAndShowsOpenDockButton() = runGlanceAppWidgetUnitTest {
        setAppWidgetSize(DpSize(320.dp, 180.dp))
        val mixedFolder = GlanceFolderDisplay(
            folderId = "fld_mixed",
            name = "Quick Dock",
            iconName = "widget_drawer",
            tintHex = "#38BDF8",
            presentationMode = FolderPresentationMode.POPUP_OVERLAY,
            items = listOf(
                GlanceFolderItemDisplay("i1", DeckItemType.APP, "Spotify", packageName = "com.spotify.music"),
                GlanceFolderItemDisplay("i2", DeckItemType.SHORTCUT, "GitHub", shortcutUri = "https://github.com"),
                GlanceFolderItemDisplay("i3", DeckItemType.INTERNAL_WIDGET, "Hidden Telemetry"),
            ),
        )
        val snap = buildSnapshot(
            archetype = WidgetArchetype.SMART_FOLDER_TILE,
            surfaceStyle = SurfaceStyle.FROSTED_GLASS,
            canvasSpec = GridCanvasSpec(
                tiles = listOf(GridTileSpec("f_strip", WidgetModuleType.SMART_FOLDER, 0, 0, 4, 1, folderId = "fld_mixed")),
            ),
        ).let { base ->
            base.copy(folders = mapOf(mixedFolder.folderId to mixedFolder))
        }
        provideComposable {
            RainDroidWidgetBody(snapshot = snap, expandedFolderId = null)
        }
        onNode(hasContentDescription("Spotify")).assertExists()
        onNode(hasContentDescription("GitHub")).assertExists()
        onNode(hasText("Dock")).assertExists()
        onNode(hasText("+1")).assertDoesNotExist()
        onNode(hasText("+1 Dock")).assertDoesNotExist()
        onNode(hasText("Hidden Telemetry")).assertDoesNotExist()
    }

    @Test
    fun rendersQuickDockCompactButtonMode() = runGlanceAppWidgetUnitTest {
        setAppWidgetSize(DpSize(240.dp, 110.dp))
        val dockFolder = sampleFolder.copy(name = "Quick Dock")
        val snap = buildSnapshot(
            archetype = WidgetArchetype.SMART_FOLDER_TILE,
            surfaceStyle = SurfaceStyle.FROSTED_GLASS,
            canvasSpec = GridCanvasSpec(
                tiles = listOf(
                    GridTileSpec(
                        id = "f_compact",
                        moduleType = WidgetModuleType.SMART_FOLDER,
                        col = 0,
                        row = 0,
                        colSpan = 2,
                        rowSpan = 1,
                        folderId = dockFolder.folderId,
                        customConfigJson = TileConfigCodec.encodeQuickDock(
                            QuickDockTileConfig(cardStyle = QuickDockCardStyle.COMPACT_BUTTON),
                        ),
                    ),
                ),
            ),
        ).let { base ->
            base.copy(folders = mapOf(dockFolder.folderId to dockFolder))
        }
        provideComposable {
            RainDroidWidgetBody(snapshot = snap, expandedFolderId = null)
        }
        onNode(hasText("Open Dock")).assertExists()
        onNode(hasContentDescription("Spotify")).assertDoesNotExist()
    }

    @Test
    fun rendersWeatherTileWithoutForecastStripWhenDisabled() = runGlanceAppWidgetUnitTest {
        setAppWidgetSize(DpSize(320.dp, 200.dp))
        val snap = buildSnapshot(
            archetype = WidgetArchetype.MODULAR_GRID,
            surfaceStyle = SurfaceStyle.FROSTED_GLASS,
            canvasSpec = GridCanvasSpec(
                tiles = listOf(
                    GridTileSpec(
                        id = "w_no_forecast",
                        moduleType = WidgetModuleType.WEATHER,
                        col = 0,
                        row = 0,
                        colSpan = 2,
                        rowSpan = 1,
                        customConfigJson = TileConfigCodec.encodeWeather(
                            WeatherTileConfig(showForecast = false),
                        ),
                    ),
                ),
            ),
        )
        provideComposable {
            RainDroidWidgetBody(snapshot = snap, expandedFolderId = null)
        }
        onNode(hasText("14°C")).assertExists()
        onNode(hasText("Partly Cloudy")).assertExists()
        onNode(hasText("Tue")).assertDoesNotExist()
        onNode(hasText("Wed")).assertDoesNotExist()
        onNode(hasText("Thu")).assertDoesNotExist()
    }

    @Test
    fun rendersCommandPill() = runGlanceAppWidgetUnitTest {
        setAppWidgetSize(DpSize(240.dp, 80.dp))
        val cmdSnap = buildSnapshot(
            archetype = WidgetArchetype.COMMAND_PILL,
            surfaceStyle = SurfaceStyle.FROSTED_GLASS,
            canvasSpec = GridCanvasSpec(
                tiles = listOf(GridTileSpec("c1", WidgetModuleType.COMMAND_PILL, 0, 0, 4, 1)),
            ),
        )
        provideComposable {
            RainDroidWidgetBody(snapshot = cmdSnap, expandedFolderId = null)
        }
        onNode(hasText("Search apps, folders, math…")).assertExists()
    }

    @Test
    fun rendersEmptyCanvasState() = runGlanceAppWidgetUnitTest {
        setAppWidgetSize(DpSize(240.dp, 110.dp))
        val emptySnap = buildSnapshot(
            archetype = WidgetArchetype.FULL_DECK,
            surfaceStyle = SurfaceStyle.FRAMELESS,
            canvasSpec = GridCanvasSpec(tiles = emptyList()),
        )
        provideComposable {
            RainDroidWidgetBody(snapshot = emptySnap, expandedFolderId = null)
        }
        onNode(hasText("Tap to customize Main HUD")).assertExists()
    }

    @Test
    fun allFifteenActionCallbacksHavePublicZeroArgConstructors() {
        val callbacks: List<Class<out ActionCallback>> = listOf(
            LaunchAppActionCallback::class.java,
            OpenShortcutActionCallback::class.java,
            ToggleChecklistItemActionCallback::class.java,
            ToggleInlineFolderActionCallback::class.java,
            OpenSmartFolderPopupActionCallback::class.java,
            MediaTransportActionCallback::class.java,
            OpenActiveMediaAppActionCallback::class.java,
            OpenMediaHubActionCallback::class.java,
            VolumeStepActionCallback::class.java,
            FocusTimerActionCallback::class.java,
            CycleSleepTimerActionCallback::class.java,
            SwitchMediaSourceActionCallback::class.java,
            CycleWidgetPageActionCallback::class.java,
            OpenWidgetCanvasActionCallback::class.java,
            OpenCommandPaletteActionCallback::class.java,
            OpenClockAppActionCallback::class.java,
            OpenCalendarAppActionCallback::class.java,
            OpenCardDetailPopupActionCallback::class.java,
        )
        assertEquals(18, callbacks.size)
        callbacks.forEach { clazz ->
            val instance = clazz.getDeclaredConstructor().newInstance()
            assertNotNull("Zero-arg constructor failed for ${clazz.simpleName}", instance)
            assertTrue(clazz.constructors.all { it.parameterCount == 0 })
        }
    }

    @Test
    fun adaptiveColumnCalculationScalesWithWidth() {
        assertEquals(2, WidgetBitmapMemory.calculateAdaptiveColumnCount(widthDp = 120f))
        assertEquals(3, WidgetBitmapMemory.calculateAdaptiveColumnCount(widthDp = 210f))
        assertEquals(5, WidgetBitmapMemory.calculateAdaptiveColumnCount(widthDp = 360f, maxColumns = 5))
    }

    @Test
    fun rendersBentoLaunchpadDefaultWithStatusBarAgendaMediaAndCommandDock() = runGlanceAppWidgetUnitTest {
        setAppWidgetSize(DpSize(360.dp, 340.dp))
        val snap = buildSnapshot(
            archetype = WidgetArchetype.FULL_DECK,
            surfaceStyle = SurfaceStyle.FRAMELESS,
            canvasSpec = BuiltInWidgetTemplates.bentoLaunchpad.canvasSpec,
        )
        provideComposable {
            RainDroidWidgetBody(snapshot = snap, expandedFolderId = null)
        }
        onNode(hasText("14°C")).assertExists()
        onNode(hasText("82%")).assertExists()
        onNode(hasText("Clear schedule ahead")).assertExists()
        onNode(hasText("Neon Rain")).assertExists()
        onNode(hasContentDescription("Pause")).assertExists()
        onNode(hasText("Search apps, folders, math…")).assertExists()
    }

    @Test
    fun rendersCommandDockWithPinnedAppsAndSearchPill() = runGlanceAppWidgetUnitTest {
        setAppWidgetSize(DpSize(360.dp, 88.dp))
        val dockCfg = CommandDockTileConfig(
            showSearchPill = true,
            dockApps = listOf(
                PinnedDockApp("com.example.mail", label = "Mail"),
                PinnedDockApp("com.example.cam", label = "Camera"),
            ),
        )
        val snap = buildSnapshot(
            archetype = WidgetArchetype.COMMAND_PILL,
            surfaceStyle = SurfaceStyle.FROSTED_GLASS,
            canvasSpec = GridCanvasSpec(
                columnsPhone = 4,
                tiles = listOf(
                    GridTileSpec(
                        id = "cmd_dock",
                        moduleType = WidgetModuleType.COMMAND_PILL,
                        col = 0,
                        row = 0,
                        colSpan = 4,
                        rowSpan = 1,
                        customConfigJson = TileConfigCodec.encodeCommandDock(dockCfg),
                    ),
                ),
            ),
        )
        provideComposable {
            RainDroidWidgetBody(snapshot = snap, expandedFolderId = null)
        }
        onNode(hasText("Search")).assertExists()
        onNode(hasContentDescription("Mail")).assertExists()
        onNode(hasContentDescription("Camera")).assertExists()
    }

    @Test
    fun weatherTileHidesForecastWhenHeightBelowBudgetToPreventClipping() = runGlanceAppWidgetUnitTest {
        setAppWidgetSize(DpSize(220.dp, 100.dp))
        val snap = buildSnapshot(
            archetype = WidgetArchetype.MODULAR_GRID,
            surfaceStyle = SurfaceStyle.FROSTED_GLASS,
            canvasSpec = GridCanvasSpec(
                tiles = listOf(
                    GridTileSpec(
                        id = "w_tight",
                        moduleType = WidgetModuleType.WEATHER,
                        col = 0,
                        row = 0,
                        colSpan = 2,
                        rowSpan = 1,
                        customConfigJson = TileConfigCodec.encodeWeather(WeatherTileConfig(showForecast = true)),
                    ),
                ),
            ),
        )
        provideComposable {
            RainDroidWidgetBody(snapshot = snap, expandedFolderId = null)
        }
        onNode(hasText("14°C")).assertExists()
        onNode(hasText("Tue")).assertDoesNotExist()
        onNode(hasText("Wed")).assertDoesNotExist()
    }

    @Test
    fun batteryTileUsesShortSubtitleInNarrowHalfWidthSlot() = runGlanceAppWidgetUnitTest {
        setAppWidgetSize(DpSize(180.dp, 110.dp))
        val snap = buildSnapshot(
            archetype = WidgetArchetype.MODULAR_GRID,
            surfaceStyle = SurfaceStyle.FROSTED_GLASS,
            canvasSpec = GridCanvasSpec(
                tiles = listOf(
                    GridTileSpec("bat_narrow", WidgetModuleType.BATTERY_DETAIL, 0, 0, 2, 1),
                ),
            ),
        )
        provideComposable {
            RainDroidWidgetBody(snapshot = snap, expandedFolderId = null)
        }
        onNode(hasText("82%")).assertExists()
        onNode(hasText("On Battery")).assertExists()
        onNode(hasText("On Battery · Wi-Fi")).assertDoesNotExist()
    }

    @Test
    fun quickDockLauncherStripRendersAppsAtStandardHeight() = runGlanceAppWidgetUnitTest {
        setAppWidgetSize(DpSize(340.dp, 110.dp))
        val snap = buildSnapshot(
            archetype = WidgetArchetype.MODULAR_GRID,
            surfaceStyle = SurfaceStyle.FROSTED_GLASS,
            canvasSpec = GridCanvasSpec(
                columnsPhone = 4,
                tiles = listOf(
                    GridTileSpec(
                        id = "dock_std",
                        moduleType = WidgetModuleType.SMART_FOLDER,
                        col = 0,
                        row = 0,
                        colSpan = 4,
                        rowSpan = 1,
                        folderId = sampleFolder.folderId,
                        customConfigJson = TileConfigCodec.encodeQuickDock(
                            QuickDockTileConfig(
                                cardStyle = QuickDockCardStyle.LAUNCHER_STRIP,
                                maxSlots = 4,
                            ),
                        ),
                    ),
                ),
            ),
        )
        provideComposable {
            RainDroidWidgetBody(snapshot = snap, expandedFolderId = null)
        }
        onNode(hasContentDescription("Spotify")).assertExists()
        onNode(hasContentDescription("GitHub")).assertExists()
    }

    @Test
    fun quickDockLauncherStripKeepsIconsVisibleAtCompactHeight() = runGlanceAppWidgetUnitTest {
        setAppWidgetSize(DpSize(340.dp, 64.dp))
        val snap = buildSnapshot(
            archetype = WidgetArchetype.MODULAR_GRID,
            surfaceStyle = SurfaceStyle.FROSTED_GLASS,
            canvasSpec = GridCanvasSpec(
                columnsPhone = 4,
                tiles = listOf(
                    GridTileSpec(
                        id = "dock_cramped",
                        moduleType = WidgetModuleType.SMART_FOLDER,
                        col = 0,
                        row = 0,
                        colSpan = 4,
                        rowSpan = 1,
                        folderId = sampleFolder.folderId,
                        customConfigJson = TileConfigCodec.encodeQuickDock(
                            QuickDockTileConfig(
                                cardStyle = QuickDockCardStyle.LAUNCHER_STRIP,
                                maxSlots = 4,
                            ),
                        ),
                    ),
                ),
            ),
        )
        provideComposable {
            RainDroidWidgetBody(snapshot = snap, expandedFolderId = null)
        }
        onNode(hasContentDescription("Spotify")).assertExists()
        onNode(hasContentDescription("GitHub")).assertExists()
    }

    @Test
    fun squareMediaTileRendersFullTransportControls() = runGlanceAppWidgetUnitTest {
        setAppWidgetSize(DpSize(180.dp, 180.dp))
        val snap = buildSnapshot(
            archetype = WidgetArchetype.MODULAR_GRID,
            surfaceStyle = SurfaceStyle.FROSTED_GLASS,
            canvasSpec = GridCanvasSpec(
                columnsPhone = 2,
                tiles = listOf(
                    GridTileSpec(
                        id = "media_sq",
                        moduleType = WidgetModuleType.MEDIA,
                        col = 0,
                        row = 0,
                        colSpan = 2,
                        rowSpan = 2,
                    ),
                ),
            ),
        )
        provideComposable {
            RainDroidWidgetBody(snapshot = snap, expandedFolderId = null)
        }
        onNode(hasContentDescription("Previous")).assertExists()
        onNode(hasContentDescription("Pause")).assertExists()
        onNode(hasContentDescription("Next")).assertExists()
    }

    @Test
    fun quickDockFloatingShelfShowsAccentDockPillAndAllApps() = runGlanceAppWidgetUnitTest {
        setAppWidgetSize(DpSize(360.dp, 110.dp))
        val mixedFolder = GlanceFolderDisplay(
            folderId = "fld_shelf",
            name = "Quick Dock",
            iconName = "widget_drawer",
            tintHex = "#38BDF8",
            presentationMode = FolderPresentationMode.POPUP_OVERLAY,
            items = listOf(
                GlanceFolderItemDisplay("i1", DeckItemType.APP, "Spotify", packageName = "com.spotify.music"),
                GlanceFolderItemDisplay("i2", DeckItemType.SHORTCUT, "GitHub", shortcutUri = "https://github.com"),
                GlanceFolderItemDisplay("i3", DeckItemType.INTERNAL_WIDGET, "Hidden Telemetry"),
            ),
        )
        val snap = buildSnapshot(
            archetype = WidgetArchetype.SMART_FOLDER_TILE,
            surfaceStyle = SurfaceStyle.FROSTED_GLASS,
            canvasSpec = GridCanvasSpec(
                columnsPhone = 4,
                tiles = listOf(
                    GridTileSpec("f_shelf", WidgetModuleType.SMART_FOLDER, 0, 0, 4, 1, folderId = "fld_shelf"),
                ),
            ),
        ).copy(folders = mapOf(mixedFolder.folderId to mixedFolder))
        provideComposable {
            RainDroidWidgetBody(snapshot = snap, expandedFolderId = null)
        }
        onNode(hasContentDescription("Spotify")).assertExists()
        onNode(hasContentDescription("GitHub")).assertExists()
        onNode(hasText("Dock")).assertExists()
        onNode(hasText("+1")).assertDoesNotExist()
        onNode(hasText("+1 Dock")).assertDoesNotExist()
        onNode(hasText("Hidden Telemetry")).assertDoesNotExist()
    }

    @Test
    fun quickDockWithTwoAppsStillShowsDockPill() = runGlanceAppWidgetUnitTest {
        setAppWidgetSize(DpSize(360.dp, 110.dp))
        val twoAppFolder = GlanceFolderDisplay(
            folderId = "fld_two",
            name = "Quick Dock",
            iconName = "folder",
            tintHex = "#38BDF8",
            presentationMode = FolderPresentationMode.POPUP_OVERLAY,
            items = listOf(
                GlanceFolderItemDisplay("i1", DeckItemType.APP, "Spotify", packageName = "com.spotify.music"),
                GlanceFolderItemDisplay("i2", DeckItemType.APP, "Maps", packageName = "com.google.android.apps.maps"),
            ),
        )
        val snap = buildSnapshot(
            archetype = WidgetArchetype.SMART_FOLDER_TILE,
            surfaceStyle = SurfaceStyle.FROSTED_GLASS,
            canvasSpec = GridCanvasSpec(
                columnsPhone = 4,
                tiles = listOf(
                    GridTileSpec("f_two", WidgetModuleType.SMART_FOLDER, 0, 0, 4, 1, folderId = "fld_two"),
                ),
            ),
        ).copy(folders = mapOf(twoAppFolder.folderId to twoAppFolder))
        provideComposable {
            RainDroidWidgetBody(snapshot = snap, expandedFolderId = null)
        }
        onNode(hasContentDescription("Spotify")).assertExists()
        onNode(hasContentDescription("Maps")).assertExists()
        onNode(hasText("Dock")).assertExists()
    }

    @Test
    fun wideCommandPillShowsFullBleedSearchAndCommandBadge() = runGlanceAppWidgetUnitTest {
        setAppWidgetSize(DpSize(360.dp, 88.dp))
        val cmdSnap = buildSnapshot(
            archetype = WidgetArchetype.COMMAND_PILL,
            surfaceStyle = SurfaceStyle.FROSTED_GLASS,
            canvasSpec = GridCanvasSpec(
                columnsPhone = 4,
                tiles = listOf(GridTileSpec("c_wide", WidgetModuleType.COMMAND_PILL, 0, 0, 4, 1)),
            ),
        )
        provideComposable {
            RainDroidWidgetBody(snapshot = cmdSnap, expandedFolderId = null)
        }
        onNode(hasText("Search apps, folders, math…")).assertExists()
        onNode(hasText("⌘")).assertExists()
    }

    @Test
    fun rendersExpandedNotesAndCountdownInTallWidget() = runGlanceAppWidgetUnitTest {
        setAppWidgetSize(DpSize(360.dp, 340.dp))
        val tallNote = GlanceNoteDisplay(
            id = "note_tall",
            title = "Release Checklist",
            body = "",
            checklist = listOf(
                ChecklistItem("t1", "Verify resize handling", true),
                ChecklistItem("t2", "Verify media refresh", true),
                ChecklistItem("t3", "Audit popup icons", false),
                ChecklistItem("t4", "Check floating dock", false),
                ChecklistItem("t5", "Check full-bleed search", false),
                ChecklistItem("t6", "Run full lint gate", false),
            ),
        )
        val snap = buildSnapshot(
            archetype = WidgetArchetype.MODULAR_GRID,
            surfaceStyle = SurfaceStyle.FROSTED_GLASS,
            canvasSpec = GridCanvasSpec(
                columnsPhone = 4,
                tiles = listOf(
                    GridTileSpec("n_tall", WidgetModuleType.NOTES, 0, 0, 2, 1),
                    GridTileSpec(
                        id = "cd_tall",
                        moduleType = WidgetModuleType.COUNTDOWN,
                        col = 2,
                        row = 0,
                        colSpan = 2,
                        rowSpan = 1,
                        customConfigJson = TileConfigCodec.encodeCountdown(
                            CountdownTileConfig("Alpha Launch", "2027-06-01"),
                        ),
                    ),
                ),
            ),
        ).copy(notes = listOf(tallNote))
        provideComposable {
            RainDroidWidgetBody(snapshot = snap, expandedFolderId = null)
        }
        tallNote.checklist.forEach { item ->
            onNode(hasText(item.text)).assertExists()
        }
        onNode(hasText("Alpha Launch")).assertExists()
        onNode(hasText("2027-06-01")).assertExists()
    }
}
