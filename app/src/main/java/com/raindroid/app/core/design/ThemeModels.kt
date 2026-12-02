package com.raindroid.app.core.design

import kotlinx.serialization.Serializable
import kotlin.math.pow

@Serializable
enum class SurfaceStyle(val displayName: String) {
    FRAMELESS("Frameless"),
    FROSTED_GLASS("Frosted Glass"),
    SOLID_CARD("Solid Card"),
    GRADIENT("Gradient"),
    IMAGE_BACKDROP("Image Backdrop"),
}

@Serializable
enum class MeterStyle(val displayName: String) {
    LINEAR_BAR("Linear Bar"),
    CIRCULAR_GAUGE("Circular Gauge"),
    SEGMENTED_PILL("Segmented Pill"),
    TEXT_ONLY("Text Only"),
}

@Serializable
enum class FontFamilyChoice(val displayName: String) {
    SANS("Sans Serif"),
    MONO("Monospace"),
    SERIF("Editorial Serif"),
    CONDENSED("Condensed"),
}

@Serializable
enum class TextScaleChoice(val displayName: String, val multiplier: Float) {
    COMPACT("Compact", 0.85f),
    NORMAL("Normal", 1.0f),
    LARGE("Large", 1.18f),
    DISPLAY("Display", 1.4f),
}

@Serializable
enum class HorizontalAlignChoice(val displayName: String) {
    START("Left"),
    CENTER("Center"),
    END("Right"),
}

@Serializable
enum class DensityChoice(val displayName: String, val paddingDp: Int, val itemSpacingDp: Int) {
    COMPACT("Compact", 6, 4),
    STANDARD("Standard", 10, 8),
    COMFORTABLE("Comfortable", 14, 12),
}

@Serializable
enum class ThemePresetId(val displayName: String) {
    FOLLOW_SYSTEM("Follow System"),
    OBSIDIAN_HUD("Obsidian HUD"),
    FROSTED_GLASS("Frosted Glass"),
    EDITORIAL_MINIMAL("Editorial Minimal"),
    CYBER_TELEMETRY("Cyber Telemetry"),
    STUDIO_PAPER("Studio Paper"),
    ALBUM_ADAPTIVE("Album Adaptive"),
    CUSTOM("Custom"),
}

@Serializable
data class ThemeTokens(
    val presetId: ThemePresetId = ThemePresetId.FOLLOW_SYSTEM,
    val backgroundHex: String = "#0D1117",
    val gradientEndHex: String = "#161B22",
    val surfaceHex: String = "#161B22",
    val surfaceAlpha: Float = 0.86f,
    val accentHex: String = "#6366F1",
    val secondaryAccentHex: String = "#38BDF8",
    val onSurfaceHex: String = "#F8FAFC",
    val mutedTextHex: String = "#94A3B8",
    val borderHex: String = "#303B4E",
    val borderWidthDp: Float = 1f,
    val cornerRadiusDp: Int = 18,
    val backdropImageUri: String? = null,
    val backdropScrimHex: String = "#000000",
    val backdropScrimAlpha: Float = 0.45f,
    val fontFamily: FontFamilyChoice = FontFamilyChoice.SANS,
    val textScale: TextScaleChoice = TextScaleChoice.NORMAL,
    val letterSpacingSp: Float = 0f,
    val meterStyle: MeterStyle = MeterStyle.LINEAR_BAR,
    val isDark: Boolean = true,
) {
    fun clamped(): ThemeTokens = copy(
        surfaceAlpha = surfaceAlpha.coerceIn(0f, 1f),
        borderWidthDp = borderWidthDp.coerceIn(0f, 4f),
        cornerRadiusDp = cornerRadiusDp.coerceIn(0, 36),
        backdropScrimAlpha = backdropScrimAlpha.coerceIn(0f, 0.9f),
        letterSpacingSp = letterSpacingSp.coerceIn(-0.5f, 4f),
    )
}

@Serializable
data class CardStyleOverride(
    val surfaceStyle: SurfaceStyle? = null,
    val backgroundHex: String? = null,
    val gradientEndHex: String? = null,
    val backgroundAlpha: Float? = null,
    val borderHex: String? = null,
    val borderWidthDp: Float? = null,
    val cornerRadiusDp: Int? = null,
    val showHeader: Boolean = true,
    val showIcons: Boolean = true,
    val customTitle: String? = null,
    val fontFamily: FontFamilyChoice? = null,
    val textScale: TextScaleChoice? = null,
    val letterSpacingSp: Float? = null,
    val horizontalAlignment: HorizontalAlignChoice = HorizontalAlignChoice.START,
    val meterStyle: MeterStyle? = null,
    val density: DensityChoice = DensityChoice.STANDARD,
) {
    fun effectiveSurfaceStyle(fallback: SurfaceStyle): SurfaceStyle = surfaceStyle ?: fallback
    fun effectiveBackgroundHex(tokens: ThemeTokens): String = backgroundHex ?: tokens.surfaceHex
    fun effectiveGradientEndHex(tokens: ThemeTokens): String = gradientEndHex ?: tokens.gradientEndHex
    fun effectiveAlpha(tokens: ThemeTokens, containerStyle: SurfaceStyle): Float {
        val style = effectiveSurfaceStyle(containerStyle)
        if (style == SurfaceStyle.FRAMELESS) return 0f
        return (backgroundAlpha ?: tokens.surfaceAlpha).coerceIn(0f, 1f)
    }
    fun effectiveBorderWidthDp(tokens: ThemeTokens, containerStyle: SurfaceStyle): Float {
        val style = effectiveSurfaceStyle(containerStyle)
        if (style == SurfaceStyle.FRAMELESS) return 0f
        return (borderWidthDp ?: tokens.borderWidthDp).coerceIn(0f, 4f)
    }
    fun effectiveBorderHex(tokens: ThemeTokens): String = borderHex ?: tokens.borderHex
    fun effectiveCornerRadiusDp(tokens: ThemeTokens): Int = (cornerRadiusDp ?: tokens.cornerRadiusDp).coerceIn(0, 36)
    fun effectiveFontFamily(tokens: ThemeTokens): FontFamilyChoice = fontFamily ?: tokens.fontFamily
    fun effectiveTextScale(tokens: ThemeTokens): TextScaleChoice = textScale ?: tokens.textScale
    fun effectiveLetterSpacingSp(tokens: ThemeTokens): Float = (letterSpacingSp ?: tokens.letterSpacingSp).coerceIn(-0.5f, 4f)
    fun effectiveMeterStyle(tokens: ThemeTokens): MeterStyle = meterStyle ?: tokens.meterStyle
}

@Serializable
data class ResolvedCardAppearance(
    val surfaceStyle: SurfaceStyle,
    val backgroundArgb: Int,
    val gradientEndArgb: Int,
    val borderArgb: Int,
    val borderWidthDp: Float,
    val cornerRadiusDp: Int,
    val onSurfaceArgb: Int,
    val mutedTextArgb: Int,
    val accentArgb: Int,
    val fontFamily: FontFamilyChoice,
    val textScale: TextScaleChoice,
    val letterSpacingSp: Float,
    val horizontalAlignment: HorizontalAlignChoice,
    val meterStyle: MeterStyle,
    val density: DensityChoice,
    val showHeader: Boolean,
    val showIcons: Boolean,
    val customTitle: String?,
)

object ColorMath {
    fun parseHex(hex: String, fallbackArgb: Int = 0xFF0D1117.toInt()): Int {
        val cleaned = hex.trim().removePrefix("#")
        return when (cleaned.length) {
            6 -> cleaned.toLongOrNull(16)?.let { (0xFF000000L or it).toInt() } ?: fallbackArgb
            8 -> cleaned.toLongOrNull(16)?.toInt() ?: fallbackArgb
            else -> fallbackArgb
        }
    }

    fun withAlpha(argb: Int, alphaFraction: Float): Int {
        val a = (alphaFraction.coerceIn(0f, 1f) * 255f).toInt() and 0xFF
        return (a shl 24) or (argb and 0x00FFFFFF)
    }

    fun toHexRgb(argb: Int): String {
        return String.format("#%06X", argb and 0x00FFFFFF)
    }

    fun relativeLuminance(argb: Int): Double {
        fun channel(c: Int): Double {
            val s = c / 255.0
            return if (s <= 0.03928) s / 12.92 else ((s + 0.055) / 1.055).pow(2.4)
        }
        val r = channel((argb ushr 16) and 0xFF)
        val g = channel((argb ushr 8) and 0xFF)
        val b = channel(argb and 0xFF)
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    fun contrastRatio(foregroundArgb: Int, backgroundArgb: Int): Double {
        val l1 = relativeLuminance(foregroundArgb)
        val l2 = relativeLuminance(backgroundArgb)
        val lighter = maxOf(l1, l2)
        val darker = minOf(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }

    fun ensureReadableText(preferredTextArgb: Int, surfaceArgb: Int, minContrast: Double = 4.5): Int {
        if (contrastRatio(preferredTextArgb, surfaceArgb) >= minContrast) {
            return preferredTextArgb
        }
        val lightInk = 0xFFF8FAFC.toInt()
        val darkInk = 0xFF0F172A.toInt()
        return if (contrastRatio(lightInk, surfaceArgb) >= contrastRatio(darkInk, surfaceArgb)) {
            lightInk
        } else {
            darkInk
        }
    }

    fun resolveCardAppearance(
        tokens: ThemeTokens,
        containerStyle: SurfaceStyle,
        override: CardStyleOverride?,
    ): ResolvedCardAppearance {
        val eff = override ?: CardStyleOverride()
        val style = eff.effectiveSurfaceStyle(containerStyle)
        val alpha = eff.effectiveAlpha(tokens, containerStyle)
        val bgBase = parseHex(eff.effectiveBackgroundHex(tokens), 0xFF161B22.toInt())
        val bgArgb = withAlpha(bgBase, alpha)
        val gradEndBase = parseHex(eff.effectiveGradientEndHex(tokens), bgBase)
        val gradEndArgb = withAlpha(gradEndBase, alpha)
        val borderBase = parseHex(eff.effectiveBorderHex(tokens), 0xFF303B4E.toInt())
        val borderWidth = eff.effectiveBorderWidthDp(tokens, containerStyle)
        val borderArgb = if (borderWidth <= 0f) 0x00000000 else borderBase

        val rawOnSurface = parseHex(tokens.onSurfaceHex, 0xFFF8FAFC.toInt())
        val onSurface = if (style == SurfaceStyle.FRAMELESS) {
            rawOnSurface
        } else {
            ensureReadableText(rawOnSurface, bgBase)
        }
        val muted = parseHex(tokens.mutedTextHex, 0xFF94A3B8.toInt())
        val accent = parseHex(tokens.accentHex, 0xFF38BDF8.toInt())

        return ResolvedCardAppearance(
            surfaceStyle = style,
            backgroundArgb = bgArgb,
            gradientEndArgb = gradEndArgb,
            borderArgb = borderArgb,
            borderWidthDp = borderWidth,
            cornerRadiusDp = eff.effectiveCornerRadiusDp(tokens),
            onSurfaceArgb = onSurface,
            mutedTextArgb = muted,
            accentArgb = accent,
            fontFamily = eff.effectiveFontFamily(tokens),
            textScale = eff.effectiveTextScale(tokens),
            letterSpacingSp = eff.effectiveLetterSpacingSp(tokens),
            horizontalAlignment = eff.horizontalAlignment,
            meterStyle = eff.effectiveMeterStyle(tokens),
            density = eff.density,
            showHeader = eff.showHeader,
            showIcons = eff.showIcons,
            customTitle = eff.customTitle,
        )
    }
}
