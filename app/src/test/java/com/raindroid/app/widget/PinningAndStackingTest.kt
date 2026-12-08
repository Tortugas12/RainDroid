package com.raindroid.app.widget

import com.raindroid.app.core.decks.SmartDeckEngine
import com.raindroid.app.core.design.BuiltInSkinPacks
import com.raindroid.app.core.design.BuiltInWidgetTemplates
import com.raindroid.app.core.design.CardStyleOverride
import com.raindroid.app.core.design.SurfaceStyle
import com.raindroid.app.core.design.ThemePresetId
import com.raindroid.app.core.design.ThemeTokens
import com.raindroid.app.core.design.WidgetDesignTemplate
import com.raindroid.app.data.db.SavedWidgetDesignDao
import com.raindroid.app.data.db.SavedWidgetDesignEntity
import com.raindroid.app.data.db.SmartDeckProfileEntity
import com.raindroid.app.data.db.SmartDeckTriggerType
import com.raindroid.app.data.db.StylePresetDao
import com.raindroid.app.data.db.StylePresetEntity
import com.raindroid.app.data.db.WidgetConfigDao
import com.raindroid.app.data.db.WidgetConfigEntity
import com.raindroid.app.ui.canvas.CanvasDraftCodec
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Verifies rev_02/rev_03 Pinning fidelity, CardStyleOverride.showHeader = false & showSettingsGear = false defaults,
 * CanvasDraftCodec rotation/dirty state, Stacked Multi-Page Widget Slot wrap-around, and Smart Deck triggers.
 */
class PinningAndStackingTest {

    @Test
    fun cardStyleOverrideShowHeaderAndSettingsGearDefaultToFalse() {
        assertFalse(CardStyleOverride().showHeader)
        BuiltInSkinPacks.all.forEach { pack ->
            assertFalse("Skin pack ${pack.id} defaultCardOverride should keep showHeader=false", pack.defaultCardOverride.showHeader)
        }
        val entity = WidgetConfigEntity(
            appWidgetId = 1,
            displayName = "Default",
            canvasSpecJson = "{}",
            themeTokensJson = "{}",
            updatedAtEpochMs = 0L,
        )
        assertFalse(entity.showSettingsGear)

        val repo = WidgetConfigRepository(NoOpWidgetConfigDao, NoOpStylePresetDao, NoOpSavedDesignDao)
        WidgetArchetype.entries.forEach { archetype ->
            assertFalse(
                "Archetype $archetype should default showSettingsGear=false",
                repo.buildDefaultConfig(10, archetype).showSettingsGear,
            )
        }
    }

    @Test
    fun canvasDraftCodecRoundTripsAndDetectsUnsavedChangesIgnoringTimestamp() {
        val repo = WidgetConfigRepository(NoOpWidgetConfigDao, NoOpStylePresetDao, NoOpSavedDesignDao)
        val initial = repo.instantiateFromTemplate(
            appWidgetId = -1,
            template = BuiltInWidgetTemplates.obsidianHud,
            defaultFolderId = "fld_1",
        )
        val initialJson = CanvasDraftCodec.encode(initial)
        val decoded = CanvasDraftCodec.decode(initialJson)
        assertNotNull(decoded)
        assertEquals(initial.displayName, decoded!!.displayName)
        assertEquals(initial.canvasSpec, decoded.canvasSpec)
        assertEquals(initial.themeTokens, decoded.themeTokens)

        // Changing updatedAtEpochMs alone does NOT mark the draft dirty
        val timestampOnly = initial.copy(updatedAtEpochMs = initial.updatedAtEpochMs + 99_999L)
        assertFalse(CanvasDraftCodec.isDirty(initialJson, CanvasDraftCodec.encode(timestampOnly)))

        // Changing displayName, tiles, or theme tokens DOES mark dirty
        val renamed = initial.copy(displayName = "Edited HUD")
        assertTrue(CanvasDraftCodec.isDirty(initialJson, CanvasDraftCodec.encode(renamed)))
    }

    @Test
    fun instantiateFromTemplatePreservesExactCanvasSpecAndThemeTokens() {
        val repo = WidgetConfigRepository(NoOpWidgetConfigDao, NoOpStylePresetDao, NoOpSavedDesignDao)
        val customTemplate = WidgetDesignTemplate(
            designId = "design_custom_cyber",
            name = "My Homelab Cyber HUD",
            category = "Custom",
            tagline = "Custom webhook & telemetry layout",
            archetype = WidgetArchetype.MODULAR_GRID,
            containerSurfaceStyle = SurfaceStyle.SOLID_CARD,
            themeTokens = BuiltInSkinPacks.cyberTelemetry.themeTokens.copy(
                presetId = ThemePresetId.CUSTOM,
                accentHex = "#F43F5E",
            ),
            canvasSpec = GridCanvasSpec(
                columnsPhone = 4,
                columnsDesktop = 6,
                minRows = 2,
                tiles = listOf(
                    GridTileSpec("t_hook", WidgetModuleType.WEBHOOK, 0, 0, 2, 1),
                    GridTileSpec("t_tel", WidgetModuleType.TELEMETRY, 2, 0, 2, 1),
                    GridTileSpec("t_fld", WidgetModuleType.SMART_FOLDER, 0, 1, 4, 1),
                ),
            ),
            isBuiltIn = false,
        )

        val instantiated = repo.instantiateFromTemplate(
            appWidgetId = 42,
            template = customTemplate,
            defaultFolderId = "fld_default",
        )

        assertEquals(42, instantiated.appWidgetId)
        assertEquals("My Homelab Cyber HUD", instantiated.displayName)
        assertEquals(WidgetArchetype.MODULAR_GRID, instantiated.archetype)
        assertEquals(SurfaceStyle.SOLID_CARD, instantiated.containerSurfaceStyle)
        assertEquals("#F43F5E", instantiated.themeTokens.accentHex)
        assertEquals(3, instantiated.canvasSpec.tiles.size)
        assertEquals(WidgetModuleType.WEBHOOK, instantiated.canvasSpec.tiles[0].moduleType)
        assertEquals("fld_default", instantiated.canvasSpec.tiles[2].folderId)
        assertFalse(instantiated.showSettingsGear)

        // Also verify built-in template preservation
        val builtIn = repo.instantiateFromTemplate(99, BuiltInWidgetTemplates.cyberSystemMonitor)
        assertEquals(BuiltInWidgetTemplates.cyberSystemMonitor.canvasSpec, builtIn.canvasSpec)
        assertEquals(BuiltInWidgetTemplates.cyberSystemMonitor.themeTokens, builtIn.themeTokens)
        assertFalse(builtIn.showSettingsGear)
    }

    @Test
    fun cycleStackedTileWrapsAroundAndUpdateStackCapsAt3() {
        val initialSpec = GridCanvasSpec(
            tiles = listOf(
                GridTileSpec(
                    id = "slot_1",
                    moduleType = WidgetModuleType.CLOCK,
                    col = 0,
                    row = 0,
                    colSpan = 2,
                    rowSpan = 1,
                ),
            ),
        )

        val stacked = GridLayoutReducer.updateTileStack(
            spec = initialSpec,
            tileId = "slot_1",
            stackedModules = listOf(
                WidgetModuleType.CLOCK,
                WidgetModuleType.WEATHER,
                WidgetModuleType.WEBHOOK,
                WidgetModuleType.CALENDAR, // 4th should be capped to max 3
            ),
        )
        val tile0 = stacked.tiles.first()
        assertEquals(3, tile0.stackedModules.size)
        assertEquals(0, tile0.activeStackIndex)
        assertEquals(WidgetModuleType.CLOCK, tile0.effectiveModuleType())

        val step1 = GridLayoutReducer.cycleStackedTile(stacked, "slot_1")
        assertEquals(1, step1.tiles.first().activeStackIndex)
        assertEquals(WidgetModuleType.WEATHER, step1.tiles.first().effectiveModuleType())

        val step2 = GridLayoutReducer.cycleStackedTile(step1, "slot_1")
        assertEquals(2, step2.tiles.first().activeStackIndex)
        assertEquals(WidgetModuleType.WEBHOOK, step2.tiles.first().effectiveModuleType())

        val step3 = GridLayoutReducer.cycleStackedTile(step2, "slot_1")
        assertEquals(0, step3.tiles.first().activeStackIndex)
        assertEquals(WidgetModuleType.CLOCK, step3.tiles.first().effectiveModuleType())
    }

    @Test
    fun cycleStackedTileBidirectionalAndPagerStyleUpdate() {
        val initialSpec = GridCanvasSpec(
            tiles = listOf(
                GridTileSpec(
                    id = "slot_1",
                    moduleType = WidgetModuleType.CLOCK,
                    col = 0,
                    row = 0,
                    colSpan = 2,
                    rowSpan = 1,
                    stackedModules = listOf(
                        WidgetModuleType.CLOCK,
                        WidgetModuleType.WEATHER,
                        WidgetModuleType.NOTES,
                    ),
                ),
            ),
        )

        val backFromZero = GridLayoutReducer.cycleStackedTile(initialSpec, "slot_1", delta = -1)
        assertEquals(2, backFromZero.tiles.first().activeStackIndex)
        assertEquals(WidgetModuleType.NOTES, backFromZero.tiles.first().effectiveModuleType())

        val backOneMore = GridLayoutReducer.cycleStackedTile(backFromZero, "slot_1", delta = -1)
        assertEquals(1, backOneMore.tiles.first().activeStackIndex)
        assertEquals(WidgetModuleType.WEATHER, backOneMore.tiles.first().effectiveModuleType())

        val forwardWrap = GridLayoutReducer.cycleStackedTile(backFromZero, "slot_1", delta = 1)
        assertEquals(0, forwardWrap.tiles.first().activeStackIndex)
        assertEquals(WidgetModuleType.CLOCK, forwardWrap.tiles.first().effectiveModuleType())

        val styled = GridLayoutReducer.updateTileStackPagerStyle(
            spec = initialSpec,
            tileId = "slot_1",
            pagerStyle = StackPagerStyle.BOTTOM_INLINE,
        )
        assertEquals(StackPagerStyle.BOTTOM_INLINE, styled.tiles.first().stackPagerStyle)
    }

    @Test
    fun migrateLegacyQuickDockJsonAndTileConfigCodecsRoundTrip() {
        val legacyJson = """
            {
              "columnsPhone": 4,
              "columnsDesktop": 6,
              "minRows": 2,
              "tiles": [
                {
                  "id": "legacy_dock",
                  "moduleType": "QUICK_DOCK",
                  "col": 0,
                  "row": 0,
                  "colSpan": 4,
                  "rowSpan": 1,
                  "folderId": "fld_1",
                  "stackedModules": ["QUICK_DOCK", "CLOCK"]
                }
              ]
            }
        """.trimIndent()
        val migratedJson = GridLayoutReducer.migrateLegacyCanvasJson(legacyJson)
        assertFalse(migratedJson.contains("\"QUICK_DOCK\""))
        assertTrue(migratedJson.contains("\"SMART_FOLDER\""))

        val repo = WidgetConfigRepository(NoOpWidgetConfigDao, NoOpStylePresetDao, NoOpSavedDesignDao)
        val decoded = repo.decode(
            WidgetConfigEntity(
                appWidgetId = 99,
                displayName = "Legacy Dock",
                canvasSpecJson = legacyJson,
                themeTokensJson = "{}",
                updatedAtEpochMs = 0L,
            ),
        )
        val tile = decoded.canvasSpec.tiles.single()
        assertEquals(WidgetModuleType.SMART_FOLDER, tile.moduleType)
        assertEquals("fld_1", tile.folderId)
        assertEquals(listOf(WidgetModuleType.SMART_FOLDER, WidgetModuleType.CLOCK), tile.stackedModules)

        val weatherRaw = TileConfigCodec.encodeWeather(WeatherTileConfig(showForecast = false))
        assertFalse(TileConfigCodec.decodeWeather(weatherRaw).showForecast)
        assertTrue(TileConfigCodec.decodeWeather(null).showForecast)

        val dockRaw = TileConfigCodec.encodeQuickDock(
            QuickDockTileConfig(cardStyle = QuickDockCardStyle.COMPACT_BUTTON, maxSlots = 3),
        )
        val decodedDock = TileConfigCodec.decodeQuickDock(dockRaw)
        assertEquals(QuickDockCardStyle.COMPACT_BUTTON, decodedDock.cardStyle)
        assertEquals(3, decodedDock.maxSlots)
    }

    @Test
    fun smartDeckEngineEvaluatesPriorityAndOvernightWindows() {
        val profiles = listOf(
            SmartDeckProfileEntity(
                profileId = "commute",
                name = "Commute",
                triggerType = SmartDeckTriggerType.BLUETOOTH_AUDIO.name,
                priority = 40,
            ),
            SmartDeckProfileEntity(
                profileId = "work",
                name = "Work",
                triggerType = SmartDeckTriggerType.DESKTOP_MODE.name,
                priority = 30,
            ),
            SmartDeckProfileEntity(
                profileId = "night",
                name = "Night",
                triggerType = SmartDeckTriggerType.TIME_WINDOW.name,
                timeStartMinuteOfDay = 22 * 60,
                timeEndMinuteOfDay = 6 * 60 + 30,
                priority = 20,
            ),
        )

        // Bluetooth takes highest priority when connected
        assertEquals(
            "commute",
            SmartDeckEngine.evaluateMatchingProfile(
                profiles = profiles,
                nowMinuteOfDay = 23 * 60,
                isBluetoothAudioConnected = true,
                isDesktopOrExternalDisplay = true,
            )?.profileId,
        )

        // Overnight window matches both 23:15 and 02:30, but not 14:00
        assertEquals(
            "night",
            SmartDeckEngine.evaluateMatchingProfile(
                profiles = profiles,
                nowMinuteOfDay = 2 * 60 + 30,
                isBluetoothAudioConnected = false,
                isDesktopOrExternalDisplay = false,
            )?.profileId,
        )
        assertEquals(
            null,
            SmartDeckEngine.evaluateMatchingProfile(
                profiles = profiles,
                nowMinuteOfDay = 14 * 60,
                isBluetoothAudioConnected = false,
                isDesktopOrExternalDisplay = false,
            ),
        )
    }

    @Test
    fun globalWidgetPageCyclesWrapsAndClampsShorterStacks() {
        val spec = GridCanvasSpec(
            tiles = listOf(
                GridTileSpec(
                    id = "single",
                    moduleType = WidgetModuleType.CLOCK,
                    col = 0,
                    row = 0,
                    colSpan = 2,
                    rowSpan = 1,
                ),
                GridTileSpec(
                    id = "two_stack",
                    moduleType = WidgetModuleType.WEATHER,
                    col = 2,
                    row = 0,
                    colSpan = 2,
                    rowSpan = 1,
                    stackedModules = listOf(WidgetModuleType.WEATHER, WidgetModuleType.CALENDAR),
                ),
                GridTileSpec(
                    id = "three_stack",
                    moduleType = WidgetModuleType.MEDIA,
                    col = 0,
                    row = 1,
                    colSpan = 4,
                    rowSpan = 1,
                    stackedModules = listOf(WidgetModuleType.MEDIA, WidgetModuleType.NOTES, WidgetModuleType.TELEMETRY),
                ),
            ),
        )

        assertEquals(3, GridLayoutReducer.maxStackDepth(spec))
        assertEquals(0, spec.activePageIndex)

        val page1 = GridLayoutReducer.cycleWidgetPage(spec, delta = 1)
        assertEquals(1, page1.activePageIndex)
        assertEquals(1, page1.lastPageDirection)
        assertEquals(WidgetModuleType.CLOCK, page1.tiles[0].effectiveModuleTypeForPage(page1.activePageIndex))
        assertEquals(WidgetModuleType.CALENDAR, page1.tiles[1].effectiveModuleTypeForPage(page1.activePageIndex))
        assertEquals(WidgetModuleType.NOTES, page1.tiles[2].effectiveModuleTypeForPage(page1.activePageIndex))

        val page2 = GridLayoutReducer.cycleWidgetPage(page1, delta = 1)
        assertEquals(2, page2.activePageIndex)
        assertEquals(1, page2.lastPageDirection)
        assertEquals(WidgetModuleType.CLOCK, page2.tiles[0].effectiveModuleTypeForPage(page2.activePageIndex))
        // 2-card stack clamps at index 1 instead of wrapping early
        assertEquals(WidgetModuleType.CALENDAR, page2.tiles[1].effectiveModuleTypeForPage(page2.activePageIndex))
        assertEquals(WidgetModuleType.TELEMETRY, page2.tiles[2].effectiveModuleTypeForPage(page2.activePageIndex))

        val wrappedForward = GridLayoutReducer.cycleWidgetPage(page2, delta = 1)
        assertEquals(0, wrappedForward.activePageIndex)
        assertEquals(1, wrappedForward.lastPageDirection)

        val wrappedBack = GridLayoutReducer.cycleWidgetPage(wrappedForward, delta = -1)
        assertEquals(2, wrappedBack.activePageIndex)
        assertEquals(-1, wrappedBack.lastPageDirection)
    }

    @Test
    fun tileSizeClassClassifiesCompactStandardTallAndNarrowMediumWide() {
        val compactNarrow = TileSizeClass.fromDimensions(widthDp = 120f, heightDp = 71f)
        assertEquals(TileHeightTier.COMPACT, compactNarrow.heightTier)
        assertEquals(TileWidthTier.NARROW, compactNarrow.widthTier)

        val standardMedium = TileSizeClass.fromDimensions(widthDp = 200f, heightDp = 100f)
        assertEquals(TileHeightTier.STANDARD, standardMedium.heightTier)
        assertEquals(TileWidthTier.MEDIUM, standardMedium.widthTier)

        val tallWide = TileSizeClass.fromDimensions(widthDp = 300f, heightDp = 140f)
        assertEquals(TileHeightTier.TALL, tallWide.heightTier)
        assertEquals(TileWidthTier.WIDE, tallWide.widthTier)
    }

    @Test
    fun frostedGlassDefaultUsesFloatingGlassHudProportions() {
        val pack = BuiltInSkinPacks.frostedGlassDeck
        assertEquals(SurfaceStyle.FRAMELESS, pack.containerSurfaceStyle)
        val tiles = pack.sampleCanvasSpec.tiles
        assertEquals(4, tiles.size)
        tiles.forEach { tile ->
            assertTrue(tile.stackedModules.isEmpty())
            assertEquals(SurfaceStyle.FROSTED_GLASS, tile.styleOverride?.surfaceStyle)
        }
        val statusBar = tiles.single { it.moduleType == WidgetModuleType.BENTO_STATUS_BAR }
        val calendar = tiles.single { it.moduleType == WidgetModuleType.CALENDAR }
        val media = tiles.single { it.moduleType == WidgetModuleType.MEDIA }
        val commandDock = tiles.single { it.moduleType == WidgetModuleType.COMMAND_PILL }

        assertEquals(4, statusBar.colSpan)
        assertEquals(1, statusBar.rowSpan)
        assertEquals(2, calendar.colSpan)
        assertEquals(2, calendar.rowSpan)
        assertEquals(2, media.colSpan)
        assertEquals(2, media.rowSpan)
        assertEquals(4, commandDock.colSpan)
        assertEquals(1, commandDock.rowSpan)
    }

    @Test
    fun tileMetricsScalesListRowsGaugesAndDockIconsContinuously() {
        val halfWidthCard = TileSizeClass.fromDimensions(widthDp = 165f, heightDp = 110f).metrics()
        assertTrue(halfWidthCard.maxListRows(rowHeightDp = 24f) in 2..4)
        val gaugeSize = halfWidthCard.fitGaugeSizeDp(count = 3)
        assertTrue("3 gauges + gaps must fit inside innerWidthDp", gaugeSize * 3f + 12f <= halfWidthCard.innerWidthDp + 0.5f)

        val fullWidthDock = TileSizeClass.fromDimensions(widthDp = 340f, heightDp = 64f).metrics()
        assertEquals(4, fullWidthDock.fitDockIconCount())

        val narrowDock = TileSizeClass.fromDimensions(widthDp = 160f, heightDp = 64f).metrics()
        assertTrue(narrowDock.fitDockIconCount() <= 1)
    }

    @Test
    fun commandDockTileConfigRoundTripsThroughTileConfigCodec() {
        val original = CommandDockTileConfig(
            showSearchPill = false,
            dockApps = listOf(
                PinnedDockApp(packageName = "com.example.mail", activityName = "MainActivity", label = "Mail"),
                PinnedDockApp(packageName = "com.example.cam", label = "Camera"),
            ),
        )
        val encoded = TileConfigCodec.encodeCommandDock(original)
        val decoded = TileConfigCodec.decodeCommandDock(encoded)
        assertEquals(original, decoded)
        assertTrue(TileConfigCodec.decodeCommandDock(null).showSearchPill)
        assertTrue(TileConfigCodec.decodeCommandDock(null).dockApps.isEmpty())
    }

    private object NoOpWidgetConfigDao : WidgetConfigDao {
        override fun observeAll(): Flow<List<WidgetConfigEntity>> = flowOf(emptyList())
        override suspend fun getAll(): List<WidgetConfigEntity> = emptyList()
        override suspend fun getById(appWidgetId: Int): WidgetConfigEntity? = null
        override fun observeById(appWidgetId: Int): Flow<WidgetConfigEntity?> = flowOf(null)
        override suspend fun upsert(entity: WidgetConfigEntity) = Unit
        override suspend fun upsertAll(entities: List<WidgetConfigEntity>) = Unit
        override suspend fun deleteById(appWidgetId: Int) = Unit
        override suspend fun deleteAll() = Unit
    }

    private object NoOpStylePresetDao : StylePresetDao {
        override fun observeAll(): Flow<List<StylePresetEntity>> = flowOf(emptyList())
        override suspend fun getAll(): List<StylePresetEntity> = emptyList()
        override suspend fun upsert(preset: StylePresetEntity) = Unit
        override suspend fun upsertAll(presets: List<StylePresetEntity>) = Unit
        override suspend fun deleteById(presetId: String) = Unit
        override suspend fun deleteAll() = Unit
    }

    private object NoOpSavedDesignDao : SavedWidgetDesignDao {
        override fun observeAll(): Flow<List<SavedWidgetDesignEntity>> = flowOf(emptyList())
        override suspend fun getAll(): List<SavedWidgetDesignEntity> = emptyList()
        override suspend fun getById(designId: String): SavedWidgetDesignEntity? = null
        override suspend fun upsert(design: SavedWidgetDesignEntity) = Unit
        override suspend fun upsertAll(designs: List<SavedWidgetDesignEntity>) = Unit
        override suspend fun deleteById(designId: String) = Unit
    }
}
