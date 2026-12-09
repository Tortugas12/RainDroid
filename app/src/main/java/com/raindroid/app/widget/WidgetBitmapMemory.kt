package com.raindroid.app.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import com.raindroid.app.core.design.ColorMath
import com.raindroid.app.data.repo.DeviceTelemetrySnapshot
import java.time.LocalDateTime
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * Shared bitmaps hoisted ONCE inside provideGlance BEFORE provideContent so SizeMode.Exact
 * deduplicates bitmaps across portrait/landscape sizes and stays well below the Android 17
 * 6 * W * H RemoteViews bitmap memory cap.
 */
data class WidgetHoistedBitmaps(
    val albumArt: Bitmap? = null,
    val blurredAlbumBackdrop: Bitmap? = null,
    val batteryGauge: Bitmap? = null,
    val ramGauge: Bitmap? = null,
    val storageGauge: Bitmap? = null,
    val batteryDetailRing: Bitmap? = null,
    val analogClockDial: Bitmap? = null,
    val appIcons: Map<String, Bitmap> = emptyMap(),
    val shortcutIcons: Map<String, Bitmap> = emptyMap(),
)

object WidgetBitmapMemory {
    const val MAX_APP_ICON_PX = 96
    const val MAX_CIRCULAR_GAUGE_PX = 128
    const val MAX_ALBUM_ART_PX = 192

    /**
     * Pure adaptive column calculator for Smart Folder and tile grids that adapts dynamically to width.
     */
    fun calculateAdaptiveColumnCount(
        widthDp: Float,
        minCellWidthDp: Float = 64f,
        minColumns: Int = 2,
        maxColumns: Int = 6,
    ): Int {
        if (widthDp <= 0f || minCellWidthDp <= 0f) return minColumns
        return (widthDp / minCellWidthDp).toInt().coerceIn(minColumns, maxColumns)
    }

    fun downsampleBitmap(
        source: Bitmap,
        maxDimPx: Int,
        opaque: Boolean = false,
    ): Bitmap {
        val longest = max(source.width, source.height).coerceAtLeast(1)
        val scale = if (longest > maxDimPx) maxDimPx.toFloat() / longest.toFloat() else 1f
        val targetW = (source.width * scale).toInt().coerceAtLeast(1)
        val targetH = (source.height * scale).toInt().coerceAtLeast(1)
        val resized = if (targetW != source.width || targetH != source.height) {
            source.scale(targetW, targetH)
        } else {
            source
        }
        return if (opaque && resized.config != Bitmap.Config.RGB_565) {
            resized.copy(Bitmap.Config.RGB_565, false) ?: resized
        } else {
            resized
        }
    }

    /**
     * Creates a lightweight softened/tinted opaque backdrop bitmap (<= 192px, RGB_565) from album art.
     */
    fun renderSoftArtworkBackdrop(
        source: Bitmap?,
        scrimArgb: Int = 0xFF0B1018.toInt(),
    ): Bitmap? {
        if (source == null || source.isRecycled) return null
        return runCatching {
            val tiny = source.scale(24, 24)
            val soft = tiny.scale(MAX_ALBUM_ART_PX, MAX_ALBUM_ART_PX)
            val canvas = Canvas(soft)
            val baseRgb = scrimArgb and 0x00FFFFFF
            val gradient = LinearGradient(
                0f,
                0f,
                0f,
                soft.height.toFloat(),
                intArrayOf(
                    0x38000000 or baseRgb,
                    0x88000000.toInt() or baseRgb,
                    0xE0000000.toInt() or baseRgb,
                ),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP,
            )
            val scrimPaint = Paint().apply { shader = gradient }
            canvas.drawRect(0f, 0f, soft.width.toFloat(), soft.height.toFloat(), scrimPaint)
            soft.copy(Bitmap.Config.RGB_565, false) ?: soft
        }.getOrNull()
    }

    fun renderAppIconBitmap(
        context: Context,
        packageName: String,
        sizePx: Int = 72,
    ): Bitmap? {
        val capped = sizePx.coerceIn(24, MAX_APP_ICON_PX)
        return runCatching {
            val drawable: Drawable = context.packageManager.getApplicationIcon(packageName)
            val bmp = createBitmap(capped, capped)
            val canvas = Canvas(bmp)
            drawable.setBounds(0, 0, capped, capped)
            drawable.draw(canvas)
            bmp
        }.getOrNull()
    }

    fun renderCircularArcGaugeBitmap(
        percent: Int,
        label: String,
        accentArgb: Int,
        textArgb: Int,
        trackArgb: Int = ColorMath.withAlpha(textArgb, 0.18f),
        sizePx: Int = 112,
    ): Bitmap {
        val capped = sizePx.coerceIn(48, MAX_CIRCULAR_GAUGE_PX)
        val clampedPct = percent.coerceIn(0, 100)
        val bmp = createBitmap(capped, capped)
        val canvas = Canvas(bmp)

        val stroke = capped * 0.095f
        val pad = stroke * 0.85f
        val rect = RectF(pad, pad, capped - pad, capped - pad)

        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = stroke
            strokeCap = Paint.Cap.ROUND
            color = trackArgb
        }
        canvas.drawArc(rect, 135f, 270f, false, trackPaint)

        val progressPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = stroke
            strokeCap = Paint.Cap.ROUND
            color = accentArgb
        }
        val sweep = (clampedPct / 100f) * 270f
        if (sweep > 0.5f) {
            val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = stroke * 1.9f
                strokeCap = Paint.Cap.ROUND
                color = ColorMath.withAlpha(accentArgb, 0.24f)
            }
            canvas.drawArc(rect, 135f, sweep, false, glowPaint)
            canvas.drawArc(rect, 135f, sweep, false, progressPaint)
        }

        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textArgb
            textAlign = Paint.Align.CENTER
            textSize = capped * 0.25f
            isFakeBoldText = true
        }
        canvas.drawText("$clampedPct%", capped / 2f, capped * 0.54f, valuePaint)

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ColorMath.withAlpha(textArgb, 0.72f)
            textAlign = Paint.Align.CENTER
            textSize = capped * 0.145f
        }
        canvas.drawText(label.uppercase(), capped / 2f, capped * 0.77f, labelPaint)

        return bmp
    }

    /**
     * Renders a crisp minimalist Rainmeter-style analog clock dial to a Glance-safe Bitmap (<= 128px).
     */
    fun renderAnalogClockBitmap(
        now: LocalDateTime,
        accentArgb: Int,
        textArgb: Int,
        sizePx: Int = 124,
    ): Bitmap {
        val capped = sizePx.coerceIn(64, MAX_CIRCULAR_GAUGE_PX)
        val bmp = createBitmap(capped, capped)
        val canvas = Canvas(bmp)
        val cx = capped / 2f
        val cy = capped / 2f
        val radius = capped * 0.44f

        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = capped * 0.028f
            color = ColorMath.withAlpha(textArgb, 0.35f)
        }
        canvas.drawCircle(cx, cy, radius, ringPaint)

        val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }
        for (i in 0 until 12) {
            val angleRad = Math.toRadians((i * 30.0) - 90.0)
            val isMajor = i % 3 == 0
            tickPaint.strokeWidth = if (isMajor) capped * 0.032f else capped * 0.016f
            tickPaint.color = if (isMajor) accentArgb else ColorMath.withAlpha(textArgb, 0.45f)
            val inner = radius * if (isMajor) 0.78f else 0.86f
            val outer = radius * 0.96f
            canvas.drawLine(
                cx + (cos(angleRad) * inner).toFloat(),
                cy + (sin(angleRad) * inner).toFloat(),
                cx + (cos(angleRad) * outer).toFloat(),
                cy + (sin(angleRad) * outer).toFloat(),
                tickPaint,
            )
        }

        val hourAngle = Math.toRadians(((now.hour % 12) + now.minute / 60.0) * 30.0 - 90.0)
        val minuteAngle = Math.toRadians((now.minute * 6.0) - 90.0)

        val hourPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textArgb
            strokeWidth = capped * 0.052f
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawLine(
            cx,
            cy,
            cx + (cos(hourAngle) * radius * 0.50f).toFloat(),
            cy + (sin(hourAngle) * radius * 0.50f).toFloat(),
            hourPaint,
        )

        val minutePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentArgb
            strokeWidth = capped * 0.034f
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawLine(
            cx,
            cy,
            cx + (cos(minuteAngle) * radius * 0.72f).toFloat(),
            cy + (sin(minuteAngle) * radius * 0.72f).toFloat(),
            minutePaint,
        )

        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentArgb }
        canvas.drawCircle(cx, cy, capped * 0.045f, dotPaint)

        return bmp
    }

    fun hoistTelemetryGauges(
        telemetry: DeviceTelemetrySnapshot,
        accentArgb: Int,
        secondaryAccentArgb: Int,
        textArgb: Int,
    ): Triple<Bitmap, Bitmap, Bitmap> {
        val bat = renderCircularArcGaugeBitmap(
            percent = telemetry.batteryPercent,
            label = if (telemetry.isCharging) "CHG" else "BAT",
            accentArgb = accentArgb,
            textArgb = textArgb,
        )
        val ram = renderCircularArcGaugeBitmap(
            percent = telemetry.ramUsedPercent,
            label = "RAM",
            accentArgb = secondaryAccentArgb,
            textArgb = textArgb,
        )
        val disk = renderCircularArcGaugeBitmap(
            percent = telemetry.storageUsedPercent,
            label = "DSK",
            accentArgb = accentArgb,
            textArgb = textArgb,
        )
        return Triple(bat, ram, disk)
    }

    private val glassCardCache = android.util.LruCache<String, Bitmap>(24)

    /**
     * Renders a true hollow-stroke rounded-rect glass card bitmap (pure translucent fill +
     * crisp 1dp top-lit specular glass perimeter stroke, zero double-alpha interior washout).
     * Returns null safely on JVM unit tests where Android Bitmap/Canvas are stubbed.
     */
    fun renderGlassCardBitmap(
        widthDp: Float,
        heightDp: Float,
        cornerRadiusDp: Int,
        backgroundArgb: Int,
        borderArgb: Int,
        isFrostedGlass: Boolean,
    ): Bitmap? = runCatching {
        val safeW = widthDp.coerceIn(40f, 520f)
        val safeH = heightDp.coerceIn(32f, 520f)
        val longest = max(safeW, safeH)
        val scale = if (longest > 220f) 220f / longest else 1f
        val pxW = (safeW * scale).toInt().coerceAtLeast(24)
        val pxH = (safeH * scale).toInt().coerceAtLeast(24)
        val radiusPx = (cornerRadiusDp * scale).coerceIn(0f, minOf(pxW, pxH) / 2f)
        val strokePx = (1.15f * scale).coerceAtLeast(1f)

        val key = "${pxW}x${pxH}_r${radiusPx.toInt()}_bg${backgroundArgb}_bd${borderArgb}_fg$isFrostedGlass"
        glassCardCache.get(key)?.takeIf { !it.isRecycled }?.let { return@runCatching it }

        val bmp = createBitmap(pxW, pxH)
        val canvas = Canvas(bmp)
        val inset = strokePx * 0.5f
        val rect = RectF(inset, inset, pxW - inset, pxH - inset)

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = backgroundArgb
        }
        canvas.drawRoundRect(rect, radiusPx, radiusPx, fillPaint)

        val topRim = ColorMath.withAlpha(
            ColorMath.blendArgb(borderArgb, 0xFFFFFFFF.toInt(), if (isFrostedGlass) 0.45f else 0.18f),
            if (isFrostedGlass) 0.42f else 0.55f,
        )
        val bottomRim = ColorMath.withAlpha(
            ColorMath.blendArgb(borderArgb, 0xFFFFFFFF.toInt(), if (isFrostedGlass) 0.18f else 0.08f),
            if (isFrostedGlass) 0.18f else 0.32f,
        )
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = strokePx
            shader = LinearGradient(
                0f,
                0f,
                pxW.toFloat(),
                pxH.toFloat(),
                topRim,
                bottomRim,
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRoundRect(rect, radiusPx, radiusPx, strokePaint)
        glassCardCache.put(key, bmp)
        bmp
    }.getOrNull()

    fun loadShortcutIconBitmap(path: String?, sizePx: Int = 96): Bitmap? {
        if (path.isNullOrBlank()) return null
        return runCatching {
            val file = java.io.File(path)
            if (!file.exists()) return@runCatching null
            val raw = android.graphics.BitmapFactory.decodeFile(file.absolutePath) ?: return@runCatching null
            downsampleBitmap(raw, sizePx.coerceIn(24, MAX_APP_ICON_PX))
        }.getOrNull()
    }
}
