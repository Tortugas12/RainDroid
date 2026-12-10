package com.raindroid.app.widget

import androidx.compose.runtime.Immutable
import com.raindroid.app.core.design.CardStyleOverride
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

@Serializable
enum class WidgetArchetype(val defaultDisplayName: String) {
    FULL_DECK("Main HUD"),
    MODULAR_GRID("Modular Grid"),
    SMART_FOLDER_TILE("Quick Dock"),
    COMMAND_PILL("Command Pill"),
}

@Serializable
enum class ModuleCategory(val displayName: String) {
    TIME_WEATHER("Time & Weather"),
    PRODUCTIVITY("Productivity & Planning"),
    MEDIA_ALERTS("Media & Alerts"),
    APPS_NAV("Apps & Navigation"),
    ASSISTANT_AUTOMATION("Assistant & Automation"),
    SYSTEM_HUD("System & HUD"),
}

/**
 * 16 Rainmeter-grade built-in widget cards browsable in the Visual Card Gallery.
 */
@Serializable
enum class WidgetModuleType(
    val label: String,
    val description: String,
    val category: ModuleCategory,
    val defaultColSpan: Int = 2,
    val defaultRowSpan: Int = 1,
) {
    CLOCK("Digital Clock", "Crisp HUD time & date with Rainmeter typography", ModuleCategory.TIME_WEATHER, 2, 1),
    ANALOG_CLOCK("Analog Clock", "Minimalist vector dial rendered as a sharp HUD clock", ModuleCategory.TIME_WEATHER, 2, 2),
    WEATHER("Weather", "Live Open-Meteo temperature & 3-day forecast strip", ModuleCategory.TIME_WEATHER, 2, 1),

    CALENDAR("Calendar", "Upcoming schedule agenda & tap-to-open calendar", ModuleCategory.PRODUCTIVITY, 2, 1),
    NOTES("Pinned Notes", "Interactive on-widget checkboxes & pinned notes", ModuleCategory.PRODUCTIVITY, 2, 2),
    COUNTDOWN("Countdown", "Track days remaining to a target milestone date", ModuleCategory.PRODUCTIVITY, 2, 1),
    FOCUS_TIMER("Focus Timer", "Interactive Pomodoro timer with Start, Pause & Reset", ModuleCategory.PRODUCTIVITY, 2, 1),

    MEDIA("Media Player", "Live playback controls, album art & floating Media Hub", ModuleCategory.MEDIA_ALERTS, 4, 1),
    NOTIFICATIONS("Notifications", "Privacy-aware recent notification stream", ModuleCategory.MEDIA_ALERTS, 2, 1),

    SMART_FOLDER("Quick Dock", "Direct-launch apps & shortcuts with a floating widget dock", ModuleCategory.APPS_NAV, 4, 1),
    COMMAND_PILL("Command Bar", "Instant Spotlight launcher for apps, math & notes", ModuleCategory.ASSISTANT_AUTOMATION, 4, 1),
    WEBHOOK("Webhook / Server", "Trigger Home Assistant, Unraid, or REST webhooks with live health status", ModuleCategory.ASSISTANT_AUTOMATION, 2, 1),

    TELEMETRY("System Telemetry", "Battery, RAM & Storage meters (bars, rings, pills)", ModuleCategory.SYSTEM_HUD, 4, 1),
    BATTERY_DETAIL("Battery Ring", "Focused circular battery gauge with charging status", ModuleCategory.SYSTEM_HUD, 2, 1),
    CUSTOM_BANNER("Custom Banner", "Bespoke Rainmeter headline, quote, or status motto", ModuleCategory.SYSTEM_HUD, 4, 1),
    BENTO_STATUS_BAR(
        "Bento Status Bar",
        "Compact clock & date with tappable weather, battery, and notification badges",
        ModuleCategory.SYSTEM_HUD,
        4,
        1,
    ),
}

@Serializable
data class CountdownTileConfig(
    val eventTitle: String = "Launch Day",
    val targetDateIso: String = "2027-01-01",
)

@Serializable
data class CustomBannerTileConfig(
    val headline: String = "Stay Focused",
    val subtitle: String = "RainDroid HUD",
)

@Serializable
enum class QuickDockCardStyle(val displayName: String) {
    LAUNCHER_STRIP("Launcher Strip"),
    COMPACT_BUTTON("Open Dock Button"),
}

@Serializable
enum class StackPagerStyle(val displayName: String) {
    CORNER_STACKED("Corner Arrows"),
    BOTTOM_INLINE("Bottom Single-Line"),
}

@Serializable
data class QuickDockTileConfig(
    val cardStyle: QuickDockCardStyle = QuickDockCardStyle.LAUNCHER_STRIP,
    val maxSlots: Int = 8,
    val showAppLabels: Boolean = false,
    val columnsOverride: Int? = null,
)

@Serializable
data class NotificationsTileConfig(
    val columnsOverride: Int? = null,
)

@Serializable
data class WeatherTileConfig(
    val showForecast: Boolean = true,
)

@Serializable
data class MediaTileConfig(
    val showBlurredArtworkBackdrop: Boolean = true,
)

@Serializable
data class PinnedDockApp(
    val packageName: String,
    val activityName: String = "",
    val label: String,
)

@Immutable
@Serializable
data class CommandDockTileConfig(
    val showSearchPill: Boolean = true,
    val dockApps: List<PinnedDockApp> = emptyList(),
)

@Serializable
data class WebhookTileConfig(
    val label: String = "Server Action",
    val url: String = "",
    val httpMethod: String = "POST",
    val authHeaderName: String = "",
    val authHeaderValue: String = "",
    val pingUrl: String = "",
    val lastStatusCode: Int = 0,
    val lastStatusLabel: String = "Ready",
    val lastCheckedEpochMs: Long = 0L,
)

object TileConfigCodec {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun decodeCountdown(raw: String?): CountdownTileConfig =
        raw?.let { runCatching { json.decodeFromString<CountdownTileConfig>(it) }.getOrNull() }
            ?: CountdownTileConfig()

    fun encodeCountdown(cfg: CountdownTileConfig): String = json.encodeToString(cfg)

    fun decodeBanner(raw: String?): CustomBannerTileConfig =
        raw?.let { runCatching { json.decodeFromString<CustomBannerTileConfig>(it) }.getOrNull() }
            ?: CustomBannerTileConfig()

    fun encodeBanner(cfg: CustomBannerTileConfig): String = json.encodeToString(cfg)

    fun decodeQuickDock(raw: String?): QuickDockTileConfig =
        raw?.let { runCatching { json.decodeFromString<QuickDockTileConfig>(it) }.getOrNull() }
            ?: QuickDockTileConfig()

    fun encodeQuickDock(cfg: QuickDockTileConfig): String = json.encodeToString(cfg)

    fun decodeNotifications(raw: String?): NotificationsTileConfig =
        raw?.let { runCatching { json.decodeFromString<NotificationsTileConfig>(it) }.getOrNull() }
            ?: NotificationsTileConfig()

    fun encodeNotifications(cfg: NotificationsTileConfig): String = json.encodeToString(cfg)

    fun decodeWeather(raw: String?): WeatherTileConfig =
        raw?.let { runCatching { json.decodeFromString<WeatherTileConfig>(it) }.getOrNull() }
            ?: WeatherTileConfig()

    fun encodeWeather(cfg: WeatherTileConfig): String = json.encodeToString(cfg)

    fun decodeMedia(raw: String?): MediaTileConfig =
        raw?.let { runCatching { json.decodeFromString<MediaTileConfig>(it) }.getOrNull() }
            ?: MediaTileConfig()

    fun encodeMedia(cfg: MediaTileConfig): String = json.encodeToString(cfg)

    fun decodeWebhook(raw: String?): WebhookTileConfig =
        raw?.let { runCatching { json.decodeFromString<WebhookTileConfig>(it) }.getOrNull() }
            ?: WebhookTileConfig()

    fun encodeWebhook(cfg: WebhookTileConfig): String = json.encodeToString(cfg)

    fun decodeCommandDock(raw: String?): CommandDockTileConfig =
        raw?.let { runCatching { json.decodeFromString<CommandDockTileConfig>(it) }.getOrNull() }
            ?: CommandDockTileConfig()

    fun encodeCommandDock(cfg: CommandDockTileConfig): String = json.encodeToString(cfg)
}

@Immutable
@Serializable
data class GridTileSpec(
    val id: String,
    val moduleType: WidgetModuleType,
    val col: Int,
    val row: Int,
    val colSpan: Int = 2,
    val rowSpan: Int = 1,
    val folderId: String? = null,
    val noteIds: List<String> = emptyList(),
    val styleOverride: CardStyleOverride? = null,
    val customConfigJson: String? = null,
    val stackedModules: List<WidgetModuleType> = emptyList(),
    val activeStackIndex: Int = 0,
    val stackPagerStyle: StackPagerStyle = StackPagerStyle.CORNER_STACKED,
) {
    fun effectiveStack(): List<WidgetModuleType> =
        if (stackedModules.size > 1) stackedModules.take(3) else listOf(moduleType)

    fun effectiveModuleType(): WidgetModuleType {
        val stack = effectiveStack()
        val safeIdx = ((activeStackIndex % stack.size) + stack.size) % stack.size
        return stack[safeIdx]
    }

    fun effectiveModuleTypeForPage(pageIndex: Int): WidgetModuleType {
        val stack = effectiveStack()
        if (stack.size <= 1) return moduleType
        val clampedIdx = pageIndex.coerceIn(0, stack.lastIndex)
        return stack[clampedIdx]
    }

    fun clampedStackIndexForPage(pageIndex: Int): Int {
        val stack = effectiveStack()
        if (stack.size <= 1) return 0
        return pageIndex.coerceIn(0, stack.lastIndex)
    }
}

@Immutable
@Serializable
data class GridCanvasSpec(
    val columnsPhone: Int = 4,
    val columnsDesktop: Int = 6,
    val minRows: Int = 3,
    val tiles: List<GridTileSpec> = emptyList(),
    val activePageIndex: Int = 0,
    val lastPageDirection: Int = 1,
)

/**
 * Pure deterministic grid layout reducer handling drag/drop, cell swap, direct-cell insertion,
 * row expansion/trimming, span resize clamping, collision avoidance, and phone <-> desktop reflow.
 */
object GridLayoutReducer {
    const val MIN_COLUMNS = 2
    const val MAX_COLUMNS_PHONE = 6
    const val MAX_COLUMNS_DESKTOP = 8
    const val MIN_ROWS_FLOOR = 1
    const val MAX_MIN_ROWS = 8
    const val MAX_ROWS = 12

    fun effectiveColumns(spec: GridCanvasSpec, isDesktop: Boolean): Int {
        return if (isDesktop) {
            spec.columnsDesktop.coerceIn(MIN_COLUMNS, MAX_COLUMNS_DESKTOP)
        } else {
            spec.columnsPhone.coerceIn(MIN_COLUMNS, MAX_COLUMNS_PHONE)
        }
    }

    fun totalVisibleRows(spec: GridCanvasSpec): Int {
        val occupiedBottom = spec.tiles.maxOfOrNull { it.row + it.rowSpan } ?: 0
        return maxOf(spec.minRows.coerceIn(MIN_ROWS_FLOOR, MAX_MIN_ROWS), occupiedBottom).coerceIn(1, MAX_ROWS)
    }

    fun growRows(spec: GridCanvasSpec, delta: Int = 1): GridCanvasSpec {
        val current = totalVisibleRows(spec)
        val next = (current + delta).coerceIn(MIN_ROWS_FLOOR, MAX_MIN_ROWS)
        return spec.copy(minRows = next)
    }

    fun trimEmptyBottomRows(spec: GridCanvasSpec): GridCanvasSpec {
        val occupiedBottom = (spec.tiles.maxOfOrNull { it.row + it.rowSpan } ?: 1).coerceAtLeast(1)
        val next = (totalVisibleRows(spec) - 1).coerceAtLeast(occupiedBottom).coerceIn(MIN_ROWS_FLOOR, MAX_MIN_ROWS)
        return spec.copy(minRows = next)
    }

    fun overlaps(a: GridTileSpec, b: GridTileSpec): Boolean {
        if (a.id == b.id) return false
        val horizontalOverlap = a.col < b.col + b.colSpan && a.col + a.colSpan > b.col
        val verticalOverlap = a.row < b.row + b.rowSpan && a.row + a.rowSpan > b.row
        return horizontalOverlap && verticalOverlap
    }

    fun clampTile(tile: GridTileSpec, columns: Int): GridTileSpec {
        val safeCols = columns.coerceAtLeast(1)
        val clampedColSpan = tile.colSpan.coerceIn(1, safeCols)
        val clampedRowSpan = tile.rowSpan.coerceIn(1, 4)
        val clampedCol = tile.col.coerceIn(0, (safeCols - clampedColSpan).coerceAtLeast(0))
        val clampedRow = tile.row.coerceIn(0, MAX_ROWS - clampedRowSpan)
        return tile.copy(
            col = clampedCol,
            row = clampedRow,
            colSpan = clampedColSpan,
            rowSpan = clampedRowSpan,
        )
    }

    fun addTile(
        spec: GridCanvasSpec,
        tile: GridTileSpec,
        isDesktop: Boolean = false,
    ): GridCanvasSpec {
        val cols = effectiveColumns(spec, isDesktop)
        val placed = findFirstFreePlacement(
            existing = spec.tiles,
            candidate = clampTile(tile, cols),
            columns = cols,
        )
        val nextRows = maxOf(spec.minRows, placed.row + placed.rowSpan).coerceIn(MIN_ROWS_FLOOR, MAX_MIN_ROWS)
        return spec.copy(minRows = nextRows, tiles = spec.tiles + placed)
    }

    /**
     * Places a newly added card directly at the tapped empty cell (targetCol, targetRow),
     * resolving collisions cleanly and expanding minRows if needed.
     */
    fun addTileAt(
        spec: GridCanvasSpec,
        tile: GridTileSpec,
        targetCol: Int,
        targetRow: Int,
        isDesktop: Boolean = false,
    ): GridCanvasSpec {
        val cols = effectiveColumns(spec, isDesktop)
        val desired = clampTile(tile.copy(col = targetCol, row = targetRow), cols)
        val placed = if (spec.tiles.none { overlaps(it, desired) }) {
            desired
        } else {
            val singleCol = clampTile(tile.copy(col = targetCol, row = targetRow, colSpan = 1, rowSpan = 1), cols)
            if (spec.tiles.none { overlaps(it, singleCol) }) singleCol
            else findFirstFreePlacement(spec.tiles, desired, cols)
        }
        val nextRows = maxOf(spec.minRows, placed.row + placed.rowSpan).coerceIn(MIN_ROWS_FLOOR, MAX_MIN_ROWS)
        return spec.copy(
            minRows = nextRows,
            tiles = (spec.tiles + placed).sortedWith(compareBy({ it.row }, { it.col }, { it.id })),
        )
    }

    fun duplicateTile(
        spec: GridCanvasSpec,
        tileId: String,
        isDesktop: Boolean = false,
    ): Pair<GridCanvasSpec, String?> {
        val source = spec.tiles.firstOrNull { it.id == tileId } ?: return spec to null
        val newId = "tile_${UUID.randomUUID().toString().take(6)}"
        val copy = source.copy(id = newId, row = source.row + source.rowSpan)
        val updated = addTile(spec, copy, isDesktop)
        return updated to newId
    }

    fun removeTile(spec: GridCanvasSpec, tileId: String): GridCanvasSpec {
        return spec.copy(tiles = spec.tiles.filterNot { it.id == tileId })
    }

    fun moveTile(
        spec: GridCanvasSpec,
        tileId: String,
        targetCol: Int,
        targetRow: Int,
        isDesktop: Boolean = false,
    ): GridCanvasSpec {
        val cols = effectiveColumns(spec, isDesktop)
        val current = spec.tiles.firstOrNull { it.id == tileId } ?: return spec
        val moved = clampTile(current.copy(col = targetCol, row = targetRow), cols)
        val others = spec.tiles.filterNot { it.id == tileId }
        val resolvedOthers = resolveCollisions(moved, others, cols)
        val all = (resolvedOthers + moved).sortedWith(compareBy({ it.row }, { it.col }, { it.id }))
        val nextRows = maxOf(spec.minRows, all.maxOfOrNull { it.row + it.rowSpan } ?: spec.minRows)
            .coerceIn(MIN_ROWS_FLOOR, MAX_MIN_ROWS)
        return spec.copy(minRows = nextRows, tiles = all)
    }

    fun swapTiles(
        spec: GridCanvasSpec,
        firstTileId: String,
        secondTileId: String,
        isDesktop: Boolean = false,
    ): GridCanvasSpec {
        if (firstTileId == secondTileId) return spec
        val cols = effectiveColumns(spec, isDesktop)
        val first = spec.tiles.firstOrNull { it.id == firstTileId } ?: return spec
        val second = spec.tiles.firstOrNull { it.id == secondTileId } ?: return spec

        val swappedFirst = clampTile(first.copy(col = second.col, row = second.row), cols)
        val swappedSecond = clampTile(second.copy(col = first.col, row = first.row), cols)
        val untouched = spec.tiles.filterNot { it.id == firstTileId || it.id == secondTileId }

        val placed = mutableListOf(swappedFirst)
        val secondPlaced = if (placed.any { overlaps(it, swappedSecond) }) {
            findFirstFreePlacement(placed, swappedSecond, cols)
        } else {
            swappedSecond
        }
        placed += secondPlaced
        for (tile in untouched) {
            val clamped = clampTile(tile, cols)
            placed += if (placed.any { overlaps(it, clamped) }) {
                findFirstFreePlacement(placed, clamped, cols)
            } else {
                clamped
            }
        }
        return spec.copy(tiles = placed.sortedWith(compareBy({ it.row }, { it.col }, { it.id })))
    }

    fun resizeTile(
        spec: GridCanvasSpec,
        tileId: String,
        newColSpan: Int,
        newRowSpan: Int,
        newCol: Int? = null,
        newRow: Int? = null,
        isDesktop: Boolean = false,
    ): GridCanvasSpec {
        val cols = effectiveColumns(spec, isDesktop)
        val current = spec.tiles.firstOrNull { it.id == tileId } ?: return spec
        val resized = clampTile(
            current.copy(
                col = newCol ?: current.col,
                row = newRow ?: current.row,
                colSpan = newColSpan,
                rowSpan = newRowSpan,
            ),
            cols,
        )
        val others = spec.tiles.filterNot { it.id == tileId }
        val resolvedOthers = resolveCollisions(resized, others, cols)
        val all = (resolvedOthers + resized).sortedWith(compareBy({ it.row }, { it.col }, { it.id }))
        val nextRows = maxOf(spec.minRows, all.maxOfOrNull { it.row + it.rowSpan } ?: spec.minRows)
            .coerceIn(MIN_ROWS_FLOOR, MAX_MIN_ROWS)
        return spec.copy(minRows = nextRows, tiles = all)
    }

    fun updateTileStyle(
        spec: GridCanvasSpec,
        tileId: String,
        override: CardStyleOverride?,
    ): GridCanvasSpec {
        return spec.copy(
            tiles = spec.tiles.map { tile ->
                if (tile.id == tileId) tile.copy(styleOverride = override) else tile
            },
        )
    }

    fun clearAllCardVisualOverrides(spec: GridCanvasSpec): GridCanvasSpec =
        spec.copy(
            tiles = spec.tiles.map { tile ->
                tile.copy(styleOverride = tile.styleOverride?.clearedVisualOverrides())
            },
        )

    fun applyCardVisualStyleToAll(
        spec: GridCanvasSpec,
        sourceOverride: CardStyleOverride?,
    ): GridCanvasSpec = spec.copy(
        tiles = spec.tiles.map { tile ->
            val existing = tile.styleOverride
            val next = if (sourceOverride == null || !sourceOverride.hasVisualOverrides()) {
                existing?.clearedVisualOverrides()
            } else {
                sourceOverride.copy(
                    customTitle = existing?.customTitle,
                    showHeaderOverride = existing?.showHeaderOverride,
                    showHeader = existing?.showHeader ?: false,
                    textScale = existing?.textScale,
                    meterStyle = existing?.meterStyle,
                    horizontalAlignment = existing?.horizontalAlignment ?: com.raindroid.app.core.design.HorizontalAlignChoice.START,
                )
            }
            tile.copy(styleOverride = next)
        },
    )

    fun updateTileCustomConfig(
        spec: GridCanvasSpec,
        tileId: String,
        customConfigJson: String?,
        folderId: String? = null,
        updateFolderId: Boolean = false,
    ): GridCanvasSpec {
        return spec.copy(
            tiles = spec.tiles.map { tile ->
                if (tile.id == tileId) {
                    tile.copy(
                        customConfigJson = customConfigJson,
                        folderId = if (updateFolderId) folderId else tile.folderId,
                    )
                } else {
                    tile
                }
            },
        )
    }

    fun migrateLegacyCanvasJson(rawJson: String): String =
        if (rawJson.contains("\"QUICK_DOCK\"")) {
            rawJson.replace("\"QUICK_DOCK\"", "\"SMART_FOLDER\"")
        } else {
            rawJson
        }

    /**
     * Cycles the active stacked page index on a multi-page widget slot with clean wrap-around.
     */
    fun cycleStackedTile(
        spec: GridCanvasSpec,
        tileId: String,
        delta: Int = 1,
    ): GridCanvasSpec {
        return spec.copy(
            tiles = spec.tiles.map { tile ->
                if (tile.id == tileId && tile.stackedModules.size > 1) {
                    val size = tile.stackedModules.size
                    val nextIdx = ((tile.activeStackIndex + delta) % size + size) % size
                    tile.copy(activeStackIndex = nextIdx)
                } else {
                    tile
                }
            },
        )
    }

    /**
     * Updates the stacked pager control layout on a grid slot.
     */
    fun updateTileStackPagerStyle(
        spec: GridCanvasSpec,
        tileId: String,
        pagerStyle: StackPagerStyle,
    ): GridCanvasSpec {
        return spec.copy(
            tiles = spec.tiles.map { tile ->
                if (tile.id == tileId) tile.copy(stackPagerStyle = pagerStyle) else tile
            },
        )
    }

    /**
     * Updates the list of stacked modules (max 3) on a grid slot while keeping [GridTileSpec.moduleType]
     * anchored at index 0.
     */
    fun updateTileStack(
        spec: GridCanvasSpec,
        tileId: String,
        stackedModules: List<WidgetModuleType>,
    ): GridCanvasSpec {
        val updatedTiles = spec.tiles.map { tile ->
            if (tile.id == tileId) {
                val normalized = stackedModules.distinct().take(3)
                val safeStack = if (normalized.size <= 1) emptyList() else normalized
                tile.copy(
                    stackedModules = safeStack,
                    activeStackIndex = if (safeStack.isEmpty()) 0 else tile.activeStackIndex.coerceIn(0, safeStack.lastIndex),
                )
            } else {
                tile
            }
        }
        val temp = spec.copy(tiles = updatedTiles)
        val maxDepth = maxStackDepth(temp)
        return temp.copy(activePageIndex = temp.activePageIndex.coerceIn(0, (maxDepth - 1).coerceAtLeast(0)))
    }

    fun maxStackDepth(spec: GridCanvasSpec): Int {
        return spec.tiles.maxOfOrNull { it.effectiveStack().size }?.coerceAtLeast(1) ?: 1
    }

    fun cycleWidgetPage(
        spec: GridCanvasSpec,
        delta: Int = 1,
    ): GridCanvasSpec {
        val depth = maxStackDepth(spec)
        if (depth <= 1) {
            return spec.copy(activePageIndex = 0, lastPageDirection = 1)
        }
        val nextPage = ((spec.activePageIndex + delta) % depth + depth) % depth
        val dir = if (delta < 0) -1 else 1
        return spec.copy(
            activePageIndex = nextPage,
            lastPageDirection = dir,
        )
    }

    fun reflowToColumns(spec: GridCanvasSpec, targetColumns: Int): GridCanvasSpec {
        val cols = targetColumns.coerceIn(MIN_COLUMNS, MAX_COLUMNS_DESKTOP)
        val sorted = spec.tiles.sortedWith(compareBy({ it.row }, { it.col }, { it.id }))
        val placed = mutableListOf<GridTileSpec>()
        for (tile in sorted) {
            val clamped = clampTile(tile, cols)
            val candidate = if (placed.any { overlaps(it, clamped) }) {
                findFirstFreePlacement(placed, clamped, cols)
            } else {
                clamped
            }
            placed += candidate
        }
        return spec.copy(tiles = placed)
    }

    private fun resolveCollisions(
        anchor: GridTileSpec,
        others: List<GridTileSpec>,
        columns: Int,
    ): List<GridTileSpec> {
        val settled = mutableListOf(anchor)
        val result = mutableListOf<GridTileSpec>()
        for (tile in others.sortedWith(compareBy({ it.row }, { it.col }, { it.id }))) {
            val clamped = clampTile(tile, columns)
            val placed = if (settled.any { overlaps(it, clamped) }) {
                findFreePlacementAtOrBelow(settled, clamped, columns, minRow = clamped.row)
            } else {
                clamped
            }
            settled += placed
            result += placed
        }
        return result
    }

    private fun findFreePlacementAtOrBelow(
        existing: List<GridTileSpec>,
        candidate: GridTileSpec,
        columns: Int,
        minRow: Int,
    ): GridTileSpec {
        val clamped = clampTile(candidate, columns)
        val maxCol = (columns - clamped.colSpan).coerceAtLeast(0)
        val maxRow = (MAX_ROWS - clamped.rowSpan).coerceAtLeast(0)
        val startRow = minRow.coerceIn(0, maxRow)
        for (r in startRow..maxRow) {
            val preferred = clamped.copy(col = clamped.col.coerceIn(0, maxCol), row = r)
            if (existing.none { overlaps(it, preferred) }) {
                return preferred
            }
            for (c in 0..maxCol) {
                if (c == preferred.col) continue
                val probe = clamped.copy(col = c, row = r)
                if (existing.none { overlaps(it, probe) }) {
                    return probe
                }
            }
        }
        return findFirstFreePlacement(existing, clamped, columns)
    }

    private fun findFirstFreePlacement(
        existing: List<GridTileSpec>,
        candidate: GridTileSpec,
        columns: Int,
    ): GridTileSpec {
        val clamped = clampTile(candidate, columns)
        val maxCol = (columns - clamped.colSpan).coerceAtLeast(0)
        val maxRow = (MAX_ROWS - clamped.rowSpan).coerceAtLeast(0)
        for (r in 0..maxRow) {
            for (c in 0..maxCol) {
                val probe = clamped.copy(col = c, row = r)
                if (existing.none { overlaps(it, probe) }) {
                    return probe
                }
            }
        }
        val bottomRow = (existing.maxOfOrNull { it.row + it.rowSpan } ?: 0).coerceAtMost(maxRow)
        return clamped.copy(col = 0, row = bottomRow)
    }
}
