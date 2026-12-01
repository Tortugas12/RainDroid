package com.raindroid.app.ui.canvas

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.raindroid.app.core.design.ColorMath
import com.raindroid.app.core.design.HorizontalAlignChoice
import com.raindroid.app.core.design.MeterStyle
import com.raindroid.app.core.design.RainDroidIcons
import com.raindroid.app.core.design.ResolvedCardAppearance
import com.raindroid.app.core.design.SurfaceStyle
import com.raindroid.app.core.design.toComposeFontFamily
import com.raindroid.app.data.db.PinnedNoteEntity
import com.raindroid.app.data.db.SmartFolderEntity
import com.raindroid.app.data.prefs.AppPreferencesSnapshot
import com.raindroid.app.data.repo.CalendarEventItem
import com.raindroid.app.data.repo.DeviceTelemetrySnapshot
import com.raindroid.app.data.repo.NotificationSummaryItem
import com.raindroid.app.data.repo.WeatherSnapshot
import com.raindroid.app.media.MediaTrackState
import com.raindroid.app.widget.DecodedWidgetConfig
import com.raindroid.app.widget.GridLayoutReducer
import com.raindroid.app.widget.GridTileSpec
import com.raindroid.app.widget.WidgetModuleType
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

enum class SimulatedWallpaper(
    val label: String,
    val topColor: Color,
    val midColor: Color,
    val bottomColor: Color,
) {
    MIDNIGHT_AURORA("Midnight Aurora", Color(0xFF071326), Color(0xFF0F2942), Color(0xFF1A1B3A)),
    ALPINE_SLATE("Alpine Slate", Color(0xFF1E293B), Color(0xFF334155), Color(0xFF0F172A)),
    WARM_TERRACOTTA("Warm Terracotta", Color(0xFF3B1D14), Color(0xFF7C3A22), Color(0xFF1F1715)),
    AMOLED_VOID("AMOLED Void", Color(0xFF000000), Color(0xFF05070B), Color(0xFF000000)),
}

data class CanvasLivePreviewData(
    val preferences: AppPreferencesSnapshot,
    val weather: WeatherSnapshot?,
    val mediaTrack: MediaTrackState,
    val telemetry: DeviceTelemetrySnapshot,
    val calendarEvents: List<CalendarEventItem>,
    val notifications: List<NotificationSummaryItem>,
    val notes: List<PinnedNoteEntity>,
    val folders: List<SmartFolderEntity>,
)

/**
 * Interactive drag-and-drop visual grid canvas backed by real live app data
 * over a selectable simulated wallpaper so FRAMELESS and FROSTED_GLASS HUDs preview faithfully.
 */
@Composable
fun InteractiveGridCanvas(
    config: DecodedWidgetConfig,
    liveData: CanvasLivePreviewData,
    wallpaper: SimulatedWallpaper,
    selectedTileId: String?,
    isDesktopGrid: Boolean,
    onSelectTile: (String) -> Unit,
    onMoveTileByDelta: (tileId: String, deltaCols: Int, deltaRows: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val columns = GridLayoutReducer.effectiveColumns(config.canvasSpec, isDesktop = isDesktopGrid)
    val reflowed = remember(config.canvasSpec, columns) {
        GridLayoutReducer.reflowToColumns(config.canvasSpec, columns)
    }
    val rows = remember(reflowed) { reflowed.tiles.groupBy { it.row }.toSortedMap() }
    val tokens = config.themeTokens

    val containerBg = when (config.containerSurfaceStyle) {
        SurfaceStyle.FRAMELESS -> Color.Transparent
        SurfaceStyle.FROSTED_GLASS -> Color(
            ColorMath.withAlpha(ColorMath.parseHex(tokens.backgroundHex), tokens.surfaceAlpha.coerceIn(0.35f, 0.85f)),
        )
        SurfaceStyle.SOLID_CARD, SurfaceStyle.IMAGE_BACKDROP -> Color(
            ColorMath.withAlpha(ColorMath.parseHex(tokens.backgroundHex), tokens.surfaceAlpha.coerceIn(0.85f, 1f)),
        )
        SurfaceStyle.GRADIENT -> Color.Transparent
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(wallpaper.topColor, wallpaper.midColor, wallpaper.bottomColor),
                ),
            )
            .padding(16.dp),
    ) {
        val containerShape = RoundedCornerShape(tokens.cornerRadiusDp.dp)
        val containerMod = Modifier
            .fillMaxWidth()
            .clip(containerShape)
            .let { m ->
                when (config.containerSurfaceStyle) {
                    SurfaceStyle.GRADIENT -> m.background(
                        Brush.linearGradient(
                            listOf(
                                Color(ColorMath.parseHex(tokens.backgroundHex)),
                                Color(ColorMath.parseHex(tokens.gradientEndHex)),
                            ),
                        ),
                    )
                    else -> m.background(containerBg)
                }
            }
            .let { m ->
                if (config.containerSurfaceStyle != SurfaceStyle.FRAMELESS && tokens.borderWidthDp > 0f) {
                    m.border(
                        BorderStroke(tokens.borderWidthDp.dp, Color(ColorMath.parseHex(tokens.borderHex))),
                        containerShape,
                    )
                } else {
                    m
                }
            }
            .padding(10.dp)

        Column(
            modifier = containerMod,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            rows.values.forEach { rowTiles ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    rowTiles.sortedBy { it.col }.forEach { tile ->
                        val appearance = ColorMath.resolveCardAppearance(
                            tokens = tokens,
                            containerStyle = config.containerSurfaceStyle,
                            override = tile.styleOverride,
                        )
                        val isSelected = tile.id == selectedTileId
                        LiveCanvasTile(
                            tile = tile,
                            appearance = appearance,
                            liveData = liveData,
                            isSelected = isSelected,
                            modifier = Modifier.weight(tile.colSpan.toFloat().coerceAtLeast(1f)),
                            onClick = { onSelectTile(tile.id) },
                            onDraggedCells = { dx, dy -> onMoveTileByDelta(tile.id, dx, dy) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveCanvasTile(
    tile: GridTileSpec,
    appearance: ResolvedCardAppearance,
    liveData: CanvasLivePreviewData,
    isSelected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onDraggedCells: (Int, Int) -> Unit,
) {
    var accumX by remember(tile.id) { mutableFloatStateOf(0f) }
    var accumY by remember(tile.id) { mutableFloatStateOf(0f) }
    val shape = RoundedCornerShape(appearance.cornerRadiusDp.dp)
    val isFrameless = appearance.surfaceStyle == SurfaceStyle.FRAMELESS
    val family = appearance.fontFamily.toComposeFontFamily()
    val scale = appearance.textScale.multiplier
    val onSurface = Color(appearance.onSurfaceArgb)
    val muted = Color(appearance.mutedTextArgb)
    val accent = Color(appearance.accentArgb)

    val alignment = when (appearance.horizontalAlignment) {
        HorizontalAlignChoice.START -> Alignment.Start
        HorizontalAlignChoice.CENTER -> Alignment.CenterHorizontally
        HorizontalAlignChoice.END -> Alignment.End
    }

    val tileMod = modifier
        .clip(shape)
        .let { m ->
            when {
                isFrameless -> m
                appearance.surfaceStyle == SurfaceStyle.GRADIENT -> m.background(
                    Brush.linearGradient(listOf(Color(appearance.backgroundArgb), Color(appearance.gradientEndArgb))),
                )
                else -> m.background(Color(appearance.backgroundArgb))
            }
        }
        .let { m ->
            when {
                isSelected -> m.border(BorderStroke(2.dp, accent), shape)
                !isFrameless && appearance.borderWidthDp > 0f -> m.border(
                    BorderStroke(appearance.borderWidthDp.dp, Color(appearance.borderArgb)),
                    shape,
                )
                else -> m
            }
        }
        .pointerInput(tile.id) {
            detectDragGestures(
                onDragStart = {
                    accumX = 0f
                    accumY = 0f
                },
                onDragEnd = {
                    val deltaCols = (accumX / 90f).toInt()
                    val deltaRows = (accumY / 90f).toInt()
                    if (deltaCols != 0 || deltaRows != 0) {
                        onDraggedCells(deltaCols, deltaRows)
                    }
                    accumX = 0f
                    accumY = 0f
                },
                onDrag = { change, dragAmount ->
                    change.consume()
                    accumX += dragAmount.x
                    accumY += dragAmount.y
                },
            )
        }
        .clickable(onClick = onClick)
        .padding(appearance.density.paddingDp.dp)

    Column(
        modifier = tileMod,
        horizontalAlignment = alignment,
    ) {
        if (appearance.showHeader) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (appearance.showIcons) {
                    Icon(
                        painter = painterResource(moduleIconRes(tile.moduleType)),
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(13.dp),
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                }
                Text(
                    text = (appearance.customTitle?.takeIf { it.isNotBlank() } ?: tile.moduleType.label).uppercase(),
                    color = muted,
                    fontFamily = family,
                    fontSize = (10f * scale).sp,
                    letterSpacing = appearance.letterSpacingSp.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
        }

        val locale = androidx.compose.ui.platform.LocalLocale.current.platformLocale
        when (tile.moduleType) {
            WidgetModuleType.CLOCK -> {
                val now = LocalDateTime.now()
                val fmt = if (liveData.preferences.use24HourClock) "HH:mm" else "h:mm a"
                Text(
                    text = now.format(DateTimeFormatter.ofPattern(fmt, locale)),
                    color = onSurface,
                    fontFamily = family,
                    fontWeight = FontWeight.Bold,
                    fontSize = (24f * scale).sp,
                    letterSpacing = appearance.letterSpacingSp.sp,
                )
                Text(
                    text = now.format(DateTimeFormatter.ofPattern("EEE, MMM d", locale)).uppercase(locale),
                    color = muted,
                    fontFamily = family,
                    fontSize = (11f * scale).sp,
                )
            }
            WidgetModuleType.WEATHER -> {
                val w = liveData.weather
                Text(
                    text = w?.currentTempFormatted(liveData.preferences.weatherUseCelsius) ?: "--",
                    color = onSurface,
                    fontFamily = family,
                    fontWeight = FontWeight.Bold,
                    fontSize = (20f * scale).sp,
                )
                Text(
                    text = w?.conditionLabel ?: liveData.preferences.weatherLocationLabel,
                    color = muted,
                    fontFamily = family,
                    fontSize = (11f * scale).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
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
                        )
                    }
                    MeterStyle.LINEAR_BAR, MeterStyle.SEGMENTED_PILL -> {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "BAT ${t.batteryPercent}% · RAM ${t.ramUsedPercent}% · ${t.networkLabel}",
                                color = onSurface,
                                fontFamily = family,
                                fontSize = (11f * scale).sp,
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
            WidgetModuleType.MEDIA -> {
                val track = liveData.mediaTrack
                Text(
                    text = track.title.ifBlank { "Ready for ${track.source.displayName}" },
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
            }
            WidgetModuleType.CALENDAR -> {
                val ev = liveData.calendarEvents.firstOrNull()
                Text(
                    text = ev?.title ?: "Clear schedule ahead",
                    color = onSurface,
                    fontFamily = family,
                    fontSize = (12f * scale).sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            WidgetModuleType.NOTIFICATIONS -> {
                val n = liveData.notifications.firstOrNull()
                Text(
                    text = n?.title ?: "All caught up",
                    color = onSurface,
                    fontFamily = family,
                    fontSize = (12f * scale).sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            WidgetModuleType.NOTES -> {
                val note = liveData.notes.firstOrNull { it.isPinned } ?: liveData.notes.firstOrNull()
                Text(
                    text = note?.title ?: "No pinned notes",
                    color = onSurface,
                    fontFamily = family,
                    fontSize = (12f * scale).sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            WidgetModuleType.SMART_FOLDER -> {
                val folder = tile.folderId?.let { id -> liveData.folders.firstOrNull { it.folderId == id } }
                    ?: liveData.folders.firstOrNull()
                Text(
                    text = folder?.name ?: "Smart Folder",
                    color = onSurface,
                    fontFamily = family,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = (12f * scale).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            WidgetModuleType.COMMAND_PILL -> {
                Text(
                    text = "Search apps, folders, math…",
                    color = muted,
                    fontFamily = family,
                    fontSize = (12f * scale).sp,
                )
            }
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
        modifier = Modifier.size(46.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(44.dp)) {
            val stroke = 4.dp.toPx()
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
            Text(text = "$percent%", color = textColor, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Text(text = label, color = textColor.copy(alpha = 0.7f), fontSize = 7.sp)
        }
    }
}

private fun moduleIconRes(type: WidgetModuleType): Int = when (type) {
    WidgetModuleType.CLOCK -> RainDroidIcons.Clock
    WidgetModuleType.WEATHER -> RainDroidIcons.WeatherPartly
    WidgetModuleType.CALENDAR -> RainDroidIcons.Calendar
    WidgetModuleType.MEDIA -> RainDroidIcons.Play
    WidgetModuleType.NOTIFICATIONS -> RainDroidIcons.Notifications
    WidgetModuleType.NOTES -> RainDroidIcons.Note
    WidgetModuleType.SMART_FOLDER -> RainDroidIcons.Folder
    WidgetModuleType.TELEMETRY -> RainDroidIcons.Ram
    WidgetModuleType.COMMAND_PILL -> RainDroidIcons.Command
}
