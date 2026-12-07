package com.raindroid.app.core.design

import com.raindroid.app.widget.GridCanvasSpec
import com.raindroid.app.widget.GridTileSpec
import com.raindroid.app.widget.QuickDockCardStyle
import com.raindroid.app.widget.QuickDockTileConfig
import com.raindroid.app.widget.TileConfigCodec
import com.raindroid.app.widget.WeatherTileConfig
import com.raindroid.app.widget.WidgetModuleType
import kotlinx.serialization.Serializable

@Serializable
data class SkinPack(
    val id: String,
    val name: String,
    val tagline: String,
    val themePresetId: ThemePresetId,
    val containerSurfaceStyle: SurfaceStyle,
    val themeTokens: ThemeTokens,
    val defaultCardOverride: CardStyleOverride,
    val sampleCanvasSpec: GridCanvasSpec,
)

object BuiltInSkinPacks {

    val systemLightTokens = ThemeTokens(
        presetId = ThemePresetId.FOLLOW_SYSTEM,
        backgroundHex = "#F4F6FA",
        gradientEndHex = "#E8EEF7",
        surfaceHex = "#FFFFFF",
        surfaceAlpha = 0.94f,
        accentHex = "#2563EB",
        secondaryAccentHex = "#0284C7",
        onSurfaceHex = "#0F172A",
        mutedTextHex = "#475569",
        borderHex = "#CBD5E1",
        borderWidthDp = 1f,
        cornerRadiusDp = 18,
        fontFamily = FontFamilyChoice.SANS,
        textScale = TextScaleChoice.NORMAL,
        meterStyle = MeterStyle.LINEAR_BAR,
        isDark = false,
    )

    val systemDarkTokens = ThemeTokens(
        presetId = ThemePresetId.FOLLOW_SYSTEM,
        backgroundHex = "#0D1117",
        gradientEndHex = "#161B22",
        surfaceHex = "#161B22",
        surfaceAlpha = 0.90f,
        accentHex = "#6366F1",
        secondaryAccentHex = "#38BDF8",
        onSurfaceHex = "#F8FAFC",
        mutedTextHex = "#94A3B8",
        borderHex = "#303B4E",
        borderWidthDp = 1f,
        cornerRadiusDp = 18,
        fontFamily = FontFamilyChoice.SANS,
        textScale = TextScaleChoice.NORMAL,
        meterStyle = MeterStyle.LINEAR_BAR,
        isDark = true,
    )

    val obsidianHud = SkinPack(
        id = "skin_obsidian_hud",
        name = "Obsidian HUD",
        tagline = "Frameless floating Rainmeter HUD with cyan circular telemetry rings",
        themePresetId = ThemePresetId.OBSIDIAN_HUD,
        containerSurfaceStyle = SurfaceStyle.FRAMELESS,
        themeTokens = ThemeTokens(
            presetId = ThemePresetId.OBSIDIAN_HUD,
            backgroundHex = "#0A0E14",
            gradientEndHex = "#111827",
            surfaceHex = "#0D1117",
            surfaceAlpha = 0.0f,
            accentHex = "#38BDF8",
            secondaryAccentHex = "#6366F1",
            onSurfaceHex = "#F8FAFC",
            mutedTextHex = "#CBD5E1",
            borderHex = "#38BDF8",
            borderWidthDp = 0f,
            cornerRadiusDp = 16,
            fontFamily = FontFamilyChoice.SANS,
            textScale = TextScaleChoice.LARGE,
            letterSpacingSp = 0.6f,
            meterStyle = MeterStyle.CIRCULAR_GAUGE,
            isDark = true,
        ),
        defaultCardOverride = CardStyleOverride(
            surfaceStyle = SurfaceStyle.FRAMELESS,
            backgroundAlpha = 0.0f,
            borderWidthDp = 0f,
            showHeader = false,
            showIcons = true,
            meterStyle = MeterStyle.CIRCULAR_GAUGE,
            density = DensityChoice.COMPACT,
        ),
        sampleCanvasSpec = GridCanvasSpec(
            columnsPhone = 4,
            columnsDesktop = 6,
            tiles = listOf(
                GridTileSpec(
                    id = "hud_clock",
                    moduleType = WidgetModuleType.CLOCK,
                    col = 0,
                    row = 0,
                    colSpan = 2,
                    rowSpan = 1,
                    styleOverride = CardStyleOverride(
                        surfaceStyle = SurfaceStyle.FRAMELESS,
                        showHeader = false,
                        textScale = TextScaleChoice.DISPLAY,
                        horizontalAlignment = HorizontalAlignChoice.START,
                    ),
                ),
                GridTileSpec(
                    id = "hud_weather",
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
                    id = "hud_telemetry",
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
                    id = "hud_media",
                    moduleType = WidgetModuleType.MEDIA,
                    col = 0,
                    row = 2,
                    colSpan = 4,
                    rowSpan = 1,
                    styleOverride = CardStyleOverride(
                        surfaceStyle = SurfaceStyle.FROSTED_GLASS,
                        backgroundAlpha = 0.48f,
                        borderWidthDp = 1f,
                        showHeader = false,
                    ),
                ),
            ),
        ),
    )

    val frostedGlassDeck = SkinPack(
        id = "skin_frosted_glass",
        name = "Frosted Glass Deck",
        tagline = "Floating translucent glass panes with 1dp specular rim and cyan accents",
        themePresetId = ThemePresetId.FROSTED_GLASS,
        containerSurfaceStyle = SurfaceStyle.FRAMELESS,
        themeTokens = ThemeTokens(
            presetId = ThemePresetId.FROSTED_GLASS,
            backgroundHex = "#0E131B",
            gradientEndHex = "#182232",
            surfaceHex = "#121A2A",
            surfaceAlpha = 0.72f,
            accentHex = "#38BDF8",
            secondaryAccentHex = "#818CF8",
            onSurfaceHex = "#F8FAFC",
            mutedTextHex = "#94A3B8",
            borderHex = "#64748B",
            borderWidthDp = 1f,
            cornerRadiusDp = 22,
            fontFamily = FontFamilyChoice.SANS,
            textScale = TextScaleChoice.NORMAL,
            meterStyle = MeterStyle.CIRCULAR_GAUGE,
            isDark = true,
        ),
        defaultCardOverride = CardStyleOverride(
            surfaceStyle = SurfaceStyle.FROSTED_GLASS,
            backgroundAlpha = 0.72f,
            borderWidthDp = 1f,
            cornerRadiusDp = 22,
            showHeader = false,
            meterStyle = MeterStyle.CIRCULAR_GAUGE,
            density = DensityChoice.STANDARD,
        ),
        sampleCanvasSpec = GridCanvasSpec(
            columnsPhone = 4,
            columnsDesktop = 6,
            minRows = 5,
            tiles = listOf(
                GridTileSpec(
                    id = "fg_clock",
                    moduleType = WidgetModuleType.CLOCK,
                    col = 0,
                    row = 0,
                    colSpan = 2,
                    rowSpan = 1,
                    styleOverride = CardStyleOverride(
                        surfaceStyle = SurfaceStyle.FROSTED_GLASS,
                        showHeader = false,
                        horizontalAlignment = HorizontalAlignChoice.CENTER,
                    ),
                ),
                GridTileSpec(
                    id = "fg_weather",
                    moduleType = WidgetModuleType.WEATHER,
                    col = 2,
                    row = 0,
                    colSpan = 2,
                    rowSpan = 1,
                    styleOverride = CardStyleOverride(
                        surfaceStyle = SurfaceStyle.FROSTED_GLASS,
                        showHeader = false,
                        horizontalAlignment = HorizontalAlignChoice.CENTER,
                    ),
                    customConfigJson = TileConfigCodec.encodeWeather(
                        WeatherTileConfig(showForecast = false),
                    ),
                ),
                GridTileSpec(
                    id = "fg_media",
                    moduleType = WidgetModuleType.MEDIA,
                    col = 0,
                    row = 1,
                    colSpan = 4,
                    rowSpan = 1,
                    styleOverride = CardStyleOverride(
                        surfaceStyle = SurfaceStyle.FROSTED_GLASS,
                        showHeader = false,
                    ),
                ),
                GridTileSpec(
                    id = "fg_calendar",
                    moduleType = WidgetModuleType.CALENDAR,
                    col = 0,
                    row = 2,
                    colSpan = 2,
                    rowSpan = 1,
                    styleOverride = CardStyleOverride(
                        surfaceStyle = SurfaceStyle.FROSTED_GLASS,
                        showHeader = false,
                    ),
                ),
                GridTileSpec(
                    id = "fg_battery",
                    moduleType = WidgetModuleType.BATTERY_DETAIL,
                    col = 2,
                    row = 2,
                    colSpan = 2,
                    rowSpan = 1,
                    styleOverride = CardStyleOverride(
                        surfaceStyle = SurfaceStyle.FROSTED_GLASS,
                        showHeader = false,
                    ),
                ),
                GridTileSpec(
                    id = "fg_folder",
                    moduleType = WidgetModuleType.SMART_FOLDER,
                    col = 0,
                    row = 3,
                    colSpan = 4,
                    rowSpan = 2,
                    styleOverride = CardStyleOverride(
                        surfaceStyle = SurfaceStyle.FROSTED_GLASS,
                        showHeader = false,
                    ),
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

    val editorialMinimal = SkinPack(
        id = "skin_editorial_minimal",
        name = "Editorial Minimal",
        tagline = "Ultra-tracked uppercase dates, split serif clock, and frameless pinned notes",
        themePresetId = ThemePresetId.EDITORIAL_MINIMAL,
        containerSurfaceStyle = SurfaceStyle.FRAMELESS,
        themeTokens = ThemeTokens(
            presetId = ThemePresetId.EDITORIAL_MINIMAL,
            backgroundHex = "#111318",
            gradientEndHex = "#1B1F27",
            surfaceHex = "#141821",
            surfaceAlpha = 0.22f,
            accentHex = "#E2E8F0",
            secondaryAccentHex = "#94A3B8",
            onSurfaceHex = "#F8FAFC",
            mutedTextHex = "#CBD5E1",
            borderHex = "#475569",
            borderWidthDp = 0.5f,
            cornerRadiusDp = 12,
            fontFamily = FontFamilyChoice.SERIF,
            textScale = TextScaleChoice.LARGE,
            letterSpacingSp = 1.6f,
            meterStyle = MeterStyle.TEXT_ONLY,
            isDark = true,
        ),
        defaultCardOverride = CardStyleOverride(
            surfaceStyle = SurfaceStyle.FRAMELESS,
            backgroundAlpha = 0.0f,
            borderWidthDp = 0f,
            fontFamily = FontFamilyChoice.SERIF,
            letterSpacingSp = 1.4f,
            meterStyle = MeterStyle.TEXT_ONLY,
            showHeader = false,
            density = DensityChoice.COMFORTABLE,
        ),
        sampleCanvasSpec = GridCanvasSpec(
            columnsPhone = 4,
            columnsDesktop = 6,
            tiles = listOf(
                GridTileSpec(
                    id = "ed_clock",
                    moduleType = WidgetModuleType.CLOCK,
                    col = 0,
                    row = 0,
                    colSpan = 4,
                    rowSpan = 1,
                    styleOverride = CardStyleOverride(
                        surfaceStyle = SurfaceStyle.FRAMELESS,
                        fontFamily = FontFamilyChoice.SERIF,
                        textScale = TextScaleChoice.DISPLAY,
                        letterSpacingSp = 2.0f,
                        horizontalAlignment = HorizontalAlignChoice.CENTER,
                        showHeader = false,
                    ),
                ),
                GridTileSpec("ed_notes", WidgetModuleType.NOTES, 0, 1, 2, 2),
                GridTileSpec("ed_calendar", WidgetModuleType.CALENDAR, 2, 1, 2, 1),
                GridTileSpec("ed_weather", WidgetModuleType.WEATHER, 2, 2, 2, 1),
            ),
        ),
    )

    val cyberTelemetry = SkinPack(
        id = "skin_cyber_telemetry",
        name = "Cyber Telemetry",
        tagline = "AMOLED obsidian chassis, monospace readouts, and emerald segmented meters",
        themePresetId = ThemePresetId.CYBER_TELEMETRY,
        containerSurfaceStyle = SurfaceStyle.SOLID_CARD,
        themeTokens = ThemeTokens(
            presetId = ThemePresetId.CYBER_TELEMETRY,
            backgroundHex = "#000000",
            gradientEndHex = "#0A0E14",
            surfaceHex = "#0A0E14",
            surfaceAlpha = 0.96f,
            accentHex = "#10B981",
            secondaryAccentHex = "#34D399",
            onSurfaceHex = "#ECFDF5",
            mutedTextHex = "#6EE7B7",
            borderHex = "#10B981",
            borderWidthDp = 1.25f,
            cornerRadiusDp = 10,
            fontFamily = FontFamilyChoice.MONO,
            textScale = TextScaleChoice.NORMAL,
            letterSpacingSp = 0.8f,
            meterStyle = MeterStyle.SEGMENTED_PILL,
            isDark = true,
        ),
        defaultCardOverride = CardStyleOverride(
            surfaceStyle = SurfaceStyle.SOLID_CARD,
            backgroundAlpha = 0.94f,
            borderWidthDp = 1.25f,
            cornerRadiusDp = 10,
            fontFamily = FontFamilyChoice.MONO,
            meterStyle = MeterStyle.SEGMENTED_PILL,
            density = DensityChoice.COMPACT,
        ),
        sampleCanvasSpec = GridCanvasSpec(
            columnsPhone = 4,
            columnsDesktop = 6,
            tiles = listOf(
                GridTileSpec("cy_clock", WidgetModuleType.CLOCK, 0, 0, 2, 1),
                GridTileSpec("cy_telemetry", WidgetModuleType.TELEMETRY, 2, 0, 2, 1),
                GridTileSpec("cy_media", WidgetModuleType.MEDIA, 0, 1, 2, 1),
                GridTileSpec("cy_notifs", WidgetModuleType.NOTIFICATIONS, 2, 1, 2, 1),
                GridTileSpec("cy_command", WidgetModuleType.COMMAND_PILL, 0, 2, 4, 1),
            ),
        ),
    )

    val studioPaper = SkinPack(
        id = "skin_studio_paper",
        name = "Studio Paper",
        tagline = "Warm tactile paper cards with terracotta-amber highlights and crisp ink",
        themePresetId = ThemePresetId.STUDIO_PAPER,
        containerSurfaceStyle = SurfaceStyle.SOLID_CARD,
        themeTokens = ThemeTokens(
            presetId = ThemePresetId.STUDIO_PAPER,
            backgroundHex = "#F8F7F4",
            gradientEndHex = "#EFECE6",
            surfaceHex = "#FFFFFF",
            surfaceAlpha = 0.98f,
            accentHex = "#D97706",
            secondaryAccentHex = "#B45309",
            onSurfaceHex = "#18181B",
            mutedTextHex = "#52525B",
            borderHex = "#E4E4E7",
            borderWidthDp = 1f,
            cornerRadiusDp = 18,
            fontFamily = FontFamilyChoice.SANS,
            textScale = TextScaleChoice.NORMAL,
            meterStyle = MeterStyle.LINEAR_BAR,
            isDark = false,
        ),
        defaultCardOverride = CardStyleOverride(
            surfaceStyle = SurfaceStyle.SOLID_CARD,
            backgroundAlpha = 0.98f,
            borderWidthDp = 1f,
            cornerRadiusDp = 16,
            meterStyle = MeterStyle.LINEAR_BAR,
            density = DensityChoice.COMFORTABLE,
        ),
        sampleCanvasSpec = GridCanvasSpec(
            columnsPhone = 4,
            columnsDesktop = 6,
            tiles = listOf(
                GridTileSpec("sp_clock", WidgetModuleType.CLOCK, 0, 0, 2, 1),
                GridTileSpec("sp_weather", WidgetModuleType.WEATHER, 2, 0, 2, 1),
                GridTileSpec("sp_notes", WidgetModuleType.NOTES, 0, 1, 2, 2),
                GridTileSpec("sp_calendar", WidgetModuleType.CALENDAR, 2, 1, 2, 1),
                GridTileSpec("sp_folder", WidgetModuleType.SMART_FOLDER, 2, 2, 2, 1),
            ),
        ),
    )

    val all: List<SkinPack> = listOf(
        obsidianHud,
        frostedGlassDeck,
        editorialMinimal,
        cyberTelemetry,
        studioPaper,
    )

    fun byId(id: String): SkinPack? = all.firstOrNull { it.id == id }

    fun resolveTokens(
        presetId: ThemePresetId,
        isSystemDark: Boolean,
        customTokens: ThemeTokens = systemDarkTokens,
        albumAccentHex: String? = null,
        albumSurfaceHex: String? = null,
        wallpaperTokens: ThemeTokens? = null,
    ): ThemeTokens = when (presetId) {
        ThemePresetId.FOLLOW_SYSTEM -> if (isSystemDark) systemDarkTokens else systemLightTokens
        ThemePresetId.OBSIDIAN_HUD -> obsidianHud.themeTokens
        ThemePresetId.FROSTED_GLASS -> frostedGlassDeck.themeTokens
        ThemePresetId.EDITORIAL_MINIMAL -> editorialMinimal.themeTokens
        ThemePresetId.CYBER_TELEMETRY -> cyberTelemetry.themeTokens
        ThemePresetId.STUDIO_PAPER -> studioPaper.themeTokens
        ThemePresetId.ALBUM_ADAPTIVE -> {
            val base = if (isSystemDark) frostedGlassDeck.themeTokens else systemLightTokens
            val surfHex = albumSurfaceHex ?: base.surfaceHex
            val surfArgb = ColorMath.parseHex(surfHex, 0xFF0E131B.toInt())
            val inkArgb = ColorMath.ensureReadableText(ColorMath.parseHex(base.onSurfaceHex), surfArgb)
            val mutedArgb = ColorMath.ensureReadableMutedText(ColorMath.parseHex(base.mutedTextHex), surfArgb)
            base.copy(
                presetId = ThemePresetId.ALBUM_ADAPTIVE,
                surfaceHex = surfHex,
                accentHex = albumAccentHex ?: base.accentHex,
                onSurfaceHex = ColorMath.toHexRgb(inkArgb),
                mutedTextHex = ColorMath.toHexRgb(mutedArgb),
                isDark = ColorMath.relativeLuminance(surfArgb) < 0.35,
            )
        }
        ThemePresetId.WALLPAPER_CHAMELEON -> {
            (wallpaperTokens ?: WallpaperChameleonExtractor.defaultFallbackTokens(isSystemDark))
                .copy(presetId = ThemePresetId.WALLPAPER_CHAMELEON)
                .clamped()
        }
        ThemePresetId.CUSTOM -> customTokens.copy(presetId = ThemePresetId.CUSTOM).clamped()
    }
}
