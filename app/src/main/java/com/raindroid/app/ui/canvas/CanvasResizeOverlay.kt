package com.raindroid.app.ui.canvas

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.raindroid.app.widget.GridLayoutReducer
import com.raindroid.app.widget.GridRectDp
import com.raindroid.app.widget.GridTileSpec
import kotlin.math.roundToInt

internal enum class ResizeEdge { TOP, BOTTOM, LEFT, RIGHT, BOTTOM_RIGHT }

internal data class ResizeTarget(
    val col: Int,
    val row: Int,
    val colSpan: Int,
    val rowSpan: Int,
)

internal fun computeResizeTarget(
    tile: GridTileSpec,
    edge: ResizeEdge,
    dCols: Int,
    dRows: Int,
    columns: Int,
): ResizeTarget {
    val safeCols = columns.coerceAtLeast(1)
    return when (edge) {
        ResizeEdge.RIGHT -> {
            val maxSpan = (safeCols - tile.col).coerceAtLeast(1)
            ResizeTarget(tile.col, tile.row, (tile.colSpan + dCols).coerceIn(1, maxSpan), tile.rowSpan)
        }
        ResizeEdge.LEFT -> {
            val rightEdge = (tile.col + tile.colSpan).coerceIn(1, safeCols)
            val nextCol = (tile.col + dCols).coerceIn(0, rightEdge - 1)
            val nextSpan = (rightEdge - nextCol).coerceIn(1, safeCols)
            ResizeTarget(nextCol, tile.row, nextSpan, tile.rowSpan)
        }
        ResizeEdge.TOP -> {
            val bottomEdge = (tile.row + tile.rowSpan).coerceIn(1, GridLayoutReducer.MAX_ROWS)
            val minRow = (bottomEdge - 4).coerceAtLeast(0)
            val nextRow = (tile.row + dRows).coerceIn(minRow, bottomEdge - 1)
            val nextRowSpan = (bottomEdge - nextRow).coerceIn(1, 4)
            ResizeTarget(tile.col, nextRow, tile.colSpan, nextRowSpan)
        }
        ResizeEdge.BOTTOM -> {
            val maxRowSpan = (GridLayoutReducer.MAX_ROWS - tile.row).coerceIn(1, 4)
            ResizeTarget(tile.col, tile.row, tile.colSpan, (tile.rowSpan + dRows).coerceIn(1, maxRowSpan))
        }
        ResizeEdge.BOTTOM_RIGHT -> {
            val maxSpan = (safeCols - tile.col).coerceAtLeast(1)
            val maxRowSpan = (GridLayoutReducer.MAX_ROWS - tile.row).coerceIn(1, 4)
            ResizeTarget(
                tile.col,
                tile.row,
                (tile.colSpan + dCols).coerceIn(1, maxSpan),
                (tile.rowSpan + dRows).coerceIn(1, maxRowSpan),
            )
        }
    }
}

/**
 * Sibling overlay inside the full grid Box so 44dp resize handle hit targets are never clipped
 * by a tile's own layout bounds and always win touch dispatch over card move gestures.
 */
@Composable
internal fun SelectedTileResizeOverlay(
    tile: GridTileSpec,
    rect: GridRectDp,
    gridWidthDp: Float,
    gridHeightDp: Float,
    columns: Int,
    cellStepXPx: Float,
    cellStepYPx: Float,
    accent: Color,
    onManipulationActiveChanged: (Boolean) -> Unit,
    onGhostChanged: (DragGhostState?) -> Unit,
    onCommitResize: (newCol: Int, newRow: Int, newColSpan: Int, newRowSpan: Int) -> Unit,
) {
    val latestManipulationCallback by rememberUpdatedState(onManipulationActiveChanged)
    DisposableEffect(tile.id) {
        onDispose { latestManipulationCallback(false) }
    }

    val handleSizeDp = 44f
    val halfHandle = handleSizeDp / 2f
    val maxX = (gridWidthDp - handleSizeDp).coerceAtLeast(0f)
    val maxY = (gridHeightDp - handleSizeDp).coerceAtLeast(0f)

    ResizeEdge.entries.forEach { edge ->
        val rawCenterX = when (edge) {
            ResizeEdge.LEFT -> rect.xDp
            ResizeEdge.RIGHT, ResizeEdge.BOTTOM_RIGHT -> rect.xDp + rect.widthDp
            ResizeEdge.TOP, ResizeEdge.BOTTOM -> rect.xDp + rect.widthDp / 2f
        }
        val rawCenterY = when (edge) {
            ResizeEdge.TOP -> rect.yDp
            ResizeEdge.BOTTOM, ResizeEdge.BOTTOM_RIGHT -> rect.yDp + rect.heightDp
            ResizeEdge.LEFT, ResizeEdge.RIGHT -> rect.yDp + rect.heightDp / 2f
        }
        val boxX = (rawCenterX - halfHandle).coerceIn(0f, maxX)
        val boxY = (rawCenterY - halfHandle).coerceIn(0f, maxY)
        val visualOffsetX = rawCenterX - (boxX + halfHandle)
        val visualOffsetY = rawCenterY - (boxY + halfHandle)

        UnclippedResizeHandle(
            edge = edge,
            tile = tile,
            columns = columns,
            cellStepXPx = cellStepXPx,
            cellStepYPx = cellStepYPx,
            accent = accent,
            visualOffsetXDp = visualOffsetX,
            visualOffsetYDp = visualOffsetY,
            halfHandleDp = halfHandle,
            modifier = Modifier
                .offset(x = boxX.dp, y = boxY.dp)
                .size(handleSizeDp.dp)
                .zIndex(4f),
            onManipulationActiveChanged = onManipulationActiveChanged,
            onGhostChanged = onGhostChanged,
            onCommitResize = onCommitResize,
        )
    }
}

@Composable
private fun UnclippedResizeHandle(
    edge: ResizeEdge,
    tile: GridTileSpec,
    columns: Int,
    cellStepXPx: Float,
    cellStepYPx: Float,
    accent: Color,
    visualOffsetXDp: Float,
    visualOffsetYDp: Float,
    halfHandleDp: Float,
    modifier: Modifier,
    onManipulationActiveChanged: (Boolean) -> Unit,
    onGhostChanged: (DragGhostState?) -> Unit,
    onCommitResize: (newCol: Int, newRow: Int, newColSpan: Int, newRowSpan: Int) -> Unit,
) {
    val latestTile by rememberUpdatedState(tile)
    val latestColumns by rememberUpdatedState(columns)
    val latestStepX by rememberUpdatedState(cellStepXPx)
    val latestStepY by rememberUpdatedState(cellStepYPx)
    val latestManipulation by rememberUpdatedState(onManipulationActiveChanged)
    val latestGhost by rememberUpdatedState(onGhostChanged)
    val latestCommit by rememberUpdatedState(onCommitResize)

    var accumX by remember(tile.id, edge) { mutableFloatStateOf(0f) }
    var accumY by remember(tile.id, edge) { mutableFloatStateOf(0f) }

    Box(
        modifier = modifier.pointerInput(tile.id, edge) {
            detectDragGestures(
                onDragStart = {
                    val t = latestTile
                    accumX = 0f
                    accumY = 0f
                    latestManipulation(true)
                    latestGhost(DragGhostState(t.id, t.col, t.row, t.colSpan, t.rowSpan, true))
                },
                onDragCancel = {
                    latestManipulation(false)
                    latestGhost(null)
                },
                onDragEnd = {
                    val t = latestTile
                    val dCols = (accumX / latestStepX).roundToInt()
                    val dRows = (accumY / latestStepY).roundToInt()
                    val target = computeResizeTarget(t, edge, dCols, dRows, latestColumns)
                    latestManipulation(false)
                    latestCommit(target.col, target.row, target.colSpan, target.rowSpan)
                },
                onDrag = { change, dragAmount ->
                    change.consume()
                    accumX += dragAmount.x
                    accumY += dragAmount.y
                    val t = latestTile
                    val dCols = (accumX / latestStepX).roundToInt()
                    val dRows = (accumY / latestStepY).roundToInt()
                    val target = computeResizeTarget(t, edge, dCols, dRows, latestColumns)
                    latestGhost(DragGhostState(t.id, target.col, target.row, target.colSpan, target.rowSpan, true))
                },
            )
        },
        contentAlignment = Alignment.Center,
    ) {
        val pillShape = if (edge == ResizeEdge.BOTTOM_RIGHT) CircleShape else RoundedCornerShape(4.dp)
        val dotWFloat = when (edge) {
            ResizeEdge.TOP, ResizeEdge.BOTTOM -> 22f
            ResizeEdge.BOTTOM_RIGHT -> 14f
            else -> 7f
        }
        val dotHFloat = when (edge) {
            ResizeEdge.LEFT, ResizeEdge.RIGHT -> 22f
            ResizeEdge.BOTTOM_RIGHT -> 14f
            else -> 7f
        }
        val maxVisualShiftX = (halfHandleDp - dotWFloat / 2f).coerceAtLeast(0f)
        val maxVisualShiftY = (halfHandleDp - dotHFloat / 2f).coerceAtLeast(0f)
        val clampedVisualX = visualOffsetXDp.coerceIn(-maxVisualShiftX, maxVisualShiftX)
        val clampedVisualY = visualOffsetYDp.coerceIn(-maxVisualShiftY, maxVisualShiftY)
        Box(
            modifier = Modifier
                .offset(x = clampedVisualX.dp, y = clampedVisualY.dp)
                .size(width = dotWFloat.dp, height = dotHFloat.dp)
                .clip(pillShape)
                .background(accent)
                .border(1.5.dp, Color.White, pillShape),
        )
    }
}
