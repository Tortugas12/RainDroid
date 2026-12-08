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
        val scale = minOf(innerW / 160f, innerH / 96f).coerceIn(0.72f, 1.32f)
        return TileMetrics(
            slotWidthDp = widthDp,
            slotHeightDp = heightDp,
            innerWidthDp = innerW,
            innerHeightDp = innerH,
            scaleFactor = scale,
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
) {
    val isUltraCompactHeight: Boolean get() = innerHeightDp < 54f
    val isCompactHeight: Boolean get() = innerHeightDp < 78f
    val isTallHeight: Boolean get() = innerHeightDp >= 120f
    val isWideCard: Boolean get() = innerWidthDp >= 225f
    val isSquareOrTall: Boolean get() = innerHeightDp >= 104f && innerWidthDp < 225f

    fun maxListRows(rowHeightDp: Float, headerReserveDp: Float = 0f, maxCap: Int = 6): Int {
        val avail = (innerHeightDp - headerReserveDp).coerceAtLeast(0f)
        if (avail < rowHeightDp * 0.85f) return 1
        return (avail / rowHeightDp).toInt().coerceIn(1, maxCap)
    }

    fun fitGaugeSizeDp(count: Int, gapDp: Float = 6f, minDp: Float = 32f, maxDp: Float = 62f): Float {
        val safeCount = count.coerceAtLeast(1)
        val byWidth = (innerWidthDp - (safeCount - 1) * gapDp) / safeCount
        val byHeight = innerHeightDp - 4f
        return minOf(byWidth, byHeight).coerceIn(minDp, maxDp)
    }

    fun fitDockIconCount(searchPillWidthDp: Float = 108f, iconSlotDp: Float = 44f, maxSlots: Int = 4): Int {
        val remaining = (innerWidthDp - searchPillWidthDp - 8f).coerceAtLeast(0f)
        return (remaining / iconSlotDp).toInt().coerceIn(0, maxSlots)
    }
}
