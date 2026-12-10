package com.raindroid.app.ui.canvas

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.raindroid.app.core.design.ColorMath
import com.raindroid.app.core.design.HorizontalAlignChoice
import com.raindroid.app.core.design.MeterStyle
import com.raindroid.app.core.design.RainDroidIcons
import com.raindroid.app.core.design.ResolvedCardAppearance
import com.raindroid.app.core.design.SurfaceStyle
import com.raindroid.app.core.design.ThemeTokens
import com.raindroid.app.core.design.toComposeFontFamily
import com.raindroid.app.data.db.ChecklistItem
import com.raindroid.app.data.db.DeckFolderItemEntity
import com.raindroid.app.data.db.DeckItemType
import com.raindroid.app.data.db.PinnedNoteEntity
import com.raindroid.app.data.db.SmartFolderEntity
import com.raindroid.app.data.prefs.AppPreferencesSnapshot
import com.raindroid.app.data.repo.CalendarEventItem
import com.raindroid.app.data.repo.DeviceTelemetrySnapshot
import com.raindroid.app.data.repo.NotificationAppGroup
import com.raindroid.app.data.repo.NotificationFilterEngine
import com.raindroid.app.data.repo.NotificationSummaryItem
import com.raindroid.app.data.repo.WeatherSnapshot
import com.raindroid.app.media.MediaTrackState
import com.raindroid.app.widget.DecodedWidgetConfig
import com.raindroid.app.widget.GridCanvasSpec
import com.raindroid.app.widget.GridGeometryCalculator
import com.raindroid.app.widget.GridLayoutReducer
import com.raindroid.app.widget.GridRectDp
import com.raindroid.app.widget.GridTileSpec
import com.raindroid.app.widget.QuickDockCardStyle
import com.raindroid.app.widget.TileConfigCodec
import com.raindroid.app.widget.TileSizeClass
import com.raindroid.app.widget.WidgetBitmapMemory
import com.raindroid.app.widget.WidgetModuleType
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val previewJson = Json { ignoreUnknownKeys = true }

enum class SimulatedWallpaper(
    val label: String,
    val topColor: Color,
    val midColor: Color,
    val bottomColor: Color,
) {
    MIDNIGHT_AURORA("Midnight Aurora", Color(0xFF0B1226), Color(0xFF1B2B65), Color(0xFF2D1F5E)),
    ALPINE_SLATE("Alpine Slate", Color(0xFF1E293B), Color(0xFF334155), Color(0xFF0F172A)),
    WARM_TERRACOTTA("Warm Terracotta", Color(0xFF3B1D14), Color(0xFF7C3A22), Color(0xFF1F1715)),
    AMOLED_VOID("AMOLED Void", Color(0xFF000000), Color(0xFF05070B), Color(0xFF000000)),
}

@Immutable
data class CanvasLivePreviewData(
    val preferences: AppPreferencesSnapshot,
    val weather: WeatherSnapshot?,
    val mediaTrack: MediaTrackState,
    val telemetry: DeviceTelemetrySnapshot,
    val calendarEvents: List<CalendarEventItem>,
    val notifications: List<NotificationSummaryItem>,
    val notes: List<PinnedNoteEntity>,
    val folders: List<SmartFolderEntity>,
    val folderItems: List<DeckFolderItemEntity> = emptyList(),
)

@Immutable
internal data class DragGhostState(
    val tileId: String,
    val col: Int,
    val row: Int,
    val colSpan: Int,
    val rowSpan: Int,
    val isResize: Boolean,
)

/**
 * True 2D Direct-Manipulation Visual Grid Canvas backed by GridGeometryCalculator.
 * Features:
 * - Guaranteed pixel-identical heights for sibling cards and true rowSpan > 1 heights
 * - Home-screen-style draggable edge & corner resize handles (Top, Bottom, Left, Right, Bottom-Right)
 * - Direct drag-to-move on selected tile body (long-press on unselected) with translucent snap-ghost outline & colSpan×rowSpan badge
 * - Interactive empty '+' cells + '+ Add Row' / '- Trim Row' bottom strip
 */
@Composable
fun InteractiveGridCanvas(
    config: DecodedWidgetConfig,
    liveData: CanvasLivePreviewData,
    wallpaper: SimulatedWallpaper,
    selectedTileId: String?,
    isDesktopGrid: Boolean,
    onSelectTile: (String?) -> Unit,
    onTapEmptyCell: (col: Int, row: Int) -> Unit,
    onMoveTileAbsolute: (tileId: String, targetCol: Int, targetRow: Int) -> Unit,
    onResizeTileAbsolute: (tileId: String, newCol: Int, newRow: Int, newColSpan: Int, newRowSpan: Int) -> Unit,
    onAddRow: () -> Unit,
    onTrimRow: () -> Unit,
    modifier: Modifier = Modifier,
    onManipulationActiveChanged: (Boolean) -> Unit = {},
) {
    val tokens = config.themeTokens
    val density = LocalDensity.current
    var ghost by remember { mutableStateOf<DragGhostState?>(null) }

    val containerBg = when (config.containerSurfaceStyle.normalizedForGlance()) {
        SurfaceStyle.FRAMELESS -> Color.Transparent
        SurfaceStyle.FROSTED_GLASS -> Color(
            ColorMath.withAlpha(ColorMath.parseHex(tokens.backgroundHex), tokens.surfaceAlpha.coerceIn(0.35f, 0.85f)),
        )
        else -> Color(
            ColorMath.withAlpha(ColorMath.parseHex(tokens.backgroundHex), tokens.surfaceAlpha.coerceIn(0.85f, 1f)),
        )
    }

    val backdropBrush = remember(wallpaper, tokens.accentHex, tokens.secondaryAccentHex) {
        if (wallpaper == SimulatedWallpaper.MIDNIGHT_AURORA) {
            val accentTint = ColorMath.blendArgb(0xFF1B2B65.toInt(), ColorMath.parseHex(tokens.accentHex, 0xFF60A5FA.toInt()), 0.14f)
            val secondaryTint = ColorMath.blendArgb(0xFF2D1F5E.toInt(), ColorMath.parseHex(tokens.secondaryAccentHex, 0xFFA78BFA.toInt()), 0.16f)
            Brush.linearGradient(
                colors = listOf(Color(0xFF0B1226), Color(accentTint), Color(secondaryTint)),
            )
        } else {
            Brush.linearGradient(
                colors = listOf(wallpaper.topColor, wallpaper.midColor, wallpaper.bottomColor),
            )
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(backdropBrush)
            .clickable(onClick = { onSelectTile(null) })
            .padding(14.dp),
    ) {
        val containerShape = RoundedCornerShape(tokens.cornerRadiusDp.dp)
        val containerMod = Modifier
            .fillMaxWidth()
            .clip(containerShape)
            .background(containerBg)
            .let { m ->
                val containerStyle = config.containerSurfaceStyle.normalizedForGlance()
                if (containerStyle != SurfaceStyle.FRAMELESS && tokens.borderWidthDp > 0f) {
                    val isFrosted = containerStyle == SurfaceStyle.FROSTED_GLASS
                    val borderArgb = ColorMath.parseHex(tokens.borderHex, 0xFF303B4E.toInt())
                    val topRim = Color(
                        ColorMath.withAlpha(
                            ColorMath.blendArgb(borderArgb, 0xFFFFFFFF.toInt(), if (isFrosted) 0.45f else 0.18f),
                            if (isFrosted) 0.42f else 0.55f,
                        ),
                    )
                    val bottomRim = Color(
                        ColorMath.withAlpha(
                            ColorMath.blendArgb(borderArgb, 0xFFFFFFFF.toInt(), if (isFrosted) 0.18f else 0.08f),
                            if (isFrosted) 0.18f else 0.32f,
                        ),
                    )
                    m.border(
                        BorderStroke(1.dp, Brush.linearGradient(listOf(topRim, bottomRim))),
                        containerShape,
                    )
                } else {
                    m
                }
            }
            .padding(10.dp)

        BoxWithConstraints(modifier = containerMod) {
            val grid = remember(config.canvasSpec, maxWidth, isDesktopGrid) {
                GridGeometryCalculator.computeComposeGrid(
                    spec = config.canvasSpec,
                    availableWidthDp = maxWidth.value,
                    isDesktop = isDesktopGrid,
                    cellHeightDp = 76f,
                    gapDp = 8f,
                )
            }
            val cellStepXPx = with(density) { (grid.cellWidthDp + grid.gapDp).dp.toPx() }.coerceAtLeast(1f)
            val cellStepYPx = with(density) { (grid.cellHeightDp + grid.gapDp).dp.toPx() }.coerceAtLeast(1f)
            val accentColor = Color(ColorMath.parseHex(tokens.accentHex, 0xFF38BDF8.toInt()))

            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(grid.totalHeightDp.dp),
                ) {
                    // 1. Subtle interactive empty '+' grid cells
                    grid.emptyCells.forEach { empty ->
                        Box(
                            modifier = Modifier
                                .offset(x = empty.xDp.dp, y = empty.yDp.dp)
                                .size(width = empty.widthDp.dp, height = empty.heightDp.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .border(
                                    BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                                    RoundedCornerShape(14.dp),
                                )
                                .background(Color.White.copy(alpha = 0.03f))
                                .clickable { onTapEmptyCell(empty.col, empty.row) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painter = painterResource(RainDroidIcons.Add),
                                contentDescription = "Add card at cell",
                                tint = Color.White.copy(alpha = 0.32f),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }

                    // 2. Positioned tiles (exact 2D bounds, drag-to-move, home-screen resize handles)
                    grid.tiles.forEach { positioned ->
                        val tile = positioned.tile
                        val rect = positioned.rect
                        val isSelected = tile.id == selectedTileId
                        val appearance = ColorMath.resolveCardAppearance(
                            tokens = tokens,
                            containerStyle = config.containerSurfaceStyle,
                            override = tile.styleOverride,
                        )

                        DirectManipulationTileBox(
                            tile = tile,
                            rect = rect,
                            appearance = appearance,
                            liveData = liveData,
                            isSelected = isSelected,
                            columns = grid.columns,
                            totalRows = grid.totalRows,
                            cellStepXPx = cellStepXPx,
                            cellStepYPx = cellStepYPx,
                            onSelect = { onSelectTile(tile.id) },
                            onManipulationActiveChanged = onManipulationActiveChanged,
                            onGhostChanged = { ghost = it },
                            onCommitMove = { c, r ->
                                ghost = null
                                onMoveTileAbsolute(tile.id, c, r)
                            },
                        )
                    }

                    // 2b. Unclipped 44dp 4-edge + corner resize handles rendered above all tiles
                    grid.tiles.firstOrNull { it.tile.id == selectedTileId }?.let { selected ->
                        SelectedTileResizeOverlay(
                            tile = selected.tile,
                            rect = selected.rect,
                            gridWidthDp = this@BoxWithConstraints.maxWidth.value,
                            gridHeightDp = grid.totalHeightDp,
                            columns = grid.columns,
                            cellStepXPx = cellStepXPx,
                            cellStepYPx = cellStepYPx,
                            accent = accentColor,
                            onManipulationActiveChanged = onManipulationActiveChanged,
                            onGhostChanged = { ghost = it },
                            onCommitResize = { newCol, newRow, newColSpan, newRowSpan ->
                                ghost = null
                                onResizeTileAbsolute(selected.tile.id, newCol, newRow, newColSpan, newRowSpan)
                            },
                        )
                    }

                    // 3. Live translucent magnetic snap-ghost overlay + colSpan×rowSpan badge
                    ghost?.let { g ->
                        val ghostRect = GridGeometryCalculator.cellRect(
                            col = g.col,
                            row = g.row,
                            colSpan = g.colSpan,
                            rowSpan = g.rowSpan,
                            cellWidthDp = grid.cellWidthDp,
                            cellHeightDp = grid.cellHeightDp,
                            gapDp = grid.gapDp,
                        )
                        Box(
                            modifier = Modifier
                                .offset(x = ghostRect.xDp.dp, y = ghostRect.yDp.dp)
                                .size(width = ghostRect.widthDp.dp, height = ghostRect.heightDp.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(accentColor.copy(alpha = 0.22f))
                                .border(BorderStroke(2.dp, accentColor), RoundedCornerShape(16.dp)),
                            contentAlignment = Alignment.TopEnd,
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = accentColor,
                                modifier = Modifier.padding(6.dp),
                            ) {
                                Text(
                                    text = "${g.colSpan}×${g.rowSpan}",
                                    color = Color(0xFF081018),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Expandable '+ Add Row' / '- Trim Row' bottom strip
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onAddRow) {
                Icon(
                    painter = painterResource(RainDroidIcons.Add),
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(15.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(text = "Add Row", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
            }
            val occupiedBottom = config.canvasSpec.tiles.maxOfOrNull { it.row + it.rowSpan } ?: 1
            if (GridLayoutReducer.totalVisibleRows(config.canvasSpec) > occupiedBottom.coerceAtLeast(1)) {
                TextButton(onClick = onTrimRow) {
                    Text(text = "Trim Row", color = Color.White.copy(alpha = 0.65f), fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun DirectManipulationTileBox(
    tile: GridTileSpec,
    rect: GridRectDp,
    appearance: ResolvedCardAppearance,
    liveData: CanvasLivePreviewData,
    isSelected: Boolean,
    columns: Int,
    totalRows: Int,
    cellStepXPx: Float,
    cellStepYPx: Float,
    onSelect: () -> Unit,
    onManipulationActiveChanged: (Boolean) -> Unit,
    onGhostChanged: (DragGhostState?) -> Unit,
    onCommitMove: (Int, Int) -> Unit,
) {
    val shape = RoundedCornerShape(appearance.cornerRadiusDp.dp)
    val isFrameless = appearance.surfaceStyle == SurfaceStyle.FRAMELESS
    val accent = Color(appearance.accentArgb)

    val latestTile by rememberUpdatedState(tile)
    val latestColumns by rememberUpdatedState(columns)
    val latestStepX by rememberUpdatedState(cellStepXPx)
    val latestStepY by rememberUpdatedState(cellStepYPx)
    val latestSelect by rememberUpdatedState(onSelect)
    val latestManipulation by rememberUpdatedState(onManipulationActiveChanged)
    val latestGhost by rememberUpdatedState(onGhostChanged)
    val latestCommitMove by rememberUpdatedState(onCommitMove)

    var moveAccumX by remember(tile.id) { mutableFloatStateOf(0f) }
    var moveAccumY by remember(tile.id) { mutableFloatStateOf(0f) }

    DisposableEffect(tile.id) {
        onDispose { latestManipulation(false) }
    }

    Box(
        modifier = Modifier
            .offset(x = rect.xDp.dp, y = rect.yDp.dp)
            .size(width = rect.widthDp.dp, height = rect.heightDp.dp),
    ) {
        val dragModifier = Modifier.pointerInput(tile.id, isSelected, totalRows) {
            val handleStart = {
                val t = latestTile
                latestSelect()
                moveAccumX = 0f
                moveAccumY = 0f
                latestManipulation(true)
                latestGhost(DragGhostState(t.id, t.col, t.row, t.colSpan, t.rowSpan, false))
            }
            val handleCancel = {
                latestManipulation(false)
                latestGhost(null)
            }
            val handleEnd = {
                val t = latestTile
                val dCol = (moveAccumX / latestStepX).roundToInt()
                val dRow = (moveAccumY / latestStepY).roundToInt()
                val nextCol = (t.col + dCol).coerceIn(0, (latestColumns - t.colSpan).coerceAtLeast(0))
                val nextRow = (t.row + dRow).coerceIn(0, (GridLayoutReducer.MAX_ROWS - t.rowSpan).coerceAtLeast(0))
                latestManipulation(false)
                latestCommitMove(nextCol, nextRow)
            }
            val handleDrag: (Float, Float) -> Unit = { dx, dy ->
                moveAccumX += dx
                moveAccumY += dy
                val t = latestTile
                val dCol = (moveAccumX / latestStepX).roundToInt()
                val dRow = (moveAccumY / latestStepY).roundToInt()
                val nextCol = (t.col + dCol).coerceIn(0, (latestColumns - t.colSpan).coerceAtLeast(0))
                val nextRow = (t.row + dRow).coerceIn(0, (GridLayoutReducer.MAX_ROWS - t.rowSpan).coerceAtLeast(0))
                latestGhost(DragGhostState(t.id, nextCol, nextRow, t.colSpan, t.rowSpan, false))
            }
            if (isSelected) {
                detectDragGestures(
                    onDragStart = { handleStart() },
                    onDragCancel = handleCancel,
                    onDragEnd = handleEnd,
                    onDrag = { change, dragAmount ->
                        change.consume()
                        handleDrag(dragAmount.x, dragAmount.y)
                    },
                )
            } else {
                detectDragGesturesAfterLongPress(
                    onDragStart = { handleStart() },
                    onDragCancel = handleCancel,
                    onDragEnd = handleEnd,
                    onDrag = { change, dragAmount ->
                        change.consume()
                        handleDrag(dragAmount.x, dragAmount.y)
                    },
                )
            }
        }

        val cardMod = Modifier
            .fillMaxSize()
            .clip(shape)
            .let { m -> if (isFrameless) m else m.background(Color(appearance.backgroundArgb)) }
            .let { m ->
                when {
                    isSelected -> m.border(BorderStroke(2.dp, accent), shape)
                    !isFrameless && appearance.borderWidthDp > 0f && appearance.borderArgb != 0 -> {
                        val isFrosted = appearance.surfaceStyle == SurfaceStyle.FROSTED_GLASS
                        val topRim = Color(
                            ColorMath.withAlpha(
                                ColorMath.blendArgb(appearance.borderArgb, 0xFFFFFFFF.toInt(), if (isFrosted) 0.45f else 0.18f),
                                if (isFrosted) 0.42f else 0.55f,
                            ),
                        )
                        val bottomRim = Color(
                            ColorMath.withAlpha(
                                ColorMath.blendArgb(appearance.borderArgb, 0xFFFFFFFF.toInt(), if (isFrosted) 0.18f else 0.08f),
                                if (isFrosted) 0.18f else 0.32f,
                            ),
                        )
                        m.border(BorderStroke(1.dp, Brush.linearGradient(listOf(topRim, bottomRim))), shape)
                    }
                    else -> m
                }
            }
            .then(dragModifier)
            .clickable(onClick = onSelect)
            .padding(appearance.density.paddingDp.dp)

        LiveTilePreviewContent(
            tile = tile,
            activeModule = tile.moduleType,
            slotWidthDp = rect.widthDp,
            slotHeightDp = rect.heightDp,
            appearance = appearance,
            liveData = liveData,
            modifier = cardMod,
        )
    }
}

@Composable
private fun LiveTilePreviewContent(
    tile: GridTileSpec,
    activeModule: WidgetModuleType,
    slotWidthDp: Float,
    slotHeightDp: Float,
    appearance: ResolvedCardAppearance,
    liveData: CanvasLivePreviewData,
    modifier: Modifier = Modifier,
) {
    val family = appearance.fontFamily.toComposeFontFamily()
    val scale = appearance.textScale.multiplier
    val onSurface = Color(appearance.onSurfaceArgb)
    val muted = Color(appearance.mutedTextArgb)
    val accent = Color(appearance.accentArgb)
    val locale = androidx.compose.ui.platform.LocalLocale.current.platformLocale

    val alignment = when (appearance.horizontalAlignment) {
        HorizontalAlignChoice.START -> Alignment.Start
        HorizontalAlignChoice.CENTER -> Alignment.CenterHorizontally
        HorizontalAlignChoice.END -> Alignment.End
    }
    val verticalArrangement = when (activeModule) {
        WidgetModuleType.CALENDAR, WidgetModuleType.NOTES, WidgetModuleType.NOTIFICATIONS -> Arrangement.Top
        else -> Arrangement.Center
    }

    Column(
        modifier = modifier,
        horizontalAlignment = alignment,
        verticalArrangement = verticalArrangement,
    ) {
        if (appearance.showHeader) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (appearance.showIcons) {
                    Icon(
                        painter = painterResource(moduleIconRes(activeModule)),
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(12.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                }
                Text(
                    text = (appearance.customTitle?.takeIf { it.isNotBlank() } ?: activeModule.label).uppercase(locale),
                    color = muted,
                    fontFamily = family,
                    fontSize = (9f * scale).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.height(3.dp))
        }

        when (activeModule) {
            WidgetModuleType.BENTO_STATUS_BAR -> {
                val now = LocalDateTime.now()
                val fmt = if (liveData.preferences.use24HourClock) "HH:mm" else "h:mm a"
                val timeStr = now.format(DateTimeFormatter.ofPattern(fmt, locale))
                val dateStr = now.format(DateTimeFormatter.ofPattern("EEE, MMM d", locale))
                val tempStr = liveData.weather?.currentTempFormatted(liveData.preferences.weatherUseCelsius)
                val batStr = "${liveData.telemetry.batteryPercent}%"
                val notifCount = liveData.notifications.size
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = timeStr,
                            color = onSurface,
                            fontFamily = family,
                            fontWeight = FontWeight.Bold,
                            fontSize = (16f * scale).sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = dateStr,
                            color = muted,
                            fontFamily = family,
                            fontWeight = FontWeight.Medium,
                            fontSize = (9.5f * scale).sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (tempStr != null) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = onSurface.copy(alpha = 0.11f),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Icon(
                                    painter = painterResource(
                                        RainDroidIcons.forWmoWeatherCode(
                                            liveData.weather.weatherCode,
                                            liveData.weather.isDay,
                                        ),
                                    ),
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(11.dp),
                                )
                                Text(
                                    text = tempStr,
                                    color = onSurface,
                                    fontFamily = family,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = (9.5f * scale).sp,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = onSurface.copy(alpha = 0.11f),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(
                                painter = painterResource(RainDroidIcons.Battery),
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(11.dp),
                            )
                            Text(
                                text = batStr,
                                color = onSurface,
                                fontFamily = family,
                                fontWeight = FontWeight.Bold,
                                fontSize = (9.5f * scale).sp,
                                maxLines = 1,
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = onSurface.copy(alpha = 0.11f),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(
                                painter = painterResource(RainDroidIcons.Notifications),
                                contentDescription = null,
                                tint = onSurface,
                                modifier = Modifier.size(11.dp),
                            )
                            if (notifCount > 0) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = accent,
                                ) {
                                    Text(
                                        text = "$notifCount",
                                        color = Color(0xFF0F172A),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 8.5.sp,
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 0.5.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
            WidgetModuleType.CLOCK -> {
                val now = LocalDateTime.now()
                val fmt = if (liveData.preferences.use24HourClock) "HH:mm" else "h:mm a"
                Text(
                    text = now.format(DateTimeFormatter.ofPattern(fmt, locale)),
                    color = onSurface,
                    fontFamily = family,
                    fontWeight = FontWeight.Bold,
                    fontSize = (22f * scale).sp,
                    maxLines = 1,
                )
                Text(
                    text = now.format(DateTimeFormatter.ofPattern("EEE, MMM d", locale)).uppercase(locale),
                    color = muted,
                    fontFamily = family,
                    fontSize = (10f * scale).sp,
                    maxLines = 1,
                )
            }
            WidgetModuleType.ANALOG_CLOCK -> {
                MiniAnalogDial(accent = accent, onSurface = onSurface)
            }
            WidgetModuleType.WEATHER -> {
                val weatherCfg = TileConfigCodec.decodeWeather(tile.customConfigJson)
                val w = liveData.weather
                val weatherIcon = if (w != null) {
                    RainDroidIcons.forWmoWeatherCode(w.weatherCode, w.isDay)
                } else {
                    RainDroidIcons.WeatherPartly
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (appearance.showIcons) {
                        Icon(
                            painter = painterResource(weatherIcon),
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Column {
                        Text(
                            text = w?.currentTempFormatted(liveData.preferences.weatherUseCelsius) ?: "--",
                            color = onSurface,
                            fontFamily = family,
                            fontWeight = FontWeight.Bold,
                            fontSize = (18f * scale).sp,
                            maxLines = 1,
                        )
                        Text(
                            text = w?.conditionLabel ?: liveData.preferences.weatherLocationLabel,
                            color = muted,
                            fontFamily = family,
                            fontSize = (10f * scale).sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (weatherCfg.showForecast && slotHeightDp >= 116f && w != null && w.daily.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        w.daily.take(3).forEach { day ->
                            val shortDay = runCatching {
                                LocalDate.parse(day.dateIso).format(DateTimeFormatter.ofPattern("EEE", locale))
                            }.getOrDefault(day.dateIso.takeLast(2))
                            val high = w.formatTemp(day.maxTempC, liveData.preferences.weatherUseCelsius)
                                .removeSuffix("°C").removeSuffix("°F")
                            val low = w.formatTemp(day.minTempC, liveData.preferences.weatherUseCelsius)
                                .removeSuffix("°C").removeSuffix("°F")
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(text = shortDay, color = muted, fontFamily = family, fontSize = 8.sp, maxLines = 1)
                                Text(text = "$high/$low", color = onSurface, fontFamily = family, fontSize = 8.sp, maxLines = 1)
                            }
                        }
                    }
                }
            }
            WidgetModuleType.TELEMETRY -> {
                val t = liveData.telemetry
                when (appearance.meterStyle) {
                    MeterStyle.CIRCULAR_GAUGE -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            MiniComposeArcGauge("BAT", t.batteryPercent, accent, onSurface)
                            MiniComposeArcGauge("RAM", t.ramUsedPercent, accent, onSurface)
                            MiniComposeArcGauge("DSK", t.storageUsedPercent, accent, onSurface)
                        }
                    }
                    MeterStyle.TEXT_ONLY -> {
                        Text(
                            text = "BAT ${t.batteryPercent}% · RAM ${t.ramUsedPercent}% · DSK ${t.storageUsedPercent}%",
                            color = onSurface,
                            fontFamily = family,
                            fontSize = (11f * scale).sp,
                            maxLines = 1,
                        )
                    }
                    MeterStyle.SEGMENTED_PILL -> {
                        val rows = listOf(
                            Triple(if (t.isCharging) "CHG" else "BAT", t.batteryPercent, accent),
                            Triple("RAM", t.ramUsedPercent, accent.copy(alpha = 0.85f)),
                            Triple("DSK", t.storageUsedPercent, accent.copy(alpha = 0.72f)),
                        )
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            rows.forEach { (lbl, pct, barColor) ->
                                val filled = ((pct.coerceIn(0, 100) / 100f) * 8f).roundToInt().coerceIn(0, 8)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = lbl,
                                        color = muted,
                                        fontFamily = family,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = (8.5f * scale).sp,
                                        maxLines = 1,
                                        modifier = Modifier.width(26.dp),
                                    )
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        repeat(8) { idx ->
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(5.dp)
                                                    .clip(RoundedCornerShape(3.dp))
                                                    .background(
                                                        if (idx < filled) barColor else onSurface.copy(alpha = 0.16f),
                                                    ),
                                            )
                                        }
                                    }
                                    Text(
                                        text = "$pct%",
                                        color = onSurface,
                                        fontFamily = family,
                                        fontSize = (8.5f * scale).sp,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                    MeterStyle.LINEAR_BAR -> {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "BAT ${t.batteryPercent}% · RAM ${t.ramUsedPercent}% · ${t.networkLabel}",
                                color = onSurface,
                                fontFamily = family,
                                fontSize = (10f * scale).sp,
                                maxLines = 1,
                            )
                            LinearProgressIndicator(
                                progress = { t.batteryPercent / 100f },
                                color = accent,
                                trackColor = onSurface.copy(alpha = 0.16f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp)),
                            )
                        }
                    }
                }
            }
            WidgetModuleType.BATTERY_DETAIL -> {
                val t = liveData.telemetry
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MiniComposeArcGauge(if (t.isCharging) "CHG" else "BAT", t.batteryPercent, accent, onSurface)
                    Column {
                        Text(text = "${t.batteryPercent}%", color = onSurface, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text(text = if (t.isCharging) "Charging" else t.networkLabel, color = muted, fontSize = 10.sp)
                    }
                }
            }
            WidgetModuleType.MEDIA -> {
                val track = liveData.mediaTrack
                val statusLabel = if (track.isPlaying) "Playing" else "Paused"
                val progress = if (track.durationMs > 0L) {
                    (track.positionMs.toFloat() / track.durationMs.toFloat()).coerceIn(0f, 1f)
                } else {
                    0.35f
                }
                val btnInk = if (androidx.core.graphics.ColorUtils.calculateLuminance(appearance.accentArgb) > 0.45) {
                    Color(0xFF0F172A)
                } else {
                    Color(0xFFF8FAFC)
                }
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = accent.copy(alpha = 0.20f),
                            modifier = Modifier.size(34.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    painter = painterResource(RainDroidIcons.Play),
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track.title.ifBlank { "Ready to Play" },
                                color = onSurface,
                                fontFamily = family,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = (12f * scale).sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = track.artist.ifBlank { track.source.displayName },
                                color = muted,
                                fontFamily = family,
                                fontSize = (10f * scale).sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = accent.copy(alpha = 0.18f),
                            ) {
                                Text(
                                    text = "${track.source.displayName.take(12)} · $statusLabel",
                                    color = accent,
                                    fontFamily = family,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 8.5.sp,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                )
                            }
                        }
                        if (tile.colSpan >= 3) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(onSurface.copy(alpha = 0.12f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        painter = painterResource(RainDroidIcons.SkipPrev),
                                        contentDescription = null,
                                        tint = onSurface,
                                        modifier = Modifier.size(12.dp),
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(accent),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        painter = painterResource(if (track.isPlaying) RainDroidIcons.Pause else RainDroidIcons.Play),
                                        contentDescription = null,
                                        tint = btnInk,
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(onSurface.copy(alpha = 0.12f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        painter = painterResource(RainDroidIcons.SkipNext),
                                        contentDescription = null,
                                        tint = onSurface,
                                        modifier = Modifier.size(12.dp),
                                    )
                                }
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(accent),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    painter = painterResource(if (track.isPlaying) RainDroidIcons.Pause else RainDroidIcons.Play),
                                    contentDescription = null,
                                    tint = btnInk,
                                    modifier = Modifier.size(13.dp),
                                )
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(onSurface.copy(alpha = 0.16f)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progress)
                                .height(3.dp)
                                .background(accent),
                        )
                    }
                }
            }
            WidgetModuleType.CALENDAR -> {
                val ev = liveData.calendarEvents.firstOrNull()
                if (ev == null) {
                    Text(
                        text = "Clear schedule ahead",
                        color = muted,
                        fontFamily = family,
                        fontSize = (11f * scale).sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                } else {
                    val timeFmt = DateTimeFormatter.ofPattern(
                        if (liveData.preferences.use24HourClock) "HH:mm" else "h:mm a",
                        locale,
                    )
                    val timeLabel = if (ev.allDay) {
                        "ALL DAY"
                    } else {
                        Instant.ofEpochMilli(ev.startEpochMs).atZone(ZoneId.systemDefault()).format(timeFmt)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = timeLabel,
                            color = accent,
                            fontFamily = family,
                            fontWeight = FontWeight.Bold,
                            fontSize = (10f * scale).sp,
                            maxLines = 1,
                        )
                        Text(
                            text = ev.title,
                            color = onSurface,
                            fontFamily = family,
                            fontSize = (11f * scale).sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            WidgetModuleType.NOTIFICATIONS -> {
                val context = LocalContext.current
                val notifCfg = remember(tile.customConfigJson) {
                    TileConfigCodec.decodeNotifications(tile.customConfigJson)
                }
                val metrics = TileSizeClass.fromDimensions(slotWidthDp, slotHeightDp)
                    .metrics(appearance.density.paddingDp.toFloat(), appearance.borderWidthDp > 0f)
                val grid = metrics.computeAutoNotificationGrid(notifCfg.columnsOverride)
                val groups = remember(liveData.notifications) {
                    NotificationFilterEngine.groupByApp(liveData.notifications)
                }
                if (groups.isEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            painter = painterResource(RainDroidIcons.Notifications),
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = "All caught up",
                            color = onSurface,
                            fontFamily = family,
                            fontWeight = FontWeight.Medium,
                            fontSize = (11f * scale).sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                } else {
                    val capacity = grid.capacity.coerceAtLeast(1)
                    val hasOverflow = groups.size > capacity
                    val visible = if (hasOverflow) groups.take((capacity - 1).coerceAtLeast(1)) else groups
                    val overflowCount = (groups.size - visible.size).coerceAtLeast(0)
                    val badgeTextColor = Color(
                        ColorMath.ensureReadableText(0xFFFFFFFF.toInt(), appearance.accentArgb, minContrast = 4.5),
                    )
                    val cornerDp = (grid.slotSizeDp * 0.30f).coerceIn(10f, 18f).dp
                    val slots: List<NotificationAppGroup?> = buildList {
                        visible.forEach { add(it) }
                        if (overflowCount > 0) add(null)
                    }
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        horizontalAlignment = Alignment.Start,
                    ) {
                        slots.chunked(grid.cols).forEach { rowSlots ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                rowSlots.forEach { group ->
                                    Box(
                                        modifier = Modifier.weight(1f),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (group != null) {
                                            val iconBmp = remember(group.packageName) {
                                                WidgetBitmapMemory.renderAppIconBitmap(context, group.packageName, sizePx = 72)
                                            }
                                            Box(
                                                modifier = Modifier.size(grid.slotSizeDp.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(grid.slotSizeDp.dp)
                                                        .clip(RoundedCornerShape(cornerDp))
                                                        .background(onSurface.copy(alpha = 0.10f)),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    if (iconBmp != null && !iconBmp.isRecycled) {
                                                        Image(
                                                            bitmap = iconBmp.asImageBitmap(),
                                                            contentDescription = group.appLabel,
                                                            modifier = Modifier
                                                                .size(grid.iconSizeDp.dp)
                                                                .clip(RoundedCornerShape((grid.slotSizeDp * 0.20f).coerceIn(6f, 12f).dp)),
                                                        )
                                                    } else {
                                                        Icon(
                                                            painter = painterResource(RainDroidIcons.Notifications),
                                                            contentDescription = group.appLabel,
                                                            tint = accent,
                                                            modifier = Modifier.size((grid.iconSizeDp * 0.65f).dp),
                                                        )
                                                    }
                                                }
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .clip(RoundedCornerShape(9.dp))
                                                        .background(accent)
                                                        .padding(horizontal = 4.dp, vertical = 1.dp),
                                                ) {
                                                    Text(
                                                        text = NotificationFilterEngine.formatBadgeCount(group.count),
                                                        color = badgeTextColor,
                                                        fontFamily = family,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = grid.badgeTextSp.sp,
                                                        maxLines = 1,
                                                    )
                                                }
                                            }
                                        } else {
                                            Box(
                                                modifier = Modifier
                                                    .size(grid.slotSizeDp.dp)
                                                    .clip(RoundedCornerShape(cornerDp))
                                                    .background(accent.copy(alpha = 0.22f)),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(
                                                    text = "+$overflowCount",
                                                    color = onSurface,
                                                    fontFamily = family,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = (grid.badgeTextSp + 1f).sp,
                                                    maxLines = 1,
                                                )
                                            }
                                        }
                                    }
                                }
                                repeat((grid.cols - rowSlots.size).coerceAtLeast(0)) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
            WidgetModuleType.NOTES -> {
                val note = liveData.notes.firstOrNull { it.isPinned } ?: liveData.notes.firstOrNull()
                val checklist = remember(note?.checklistJson) {
                    note?.checklistJson?.let { raw ->
                        runCatching { previewJson.decodeFromString<List<ChecklistItem>>(raw) }.getOrNull()
                    }.orEmpty()
                }
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.Start,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    if (appearance.showHeader || checklist.isEmpty()) {
                        Text(
                            text = note?.title ?: "Pinned Notes",
                            color = onSurface,
                            fontFamily = family,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = (11f * scale).sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    checklist.take(3).forEach { chk ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                painter = painterResource(
                                    if (chk.checked) RainDroidIcons.CheckboxOn else RainDroidIcons.CheckboxOff,
                                ),
                                contentDescription = null,
                                tint = if (chk.checked) accent else muted,
                                modifier = Modifier.size(11.dp),
                            )
                            Text(
                                text = chk.text,
                                color = if (chk.checked) muted else onSurface,
                                fontFamily = family,
                                fontSize = (10f * scale).sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
            WidgetModuleType.COUNTDOWN -> {
                val cfg = TileConfigCodec.decodeCountdown(tile.customConfigJson)
                val target = runCatching { LocalDate.parse(cfg.targetDateIso) }.getOrNull() ?: LocalDate.now().plusDays(30)
                val days = ChronoUnit.DAYS.between(LocalDate.now(), target)
                Text(
                    text = if (days >= 0) "${days}d" else "+${-days}d",
                    color = accent,
                    fontFamily = family,
                    fontWeight = FontWeight.Bold,
                    fontSize = (20f * scale).sp,
                )
                Text(text = cfg.eventTitle, color = muted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            WidgetModuleType.FOCUS_TIMER -> {
                val rem = liveData.preferences.focusTimerRemainingSeconds
                Text(
                    text = String.format(Locale.US, "%02d:%02d", rem / 60, rem % 60),
                    color = onSurface,
                    fontFamily = family,
                    fontWeight = FontWeight.Bold,
                    fontSize = (18f * scale).sp,
                )
                Text(
                    text = if (liveData.preferences.focusTimerRunning) "Focus Active" else "Tap Start on widget",
                    color = accent,
                    fontSize = 10.sp,
                )
            }
            WidgetModuleType.SMART_FOLDER -> {
                val dockCfg = TileConfigCodec.decodeQuickDock(tile.customConfigJson)
                val folder = tile.folderId?.let { id -> liveData.folders.firstOrNull { it.folderId == id } }
                    ?: liveData.folders.firstOrNull()
                val folderTint = accent
                val folderItems = if (folder != null) {
                    liveData.folderItems.filter { it.folderId == folder.folderId }.sortedBy { it.sortOrder }
                } else {
                    emptyList()
                }
                val launchableItems = folderItems.filter {
                    it.itemType == DeckItemType.APP.name || it.itemType == DeckItemType.SHORTCUT.name
                }
                val hasNestedWidgets = folderItems.any {
                    it.itemType == DeckItemType.INTERNAL_WIDGET.name || it.itemType == DeckItemType.EXTERNAL_APPWIDGET_HOOK.name
                }
                if (dockCfg.cardStyle == QuickDockCardStyle.COMPACT_BUTTON) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (appearance.showIcons) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(folderTint.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    painter = painterResource(RainDroidIcons.byKey(folder?.iconName)),
                                    contentDescription = null,
                                    tint = folderTint,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                        Text(
                            text = "Open Dock",
                            color = onSurface,
                            fontFamily = family,
                            fontWeight = FontWeight.Bold,
                            fontSize = (12f * scale).sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            painter = painterResource(RainDroidIcons.ChevronRight),
                            contentDescription = null,
                            tint = muted,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                } else if (launchableItems.isEmpty() && !hasNestedWidgets) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(folderTint.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painter = painterResource(RainDroidIcons.byKey(folder?.iconName)),
                                contentDescription = null,
                                tint = folderTint,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        Text(
                            text = "Tap to pick apps",
                            color = muted,
                            fontFamily = family,
                            fontSize = (11f * scale).sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                } else {
                    val metrics = TileSizeClass.fromDimensions(slotWidthDp, slotHeightDp)
                        .metrics(appearance.density.paddingDp.toFloat(), appearance.borderWidthDp > 0f)
                    val showLabels = dockCfg.showAppLabels && metrics.innerHeightDp >= 88f
                    val autoGrid = metrics.computeAutoDockGrid(showLabels, dockCfg.columnsOverride)
                    val visibleItems = launchableItems.take(autoGrid.capacity)
                    val gridRows = visibleItems.chunked(autoGrid.cols)
                    val tileSizeDp = autoGrid.tileSizeDp.coerceIn(28f, 44f)
                    val rowUnitDp = tileSizeDp + if (showLabels) 12f else 0f
                    val rowCount = gridRows.size.coerceAtLeast(1)
                    val pillHeightDp = (rowCount * rowUnitDp + (rowCount - 1) * 5f).coerceAtLeast(tileSizeDp)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(onSurface.copy(alpha = 0.07f))
                            .padding(horizontal = 6.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            gridRows.forEach { rowEntries ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    rowEntries.forEach { entry ->
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(tileSizeDp.dp)
                                                    .clip(RoundedCornerShape((tileSizeDp * 0.30f).coerceIn(8f, 14f).dp))
                                                    .background(onSurface.copy(alpha = 0.14f)),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(
                                                    text = entry.label.take(1).uppercase(locale),
                                                    color = folderTint,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 11.sp,
                                                    maxLines = 1,
                                                )
                                            }
                                            if (showLabels) {
                                                Text(
                                                    text = entry.label,
                                                    color = muted,
                                                    fontFamily = family,
                                                    fontSize = 8.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                    repeat((autoGrid.cols - rowEntries.size).coerceAtLeast(0)) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }

                        Column(
                            modifier = Modifier
                                .width(autoGrid.pillWidthDp.coerceIn(44f, 62f).dp)
                                .height(pillHeightDp.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(folderTint.copy(alpha = 0.22f))
                                .padding(horizontal = 4.dp, vertical = 3.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                painter = painterResource(RainDroidIcons.byKey(folder?.iconName)),
                                contentDescription = null,
                                tint = folderTint,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "Dock",
                                color = onSurface,
                                fontFamily = family,
                                fontWeight = FontWeight.Medium,
                                fontSize = 8.5.sp,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
            WidgetModuleType.CUSTOM_BANNER -> {
                val cfg = TileConfigCodec.decodeBanner(tile.customConfigJson)
                Text(
                    text = cfg.headline,
                    color = onSurface,
                    fontFamily = family,
                    fontWeight = FontWeight.Bold,
                    fontSize = (16f * scale).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (cfg.subtitle.isNotBlank()) {
                    Text(text = cfg.subtitle, color = accent, fontSize = 10.sp, maxLines = 1)
                }
            }
            WidgetModuleType.COMMAND_PILL -> {
                val dockCfg = TileConfigCodec.decodeCommandDock(tile.customConfigJson)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (dockCfg.showSearchPill || dockCfg.dockApps.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = onSurface.copy(alpha = 0.10f),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                text = "Search apps, folders, math…",
                                color = muted,
                                fontFamily = family,
                                fontSize = (11f * scale).sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            )
                        }
                    }
                    dockCfg.dockApps.take(4).forEach { app ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = accent.copy(alpha = 0.20f),
                        ) {
                            Text(
                                text = app.label.take(4),
                                color = onSurface,
                                fontFamily = family,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = (10f * scale).sp,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp),
                            )
                        }
                    }
                }
            }
            WidgetModuleType.WEBHOOK -> {
                val cfg = TileConfigCodec.decodeWebhook(tile.customConfigJson)
                Text(
                    text = cfg.label.ifBlank { "Server Action" },
                    color = onSurface,
                    fontFamily = family,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = (12f * scale).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${cfg.httpMethod} · ${cfg.lastStatusLabel}",
                    color = accent,
                    fontFamily = family,
                    fontSize = (10f * scale).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * Reusable scaled visual thumbnail rendered inside WidgetsHubScreen (Graphical Widget Browser)
 * and WidgetCanvasActivity (Automatic Placement Picker).
 */
@Composable
fun CanvasMiniaturePreview(
    canvasSpec: GridCanvasSpec,
    themeTokens: ThemeTokens,
    containerSurfaceStyle: SurfaceStyle,
    modifier: Modifier = Modifier,
    height: Dp = 112.dp,
) {
    val bgColor = Color(ColorMath.parseHex(themeTokens.backgroundHex, 0xFF0D1117.toInt()))
    val accent = Color(ColorMath.parseHex(themeTokens.accentHex, 0xFF38BDF8.toInt()))
    val onSurface = Color(ColorMath.parseHex(themeTokens.onSurfaceHex, 0xFFF8FAFC.toInt()))
    val isFrameless = containerSurfaceStyle == SurfaceStyle.FRAMELESS

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF071326), Color(0xFF102A43), Color(0xFF1B1F3A)),
                ),
            )
            .padding(8.dp),
    ) {
        val innerW = maxWidth.value
        val innerH = (maxHeight.value - 8f).coerceAtLeast(48f)
        val glanceLayout = remember(canvasSpec, innerW, innerH) {
            GridGeometryCalculator.computeGlanceGrid(
                spec = canvasSpec,
                containerWidthDp = innerW - 12f,
                containerHeightDp = innerH - 12f,
                isDesktop = false,
                gapDp = 4f,
            )
        }
        val frameShape = RoundedCornerShape(12.dp)
        val frameMod = Modifier
            .fillMaxSize()
            .clip(frameShape)
            .let { m ->
                if (isFrameless) m
                else m.background(bgColor.copy(alpha = themeTokens.surfaceAlpha.coerceIn(0.45f, 0.96f)))
                    .border(1.dp, accent.copy(alpha = 0.28f), frameShape)
            }
            .padding(6.dp)

        Column(
            modifier = frameMod,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            glanceLayout.bands.forEach { band ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(band.rowSpan.toFloat()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    band.columns.forEach { colStack ->
                        Column(
                            modifier = Modifier
                                .weight(colStack.colSpan.toFloat())
                                .fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            colStack.slots.forEach { slot ->
                                val appearance = ColorMath.resolveCardAppearance(
                                    tokens = themeTokens,
                                    containerStyle = containerSurfaceStyle,
                                    override = slot.tile.styleOverride,
                                )
                                val tileShape = RoundedCornerShape(7.dp)
                                val tileFrameless = appearance.surfaceStyle == SurfaceStyle.FRAMELESS
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(slot.tile.rowSpan.toFloat())
                                        .clip(tileShape)
                                        .background(
                                            if (tileFrameless) Color.Transparent
                                            else Color(appearance.backgroundArgb),
                                        )
                                        .border(
                                            width = if (tileFrameless) 0.5.dp else 0.75.dp,
                                            color = if (tileFrameless) onSurface.copy(alpha = 0.22f) else accent.copy(alpha = 0.35f),
                                            shape = tileShape,
                                        )
                                        .padding(horizontal = 6.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        painter = painterResource(moduleIconRes(slot.tile.effectiveModuleType())),
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(11.dp),
                                    )
                                    Text(
                                        text = slot.tile.effectiveModuleType().label,
                                        color = onSurface,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniAnalogDial(
    accent: Color,
    onSurface: Color,
) {
    val now = LocalDateTime.now()
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(56.dp)) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val r = size.minDimension * 0.45f
            drawCircle(color = onSurface.copy(alpha = 0.32f), radius = r, style = Stroke(width = 2.dp.toPx()))
            val hourRad = Math.toRadians(((now.hour % 12) + now.minute / 60.0) * 30.0 - 90.0)
            val minRad = Math.toRadians(now.minute * 6.0 - 90.0)
            drawLine(
                color = onSurface,
                start = Offset(cx, cy),
                end = Offset(cx + (cos(hourRad) * r * 0.52f).toFloat(), cy + (sin(hourRad) * r * 0.52f).toFloat()),
                strokeWidth = 3.dp.toPx(),
                cap = StrokeCap.Round,
            )
            drawLine(
                color = accent,
                start = Offset(cx, cy),
                end = Offset(cx + (cos(minRad) * r * 0.74f).toFloat(), cy + (sin(minRad) * r * 0.74f).toFloat()),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round,
            )
            drawCircle(color = accent, radius = 3.dp.toPx())
        }
    }
}

@Composable
private fun MiniComposeArcGauge(
    label: String,
    percent: Int,
    accent: Color,
    textColor: Color,
) {
    Box(
        modifier = Modifier.size(44.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(42.dp)) {
            val stroke = 3.5.dp.toPx()
            val inset = stroke / 2f
            val arcSize = Size(size.width - stroke, size.height - stroke)
            drawArc(
                color = textColor.copy(alpha = 0.18f),
                startAngle = 135f,
                sweepAngle = 270f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
            drawArc(
                color = accent,
                startAngle = 135f,
                sweepAngle = 270f * (percent.coerceIn(0, 100) / 100f),
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(text = "$percent%", color = textColor, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            Text(text = label, color = textColor.copy(alpha = 0.7f), fontSize = 7.sp)
        }
    }
}

fun moduleIconRes(type: WidgetModuleType): Int = when (type) {
    WidgetModuleType.CLOCK, WidgetModuleType.ANALOG_CLOCK -> RainDroidIcons.Clock
    WidgetModuleType.WEATHER -> RainDroidIcons.WeatherPartly
    WidgetModuleType.CALENDAR, WidgetModuleType.COUNTDOWN -> RainDroidIcons.Calendar
    WidgetModuleType.MEDIA -> RainDroidIcons.Play
    WidgetModuleType.NOTIFICATIONS -> RainDroidIcons.Notifications
    WidgetModuleType.NOTES -> RainDroidIcons.Note
    WidgetModuleType.SMART_FOLDER -> RainDroidIcons.Folder
    WidgetModuleType.TELEMETRY -> RainDroidIcons.Ram
    WidgetModuleType.BATTERY_DETAIL -> RainDroidIcons.Battery
    WidgetModuleType.FOCUS_TIMER -> RainDroidIcons.SleepTimer
    WidgetModuleType.CUSTOM_BANNER -> RainDroidIcons.SkinPack
    WidgetModuleType.BENTO_STATUS_BAR -> RainDroidIcons.Widgets
    WidgetModuleType.COMMAND_PILL -> RainDroidIcons.Command
    WidgetModuleType.WEBHOOK -> RainDroidIcons.Webhook
}
