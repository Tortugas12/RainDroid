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
