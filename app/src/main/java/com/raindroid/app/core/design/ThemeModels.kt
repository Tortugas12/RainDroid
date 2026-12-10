package com.raindroid.app.core.design

import kotlinx.serialization.Serializable
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

@Serializable
enum class SurfaceStyle(val displayName: String) {
    FRAMELESS("Frameless"),
    FROSTED_GLASS("Frosted Glass"),
    SOLID_CARD("Solid Card"),
    @Deprecated("Normalized to Glance-native equivalents")
    GRADIENT("Gradient"),
    @Deprecated("Normalized to Glance-native equivalents")
    IMAGE_BACKDROP("Image Backdrop");

    fun normalizedForGlance(): SurfaceStyle = when (this) {
        FRAMELESS, FROSTED_GLASS, SOLID_CARD -> this
        GRADIENT, IMAGE_BACKDROP -> SOLID_CARD
    }

    companion object {
        val glanceSupported: List<SurfaceStyle> = listOf(FRAMELESS, FROSTED_GLASS, SOLID_CARD)
    }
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
    @Deprecated("Normalized to Glance-native equivalents")
    CONDENSED("Condensed");

    fun normalizedForGlance(): FontFamilyChoice = when (this) {
        SANS, MONO, SERIF -> this
        CONDENSED -> SANS
    }

    companion object {
        val glanceSupported: List<FontFamilyChoice> = listOf(SANS, MONO, SERIF)
    }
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
    ONE_UI_GLASS("One UI Glass"),
    EDITORIAL_MINIMAL("Editorial Minimal"),
    CYBER_TELEMETRY("Cyber Telemetry"),
    STUDIO_PAPER("Studio Paper"),
    ALBUM_ADAPTIVE("Album Adaptive"),
    WALLPAPER_CHAMELEON("Wallpaper Chameleon"),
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
    val defaultCardSurfaceStyle: SurfaceStyle? = null,
    val defaultShowHeader: Boolean = false,
    val defaultShowIcons: Boolean = true,
    val defaultDensity: DensityChoice = DensityChoice.STANDARD,
    val baseSkinPackId: String? = null,
) {
    fun clamped(): ThemeTokens = copy(
        surfaceAlpha = surfaceAlpha.coerceIn(0f, 1f),
        borderWidthDp = if (borderWidthDp > 0f) 1f else 0f,
        cornerRadiusDp = cornerRadiusDp.coerceIn(0, 36),
        backdropScrimAlpha = backdropScrimAlpha.coerceIn(0f, 0.9f),
        letterSpacingSp = 0f,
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
    val showHeader: Boolean = false,
    val showIcons: Boolean = true,
    val customTitle: String? = null,
    val fontFamily: FontFamilyChoice? = null,
    val textScale: TextScaleChoice? = null,
    val letterSpacingSp: Float? = null,
    val horizontalAlignment: HorizontalAlignChoice = HorizontalAlignChoice.START,
    val meterStyle: MeterStyle? = null,
    val density: DensityChoice = DensityChoice.STANDARD,
    val showHeaderOverride: Boolean? = null,
    val showIconsOverride: Boolean? = null,
    val densityOverride: DensityChoice? = null,
) {
    fun effectiveSurfaceStyle(fallback: SurfaceStyle): SurfaceStyle =
        (surfaceStyle ?: fallback).normalizedForGlance()

    fun effectiveSurfaceStyle(tokens: ThemeTokens, containerStyle: SurfaceStyle): SurfaceStyle =
        (surfaceStyle ?: tokens.defaultCardSurfaceStyle ?: containerStyle).normalizedForGlance()

    fun effectiveBackgroundHex(tokens: ThemeTokens): String = backgroundHex ?: tokens.surfaceHex
    fun effectiveGradientEndHex(tokens: ThemeTokens): String = gradientEndHex ?: tokens.gradientEndHex
    fun effectiveAlpha(tokens: ThemeTokens, containerStyle: SurfaceStyle): Float {
        val style = effectiveSurfaceStyle(tokens, containerStyle)
        if (style == SurfaceStyle.FRAMELESS) return 0f
        return (backgroundAlpha ?: tokens.surfaceAlpha).coerceIn(0f, 1f)
    }
    fun effectiveBorderWidthDp(tokens: ThemeTokens, containerStyle: SurfaceStyle): Float {
        val style = effectiveSurfaceStyle(tokens, containerStyle)
        if (style == SurfaceStyle.FRAMELESS) return 0f
        return if ((borderWidthDp ?: tokens.borderWidthDp) > 0f) 1f else 0f
    }
    fun effectiveBorderHex(tokens: ThemeTokens): String = borderHex ?: tokens.borderHex
    fun effectiveCornerRadiusDp(tokens: ThemeTokens): Int = (cornerRadiusDp ?: tokens.cornerRadiusDp).coerceIn(0, 36)
    fun effectiveFontFamily(tokens: ThemeTokens): FontFamilyChoice =
        (fontFamily ?: tokens.fontFamily).normalizedForGlance()
    fun effectiveTextScale(tokens: ThemeTokens): TextScaleChoice = textScale ?: tokens.textScale
    fun effectiveLetterSpacingSp(tokens: ThemeTokens): Float = 0f
    fun effectiveMeterStyle(tokens: ThemeTokens): MeterStyle = meterStyle ?: tokens.meterStyle
    fun effectiveShowHeader(tokens: ThemeTokens): Boolean =
        showHeaderOverride ?: if (showHeader) true else tokens.defaultShowHeader
    fun effectiveShowIcons(tokens: ThemeTokens): Boolean =
        showIconsOverride ?: if (!showIcons) false else tokens.defaultShowIcons
    fun effectiveDensity(tokens: ThemeTokens): DensityChoice =
        densityOverride ?: if (density != DensityChoice.STANDARD) density else tokens.defaultDensity

    fun hasVisualOverrides(): Boolean =
        surfaceStyle != null ||
            backgroundHex != null ||
            gradientEndHex != null ||
            backgroundAlpha != null ||
            borderHex != null ||
            borderWidthDp != null ||
            cornerRadiusDp != null ||
            fontFamily != null ||
            showIconsOverride != null ||
            densityOverride != null ||
            !showIcons ||
            density != DensityChoice.STANDARD

    fun clearedVisualOverrides(): CardStyleOverride? {
        val keepLayoutPrefs =
            customTitle != null ||
                showHeaderOverride != null ||
                showHeader ||
                textScale != null ||
                meterStyle != null ||
                horizontalAlignment != HorizontalAlignChoice.START
        return if (keepLayoutPrefs) {
            CardStyleOverride(
                customTitle = customTitle,
                showHeaderOverride = showHeaderOverride,
                showHeader = showHeader,
                textScale = textScale,
                meterStyle = meterStyle,
                horizontalAlignment = horizontalAlignment,
            )
        } else {
            null
        }
    }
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

/**
 * Complete WCAG-audited Material 3 palette resolved from [ThemeTokens].
 * Used by [RainDroidTheme] and verified deterministically by ThemeContrastAuditTest.
 */
data class AuditedThemePalette(
    val isDark: Boolean,
    val primaryArgb: Int,
    val onPrimaryArgb: Int,
    val primaryContainerArgb: Int,
    val onPrimaryContainerArgb: Int,
    val secondaryArgb: Int,
    val onSecondaryArgb: Int,
    val secondaryContainerArgb: Int,
    val onSecondaryContainerArgb: Int,
    val backgroundArgb: Int,
    val onBackgroundArgb: Int,
    val surfaceArgb: Int,
    val onSurfaceArgb: Int,
    val surfaceVariantArgb: Int,
    val onSurfaceVariantArgb: Int,
    val outlineArgb: Int,
    val outlineVariantArgb: Int,
    val surfaceContainerLowestArgb: Int,
    val surfaceContainerLowArgb: Int,
    val surfaceContainerArgb: Int,
    val surfaceContainerHighArgb: Int,
    val surfaceContainerHighestArgb: Int,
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

    fun isValidHex(hex: String): Boolean {
        val cleaned = hex.trim().removePrefix("#")
        return (cleaned.length == 6 || cleaned.length == 8) && cleaned.toLongOrNull(16) != null
    }

    fun withAlpha(argb: Int, alphaFraction: Float): Int {
        val a = (alphaFraction.coerceIn(0f, 1f) * 255f).toInt() and 0xFF
        return (a shl 24) or (argb and 0x00FFFFFF)
    }

    fun toHexRgb(argb: Int): String {
        return String.format("#%06X", argb and 0x00FFFFFF)
    }

    fun blendArgb(baseArgb: Int, overlayArgb: Int, ratio: Float): Int {
        val t = ratio.coerceIn(0f, 1f)
        val r1 = (baseArgb ushr 16) and 0xFF
        val g1 = (baseArgb ushr 8) and 0xFF
        val b1 = baseArgb and 0xFF
        val r2 = (overlayArgb ushr 16) and 0xFF
        val g2 = (overlayArgb ushr 8) and 0xFF
        val b2 = overlayArgb and 0xFF
        val r = (r1 + (r2 - r1) * t).roundToInt().coerceIn(0, 255)
        val g = (g1 + (g2 - g1) * t).roundToInt().coerceIn(0, 255)
        val b = (b1 + (b2 - b1) * t).roundToInt().coerceIn(0, 255)
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }

    fun argbToHsl(argb: Int): Triple<Float, Float, Float> {
        val r = ((argb ushr 16) and 0xFF) / 255f
        val g = ((argb ushr 8) and 0xFF) / 255f
        val b = (argb and 0xFF) / 255f
        val maxC = max(r, max(g, b))
        val minC = min(r, min(g, b))
        val delta = maxC - minC
        val l = (maxC + minC) / 2f
        val s = if (delta == 0f) 0f else delta / (1f - abs(2f * l - 1f))
        val h = when {
            delta == 0f -> 0f
            maxC == r -> 60f * (((g - b) / delta) % 6f)
            maxC == g -> 60f * (((b - r) / delta) + 2f)
            else -> 60f * (((r - g) / delta) + 4f)
        }.let { if (it < 0f) it + 360f else it }
        return Triple(h, s.coerceIn(0f, 1f), l.coerceIn(0f, 1f))
    }

    fun hslToArgb(hue: Float, saturation: Float, lightness: Float): Int {
        val h = ((hue % 360f) + 360f) % 360f
        val s = saturation.coerceIn(0f, 1f)
        val l = lightness.coerceIn(0f, 1f)
        val c = (1f - abs(2f * l - 1f)) * s
        val x = c * (1f - abs((h / 60f) % 2f - 1f))
        val m = l - c / 2f
        val (r1, g1, b1) = when {
            h < 60f -> Triple(c, x, 0f)
            h < 120f -> Triple(x, c, 0f)
            h < 180f -> Triple(0f, c, x)
            h < 240f -> Triple(0f, x, c)
            h < 300f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        val r = ((r1 + m) * 255f).roundToInt().coerceIn(0, 255)
        val g = ((g1 + m) * 255f).roundToInt().coerceIn(0, 255)
        val b = ((b1 + m) * 255f).roundToInt().coerceIn(0, 255)
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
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
        val softBest = if (contrastRatio(lightInk, surfaceArgb) >= contrastRatio(darkInk, surfaceArgb)) {
            lightInk
        } else {
            darkInk
        }
        if (contrastRatio(softBest, surfaceArgb) >= minContrast) {
            return softBest
        }
        val pureWhite = 0xFFFFFFFF.toInt()
        val pureBlack = 0xFF000000.toInt()
        return if (contrastRatio(pureWhite, surfaceArgb) >= contrastRatio(pureBlack, surfaceArgb)) {
            pureWhite
        } else {
            pureBlack
        }
    }

    fun ensureReadableMutedText(preferredMutedArgb: Int, surfaceArgb: Int, minContrast: Double = 3.5): Int {
        if (contrastRatio(preferredMutedArgb, surfaceArgb) >= minContrast) {
            return preferredMutedArgb
        }
        val lightMuted = 0xFFCBD5E1.toInt()
        val darkMuted = 0xFF475569.toInt()
        val candidate = if (contrastRatio(lightMuted, surfaceArgb) >= contrastRatio(darkMuted, surfaceArgb)) {
            lightMuted
        } else {
            darkMuted
        }
        return if (contrastRatio(candidate, surfaceArgb) >= minContrast) {
            candidate
        } else {
            ensureReadableText(candidate, surfaceArgb, minContrast)
        }
    }

    /**
     * Resolves a full WCAG-audited Material 3 palette with container elevation tones and guaranteed
     * contrast on every foreground/background pair.
     */
    fun auditThemePalette(tokens: ThemeTokens): AuditedThemePalette {
        val clamped = tokens.clamped()
        val bgArgb = parseHex(clamped.backgroundHex, 0xFF0D1117.toInt())
        val surfArgb = parseHex(clamped.surfaceHex, 0xFF161B22.toInt())
        val accentArgb = parseHex(clamped.accentHex, 0xFF6366F1.toInt())
        val secondaryArgb = parseHex(clamped.secondaryAccentHex, 0xFF38BDF8.toInt())
        val rawOnSurface = parseHex(clamped.onSurfaceHex, 0xFFF8FAFC.toInt())
        val rawMuted = parseHex(clamped.mutedTextHex, 0xFF94A3B8.toInt())
        val borderArgb = parseHex(clamped.borderHex, 0xFF303B4E.toInt())

        val effectiveDark = clamped.isDark || relativeLuminance(surfArgb) < 0.25

        val onBackground = ensureReadableText(rawOnSurface, bgArgb, minContrast = 4.5)
        val onSurface = ensureReadableText(rawOnSurface, surfArgb, minContrast = 4.5)
        val onSurfaceVariant = ensureReadableMutedText(rawMuted, surfArgb, minContrast = 3.5)

        val onPrimary = ensureReadableText(0xFFFFFFFF.toInt(), accentArgb, minContrast = 4.5)
        val onSecondary = ensureReadableText(0xFF0F172A.toInt(), secondaryArgb, minContrast = 4.5)

        val primaryContainer = if (effectiveDark) {
            blendArgb(surfArgb, accentArgb, 0.28f)
        } else {
            blendArgb(0xFFFFFFFF.toInt(), accentArgb, 0.16f)
        }
        val onPrimaryContainer = ensureReadableText(onSurface, primaryContainer, minContrast = 4.5)

        val secondaryContainer = if (effectiveDark) {
            blendArgb(surfArgb, secondaryArgb, 0.26f)
        } else {
            blendArgb(0xFFFFFFFF.toInt(), secondaryArgb, 0.16f)
        }
        val onSecondaryContainer = ensureReadableText(onSurface, secondaryContainer, minContrast = 4.5)

        val liftTarget = if (effectiveDark) 0xFFFFFFFF.toInt() else 0xFF0F172A.toInt()
        val surfaceContainerLowest = if (effectiveDark) blendArgb(bgArgb, 0xFF000000.toInt(), 0.20f) else 0xFFFFFFFF.toInt()
        val surfaceContainerLow = if (effectiveDark) blendArgb(bgArgb, surfArgb, 0.55f) else blendArgb(surfArgb, bgArgb, 0.30f)
        val surfaceContainer = surfArgb
        val surfaceContainerHigh = blendArgb(surfArgb, liftTarget, if (effectiveDark) 0.06f else 0.04f)
        val surfaceContainerHighest = blendArgb(surfArgb, liftTarget, if (effectiveDark) 0.11f else 0.08f)
        val surfaceVariant = surfaceContainerHigh

        return AuditedThemePalette(
            isDark = effectiveDark,
            primaryArgb = accentArgb,
            onPrimaryArgb = onPrimary,
            primaryContainerArgb = primaryContainer,
            onPrimaryContainerArgb = onPrimaryContainer,
            secondaryArgb = secondaryArgb,
            onSecondaryArgb = onSecondary,
            secondaryContainerArgb = secondaryContainer,
            onSecondaryContainerArgb = onSecondaryContainer,
            backgroundArgb = bgArgb,
            onBackgroundArgb = onBackground,
            surfaceArgb = surfArgb,
            onSurfaceArgb = onSurface,
            surfaceVariantArgb = surfaceVariant,
            onSurfaceVariantArgb = onSurfaceVariant,
            outlineArgb = borderArgb,
            outlineVariantArgb = withAlpha(borderArgb, 0.58f),
            surfaceContainerLowestArgb = surfaceContainerLowest,
            surfaceContainerLowArgb = surfaceContainerLow,
            surfaceContainerArgb = surfaceContainer,
            surfaceContainerHighArgb = surfaceContainerHigh,
            surfaceContainerHighestArgb = surfaceContainerHighest,
        )
    }

    /**
     * Auto-fixes text contrast on custom [ThemeTokens] so primary ink >= 4.5:1 and muted ink >= 3.5:1.
     */
    fun autoFixTextContrast(tokens: ThemeTokens): ThemeTokens {
        val surfArgb = parseHex(tokens.surfaceHex, 0xFF161B22.toInt())
        val fixedOnSurface = ensureReadableText(parseHex(tokens.onSurfaceHex), surfArgb, minContrast = 4.5)
        val fixedMuted = ensureReadableMutedText(parseHex(tokens.mutedTextHex), surfArgb, minContrast = 3.5)
        return tokens.copy(
            onSurfaceHex = toHexRgb(fixedOnSurface),
            mutedTextHex = toHexRgb(fixedMuted),
            isDark = relativeLuminance(surfArgb) < 0.35,
        )
    }

    fun resolveCardAppearance(
        tokens: ThemeTokens,
        containerStyle: SurfaceStyle,
        override: CardStyleOverride?,
    ): ResolvedCardAppearance {
        val eff = override ?: CardStyleOverride()
        val style = eff.effectiveSurfaceStyle(tokens, containerStyle)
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
            ensureReadableText(rawOnSurface, bgBase, minContrast = 4.5)
        }
        val rawMuted = parseHex(tokens.mutedTextHex, 0xFF94A3B8.toInt())
        val muted = if (style == SurfaceStyle.FRAMELESS) {
            rawMuted
        } else {
            ensureReadableMutedText(rawMuted, bgBase, minContrast = 3.5)
        }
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
            letterSpacingSp = 0f,
            horizontalAlignment = eff.horizontalAlignment,
            meterStyle = eff.effectiveMeterStyle(tokens),
            density = eff.effectiveDensity(tokens),
            showHeader = eff.effectiveShowHeader(tokens),
            showIcons = eff.effectiveShowIcons(tokens),
            customTitle = eff.customTitle,
        )
    }
}
