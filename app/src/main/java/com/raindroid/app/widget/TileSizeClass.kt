package com.raindroid.app.widget

enum class TileHeightTier {
    COMPACT,
    STANDARD,
    TALL,
}

enum class TileWidthTier {
    NARROW,
    MEDIUM,
    WIDE,
}

/**
 * Exact responsive size classification for an individual Glance tile slot based on its
 * computed (widthDp, heightDp) from GridGeometryCalculator.
 * NEVER overrides explicit user Data toggles; only caps visual density to prevent clipping.
 */
data class TileSizeClass(
    val widthDp: Float,
    val heightDp: Float,
    val widthTier: TileWidthTier,
    val heightTier: TileHeightTier,
) {
    val isCompactHeight: Boolean get() = heightTier == TileHeightTier.COMPACT
    val isTallHeight: Boolean get() = heightTier == TileHeightTier.TALL
    val isNarrowWidth: Boolean get() = widthTier == TileWidthTier.NARROW
    val isWideWidth: Boolean get() = widthTier == TileWidthTier.WIDE

    fun metrics(paddingDp: Float = 10f, hasBorder: Boolean = true): TileMetrics {
        val rim = if (hasBorder) 2f else 0f
        val innerW = (widthDp - paddingDp * 2f - rim).coerceAtLeast(32f)
        val innerH = (heightDp - paddingDp * 2f - rim).coerceAtLeast(24f)
        val wScale = (innerW / 160f).coerceIn(0.68f, 1.85f)
        val hScale = (innerH / 92f).coerceIn(0.68f, 1.85f)
        val blended = (minOf(wScale, hScale) * 0.65f + ((wScale + hScale) * 0.5f) * 0.35f)
            .coerceIn(0.72f, 1.65f)
        return TileMetrics(
            slotWidthDp = widthDp,
            slotHeightDp = heightDp,
            innerWidthDp = innerW,
            innerHeightDp = innerH,
            scaleFactor = blended,
            widthScale = wScale,
            heightScale = hScale,
        )
    }

    companion object {
        const val COMPACT_HEIGHT_MAX_DP = 72f
        const val STANDARD_HEIGHT_MAX_DP = 128f
        const val NARROW_WIDTH_MAX_DP = 150f
        const val MEDIUM_WIDTH_MAX_DP = 260f

        fun fromDimensions(widthDp: Float, heightDp: Float): TileSizeClass {
            val safeW = widthDp.coerceAtLeast(40f)
            val safeH = heightDp.coerceAtLeast(36f)
            val hTier = when {
                safeH < COMPACT_HEIGHT_MAX_DP -> TileHeightTier.COMPACT
                safeH <= STANDARD_HEIGHT_MAX_DP -> TileHeightTier.STANDARD
                else -> TileHeightTier.TALL
            }
            val wTier = when {
                safeW < NARROW_WIDTH_MAX_DP -> TileWidthTier.NARROW
                safeW <= MEDIUM_WIDTH_MAX_DP -> TileWidthTier.MEDIUM
                else -> TileWidthTier.WIDE
            }
            return TileSizeClass(
                widthDp = safeW,
                heightDp = safeH,
                widthTier = wTier,
                heightTier = hTier,
            )
        }

        val DEFAULT = fromDimensions(widthDp = 220f, heightDp = 100f)
    }
}

/**
 * Continuous responsive measurements derived from a tile's slot dimensions so Glance
 * tiles scale typography, gauges, list rows, and dock icon counts smoothly without clipping.
 */
data class TileMetrics(
    val slotWidthDp: Float,
    val slotHeightDp: Float,
    val innerWidthDp: Float,
    val innerHeightDp: Float,
    val scaleFactor: Float,
    val widthScale: Float = scaleFactor,
    val heightScale: Float = scaleFactor,
) {
    val isUltraCompactHeight: Boolean get() = innerHeightDp < 54f
    val isCompactHeight: Boolean get() = innerHeightDp < 78f
    val isTallHeight: Boolean get() = innerHeightDp >= 120f
    val isWideCard: Boolean get() = innerWidthDp >= 225f
    val isSquareOrTall: Boolean get() = innerHeightDp >= 104f && innerWidthDp < 225f

    fun scaledSp(baseSp: Float, minSp: Float, maxSp: Float, textScaleMultiplier: Float = 1f): Float {
        return (baseSp * scaleFactor).coerceIn(minSp, maxSp) * textScaleMultiplier
    }

    fun scaledDp(baseDp: Float, minDp: Float, maxDp: Float): Float {
        return (baseDp * scaleFactor).coerceIn(minDp, maxDp)
    }

    fun maxListRows(rowHeightDp: Float, headerReserveDp: Float = 0f, maxCap: Int = 8): Int {
        val avail = (innerHeightDp - headerReserveDp).coerceAtLeast(0f)
        if (avail < rowHeightDp * 0.85f) return 1
        return (avail / rowHeightDp).toInt().coerceIn(1, maxCap)
    }

    fun fitGaugeSizeDp(count: Int, gapDp: Float = 6f, minDp: Float = 32f, maxDp: Float = 84f): Float {
        val safeCount = count.coerceAtLeast(1)
        val byWidth = (innerWidthDp - (safeCount - 1) * gapDp) / safeCount
        val byHeight = innerHeightDp - 4f
        return minOf(byWidth, byHeight).coerceIn(minDp, maxDp)
    }

    fun fitDockIconCount(searchPillWidthDp: Float = 108f, iconSlotDp: Float = 44f, maxSlots: Int = 4): Int {
        val remaining = (innerWidthDp - searchPillWidthDp - 8f).coerceAtLeast(0f)
        return (remaining / iconSlotDp).toInt().coerceIn(0, maxSlots)
    }

    fun fitDockTileSizeDp(
        slotCount: Int,
        showLabels: Boolean,
        reserveRightPillDp: Float = 0f,
        gapDp: Float = 8f,
    ): Float {
        val safeCount = slotCount.coerceAtLeast(1)
        val availW = (innerWidthDp - reserveRightPillDp - gapDp * (safeCount - 1)).coerceAtLeast(36f)
        val byWidth = availW / safeCount.toFloat()
        val labelReserve = if (showLabels) 16f else 4f
        val byHeight = (innerHeightDp - labelReserve - 6f).coerceAtLeast(36f)
        return minOf(byWidth, byHeight).coerceIn(40f, 68f)
    }

    fun fitForecastDays(maxAvailable: Int): Int {
        val byWidth = (innerWidthDp / 48f).toInt().coerceIn(3, 5)
        return byWidth.coerceAtMost(maxAvailable.coerceAtLeast(0))
    }

    fun computeAutoDockGrid(
        showLabels: Boolean,
        columnsOverride: Int? = null,
    ): AutoDockGrid {
        val pillWidthDp = scaledDp(58f, 48f, 70f)
        val shelfPadH = 14f
        val shelfPadV = if (isUltraCompactHeight) 8f else 14f
        val availW = (innerWidthDp - pillWidthDp - 6f - shelfPadH).coerceAtLeast(36f)
        val availH = (innerHeightDp - shelfPadV).coerceAtLeast(32f)
        val labelH = if (showLabels && innerHeightDp >= 88f) 15f else 0f
        val gap = 6f

        val cols = columnsOverride?.coerceIn(2, 6)
            ?: ((availW + gap) / (34f + gap)).toInt().coerceIn(1, 6)
        val cellW = (availW - gap * (cols - 1)) / cols.toFloat()
        val targetTile = cellW.coerceIn(32f, 52f)
        val maxRows = ((availH + gap) / (targetTile + labelH + gap)).toInt().coerceIn(1, 6)
        val cellH = (availH - gap * (maxRows - 1)) / maxRows.toFloat() - labelH
        val tileSize = minOf(cellW, cellH).coerceIn(32f, 52f)
        return AutoDockGrid(
            cols = cols,
            rows = maxRows,
            tileSizeDp = tileSize,
            pillWidthDp = pillWidthDp,
        )
    }

    fun computeAutoNotificationGrid(
        columnsOverride: Int? = null,
    ): AutoNotificationGrid {
        val gap = 6f
        val availW = innerWidthDp.coerceAtLeast(36f)
        val availH = innerHeightDp.coerceAtLeast(32f)

        val cols = columnsOverride?.coerceIn(2, 6)
            ?: ((availW + gap) / (38f + gap)).toInt().coerceIn(1, 6)
        val cellW = (availW - gap * (cols - 1)) / cols.toFloat()
        val targetTile = cellW.coerceIn(32f, 52f)
        val maxRows = ((availH + gap) / (targetTile + gap)).toInt().coerceIn(1, 6)
        val cellH = (availH - gap * (maxRows - 1)) / maxRows.toFloat()
        val tileSize = minOf(cellW, cellH).coerceIn(32f, 52f)
        val iconSize = (tileSize * 0.72f).coerceIn(22f, 38f)
        val badgeTextSp = (tileSize * 0.22f).coerceIn(8.5f, 11.5f)
        return AutoNotificationGrid(
            cols = cols,
            rows = maxRows,
            slotSizeDp = tileSize,
            iconSizeDp = iconSize,
            badgeTextSp = badgeTextSp,
        )
    }
}

data class AutoDockGrid(
    val cols: Int,
    val rows: Int,
    val tileSizeDp: Float,
    val pillWidthDp: Float,
) {
    val capacity: Int get() = cols * rows
}

data class AutoNotificationGrid(
    val cols: Int,
    val rows: Int,
    val slotSizeDp: Float,
    val iconSizeDp: Float,
    val badgeTextSp: Float,
) {
    val capacity: Int get() = cols * rows
}
