package com.raindroid.app.core.design

import com.raindroid.app.widget.CountdownTileConfig
import com.raindroid.app.widget.CustomBannerTileConfig
import com.raindroid.app.widget.GridCanvasSpec
import com.raindroid.app.widget.GridTileSpec
import com.raindroid.app.widget.MediaTileConfig
import com.raindroid.app.widget.TileConfigCodec
import com.raindroid.app.widget.WidgetArchetype
import com.raindroid.app.widget.WidgetModuleType

data class WidgetDesignTemplate(
    val designId: String,
    val name: String,
    val category: String,
    val tagline: String,
    val archetype: WidgetArchetype,
    val containerSurfaceStyle: SurfaceStyle,
    val themeTokens: ThemeTokens,
    val canvasSpec: GridCanvasSpec,
    val isBuiltIn: Boolean = true,
)

/**
 * 6 curated Rainmeter-inspired Pre-Made Widget Designs displayed visually with live
 * CanvasMiniaturePreview thumbnails in the Widget Browser and Placement Picker.
 */
object BuiltInWidgetTemplates {

    val obsidianHud = WidgetDesignTemplate(
        designId = "tpl_obsidian_hud",
        name = "Obsidian HUD",
        category = "HUD",
        tagline = "Frameless floating clock, weather, cyan telemetry rings & live media bar",
        archetype = WidgetArchetype.FULL_DECK,
        containerSurfaceStyle = SurfaceStyle.FRAMELESS,
        themeTokens = BuiltInSkinPacks.obsidianHud.themeTokens,
        canvasSpec = GridCanvasSpec(
            columnsPhone = 4,
            columnsDesktop = 6,
            minRows = 3,
            tiles = listOf(
                GridTileSpec(
                    id = "tpl_oh_clock",
                    moduleType = WidgetModuleType.CLOCK,
                    col = 0,
                    row = 0,
                    colSpan = 2,
                    rowSpan = 1,
                    styleOverride = CardStyleOverride(
                        surfaceStyle = SurfaceStyle.FRAMELESS,
                        showHeader = false,
                        textScale = TextScaleChoice.DISPLAY,
                    ),
                ),
                GridTileSpec(
                    id = "tpl_oh_weather",
                    moduleType = WidgetModuleType.WEATHER,
                    col = 2,
                    row = 0,
                    colSpan = 2,
                    rowSpan = 1,
                    styleOverride = CardStyleOverride(
                        surfaceStyle = SurfaceStyle.FRAMELESS,
                        showHeader = false,
                        horizontalAlignment = HorizontalAlignChoice.END,
                    ),
                ),
                GridTileSpec(
                    id = "tpl_oh_tel",
                    moduleType = WidgetModuleType.TELEMETRY,
                    col = 0,
                    row = 1,
                    colSpan = 4,
                    rowSpan = 1,
                    styleOverride = CardStyleOverride(
                        surfaceStyle = SurfaceStyle.FRAMELESS,
                        meterStyle = MeterStyle.CIRCULAR_GAUGE,
                        showHeader = false,
                    ),
                ),
                GridTileSpec(
                    id = "tpl_oh_media",
                    moduleType = WidgetModuleType.MEDIA,
                    col = 0,
                    row = 2,
                    colSpan = 4,
                    rowSpan = 1,
                    styleOverride = CardStyleOverride(
                        surfaceStyle = SurfaceStyle.FROSTED_GLASS,
                        backgroundAlpha = 0.52f,
                        showHeader = false,
                    ),
                ),
            ),
        ),
    )

    val frostedGlassCommandDesk = WidgetDesignTemplate(
        designId = "tpl_frosted_desk",
        name = "Frosted Glass Command Desk",
        category = "Workspace",
        tagline = "Balanced frosted panes for clock, weather, media, calendar & Smart Folder",
        archetype = WidgetArchetype.FULL_DECK,
        containerSurfaceStyle = SurfaceStyle.FROSTED_GLASS,
        themeTokens = BuiltInSkinPacks.frostedGlassDeck.themeTokens,
        canvasSpec = GridCanvasSpec(
            columnsPhone = 4,
            columnsDesktop = 6,
            minRows = 3,
            tiles = listOf(
                GridTileSpec("tpl_fg_clock", WidgetModuleType.CLOCK, 0, 0, 2, 1),
                GridTileSpec("tpl_fg_weather", WidgetModuleType.WEATHER, 2, 0, 2, 1),
                GridTileSpec("tpl_fg_media", WidgetModuleType.MEDIA, 0, 1, 2, 1),
                GridTileSpec("tpl_fg_cal", WidgetModuleType.CALENDAR, 2, 1, 2, 1),
                GridTileSpec("tpl_fg_folder", WidgetModuleType.SMART_FOLDER, 0, 2, 2, 1),
                GridTileSpec("tpl_fg_cmd", WidgetModuleType.COMMAND_PILL, 2, 2, 2, 1),
            ),
        ),
    )

    val focusProductivityDeck = WidgetDesignTemplate(
        designId = "tpl_focus_deck",
        name = "Focus & Productivity Deck",
        category = "Productivity",
        tagline = "Pomodoro Focus Timer, milestone Countdown, Calendar & interactive Checklists",
        archetype = WidgetArchetype.FULL_DECK,
        containerSurfaceStyle = SurfaceStyle.SOLID_CARD,
        themeTokens = BuiltInSkinPacks.studioPaper.themeTokens,
        canvasSpec = GridCanvasSpec(
            columnsPhone = 4,
            columnsDesktop = 6,
            minRows = 3,
            tiles = listOf(
                GridTileSpec("tpl_fp_focus", WidgetModuleType.FOCUS_TIMER, 0, 0, 2, 1),
                GridTileSpec(
                    id = "tpl_fp_countdown",
                    moduleType = WidgetModuleType.COUNTDOWN,
                    col = 2,
                    row = 0,
                    colSpan = 2,
                    rowSpan = 1,
                    customConfigJson = TileConfigCodec.encodeCountdown(
                        CountdownTileConfig("Next Milestone", "2027-01-01"),
                    ),
                ),
                GridTileSpec("tpl_fp_notes", WidgetModuleType.NOTES, 0, 1, 2, 2),
                GridTileSpec("tpl_fp_cal", WidgetModuleType.CALENDAR, 2, 1, 2, 1),
                GridTileSpec("tpl_fp_dock", WidgetModuleType.SMART_FOLDER, 2, 2, 2, 1),
            ),
        ),
    )

    val mediaAudioStrip = WidgetDesignTemplate(
        designId = "tpl_media_strip",
        name = "Media & Audio Strip",
        category = "Media",
        tagline = "Wide adaptive album-art player with source hub, volume & sleep controls",
        archetype = WidgetArchetype.MODULAR_GRID,
        containerSurfaceStyle = SurfaceStyle.FROSTED_GLASS,
        themeTokens = BuiltInSkinPacks.frostedGlassDeck.themeTokens.copy(
            presetId = ThemePresetId.ALBUM_ADAPTIVE,
        ),
        canvasSpec = GridCanvasSpec(
            columnsPhone = 4,
            columnsDesktop = 6,
            minRows = 2,
            tiles = listOf(
                GridTileSpec(
                    id = "tpl_ma_media",
                    moduleType = WidgetModuleType.MEDIA,
                    col = 0,
                    row = 0,
                    colSpan = 4,
                    rowSpan = 2,
                    styleOverride = CardStyleOverride(showHeader = false),
                    customConfigJson = TileConfigCodec.encodeMedia(
                        MediaTileConfig(showBlurredArtworkBackdrop = true),
                    ),
                ),
            ),
        ),
    )

    val cyberSystemMonitor = WidgetDesignTemplate(
        designId = "tpl_cyber_monitor",
        name = "Cyber System Monitor",
        category = "System",
        tagline = "AMOLED obsidian chassis, monospace telemetry meters, battery ring & alerts",
        archetype = WidgetArchetype.FULL_DECK,
        containerSurfaceStyle = SurfaceStyle.SOLID_CARD,
        themeTokens = BuiltInSkinPacks.cyberTelemetry.themeTokens,
        canvasSpec = GridCanvasSpec(
            columnsPhone = 4,
            columnsDesktop = 6,
            minRows = 3,
            tiles = listOf(
                GridTileSpec("tpl_cy_bat", WidgetModuleType.BATTERY_DETAIL, 0, 0, 2, 1),
                GridTileSpec("tpl_cy_clock", WidgetModuleType.CLOCK, 2, 0, 2, 1),
                GridTileSpec("tpl_cy_tel", WidgetModuleType.TELEMETRY, 0, 1, 4, 1),
                GridTileSpec("tpl_cy_notif", WidgetModuleType.NOTIFICATIONS, 0, 2, 2, 1),
                GridTileSpec("tpl_cy_cmd", WidgetModuleType.COMMAND_PILL, 2, 2, 2, 1),
            ),
        ),
    )

    val minimalEditorialClock = WidgetDesignTemplate(
        designId = "tpl_editorial_clock",
        name = "Minimal Editorial Clock",
        category = "Minimal",
        tagline = "Frameless analog dial, custom typography banner & crisp weather readout",
        archetype = WidgetArchetype.MODULAR_GRID,
        containerSurfaceStyle = SurfaceStyle.FRAMELESS,
        themeTokens = BuiltInSkinPacks.editorialMinimal.themeTokens,
        canvasSpec = GridCanvasSpec(
            columnsPhone = 4,
            columnsDesktop = 6,
            minRows = 2,
            tiles = listOf(
                GridTileSpec(
                    id = "tpl_ed_analog",
                    moduleType = WidgetModuleType.ANALOG_CLOCK,
                    col = 0,
                    row = 0,
                    colSpan = 2,
                    rowSpan = 2,
                    styleOverride = CardStyleOverride(
                        surfaceStyle = SurfaceStyle.FRAMELESS,
                        showHeader = false,
                    ),
                ),
                GridTileSpec(
                    id = "tpl_ed_banner",
                    moduleType = WidgetModuleType.CUSTOM_BANNER,
                    col = 2,
                    row = 0,
                    colSpan = 2,
                    rowSpan = 1,
                    styleOverride = CardStyleOverride(
                        surfaceStyle = SurfaceStyle.FRAMELESS,
                        fontFamily = FontFamilyChoice.SERIF,
                        showHeader = false,
                    ),
                    customConfigJson = TileConfigCodec.encodeBanner(
                        CustomBannerTileConfig("Quiet Clarity", "Editorial HUD"),
                    ),
                ),
                GridTileSpec(
                    id = "tpl_ed_weather",
                    moduleType = WidgetModuleType.WEATHER,
                    col = 2,
                    row = 1,
                    colSpan = 2,
                    rowSpan = 1,
                    styleOverride = CardStyleOverride(
                        surfaceStyle = SurfaceStyle.FRAMELESS,
                        showHeader = false,
                    ),
                ),
            ),
        ),
    )

    val all: List<WidgetDesignTemplate> = listOf(
        obsidianHud,
        frostedGlassCommandDesk,
        focusProductivityDeck,
        mediaAudioStrip,
        cyberSystemMonitor,
        minimalEditorialClock,
    )

    fun byId(id: String): WidgetDesignTemplate? = all.firstOrNull { it.designId == id }
}
