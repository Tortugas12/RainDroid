package com.raindroid.app.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.core.graphics.get
import androidx.core.graphics.scale
import com.raindroid.app.core.design.ColorMath
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max

data class ExtractedArtworkColors(
    val dominantHex: String,
    val accentHex: String,
)

/**
 * Memory-capped album artwork cache (<= 192px) with disk persistence under filesDir/media_artwork_cache/
 * so the last-played cover art survives idle sessions and app restarts.
 */
class LiveMediaArtworkCache(
    private val context: Context? = null,
    private val maxDimensionPx: Int = 192,
) {
    @Volatile
    private var cachedKey: String? = null

    @Volatile
    private var cachedBitmap: Bitmap? = null

    @Volatile
    private var cachedColors: ExtractedArtworkColors? = null

    private val perSourceBitmaps = LinkedHashMap<String, Bitmap>()

    fun putArtwork(
        key: String,
        source: Bitmap?,
        sourcePackage: String = "",
        persistToDisk: Boolean = true,
    ): ExtractedArtworkColors? {
        if (source == null || source.isRecycled) return null
        if (key == cachedKey && cachedBitmap != null && cachedBitmap?.isRecycled == false) {
            return cachedColors
        }
        val downsampled = downsampleToSquareCap(source, maxDimensionPx)
        val colors = extractColors(downsampled)
        cachedKey = key
        cachedBitmap = downsampled
        cachedColors = colors
        if (sourcePackage.isNotBlank()) {
            perSourceBitmaps[sourcePackage] = downsampled
        }
        if (persistToDisk) {
            saveBitmapToDisk(downsampled, LAST_ART_FILENAME)
            if (sourcePackage.isNotBlank()) {
                saveBitmapToDisk(downsampled, sourceArtFileName(sourcePackage))
            }
        }
        return colors
    }

    fun restoreFromDisk(preferredSourcePackage: String? = null): Bitmap? {
        val dir = cacheDir() ?: return null
        val targetFile = if (!preferredSourcePackage.isNullOrBlank()) {
            val perSource = File(dir, sourceArtFileName(preferredSourcePackage))
            if (perSource.exists()) perSource else File(dir, LAST_ART_FILENAME)
        } else {
            File(dir, LAST_ART_FILENAME)
        }
        if (!targetFile.exists()) return null
        val decoded = runCatching {
            val opts = BitmapFactory.Options().apply {
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            BitmapFactory.decodeFile(targetFile.absolutePath, opts)
        }.getOrNull() ?: return null

        cachedBitmap = decoded
        cachedColors = extractColors(decoded)
        cachedKey = "disk_${targetFile.lastModified()}"
        if (!preferredSourcePackage.isNullOrBlank()) {
            perSourceBitmaps[preferredSourcePackage] = decoded
        }
        return decoded
    }

    fun switchCachedArtworkForSource(sourcePackage: String): Bitmap? {
        if (sourcePackage.isBlank()) return currentBitmap()
        perSourceBitmaps[sourcePackage]?.takeUnless { it.isRecycled }?.let { bmp ->
            cachedBitmap = bmp
            cachedColors = extractColors(bmp)
            cachedKey = "src_$sourcePackage"
            return bmp
        }
        return restoreFromDisk(sourcePackage)
    }

    fun currentBitmap(): Bitmap? = cachedBitmap?.takeUnless { it.isRecycled }

    fun currentColors(): ExtractedArtworkColors? = cachedColors

    fun clear() {
        cachedKey = null
        cachedBitmap = null
        cachedColors = null
        perSourceBitmaps.clear()
    }

    private fun cacheDir(): File? {
        val ctx = context ?: return null
        return File(ctx.filesDir, CACHE_DIR_NAME).apply { if (!exists()) mkdirs() }
    }

    private fun saveBitmapToDisk(bitmap: Bitmap, fileName: String) {
        val dir = cacheDir() ?: return
        runCatching {
            val file = File(dir, fileName)
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 90, out)
            }
        }
    }

    private fun sourceArtFileName(pkg: String): String {
        val safe = pkg.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return "art_$safe.png"
    }

    private fun downsampleToSquareCap(bitmap: Bitmap, capPx: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        val longest = max(w, h)
        if (longest <= capPx && bitmap.config == Bitmap.Config.RGB_565) {
            return bitmap
        }
        val scale = if (longest > capPx) capPx.toFloat() / longest.toFloat() else 1f
        val targetW = (w * scale).toInt().coerceAtLeast(1)
        val targetH = (h * scale).toInt().coerceAtLeast(1)
        val scaled = bitmap.scale(targetW, targetH)
        return runCatching {
            val stream = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, 82, stream)
            val bytes = stream.toByteArray()
            val opts = BitmapFactory.Options().apply {
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) ?: scaled
        }.getOrElse { scaled }
    }

    companion object {
        private const val CACHE_DIR_NAME = "media_artwork_cache"
        private const val LAST_ART_FILENAME = "last_art.png"

        fun extractColors(bitmap: Bitmap): ExtractedArtworkColors {
            val w = bitmap.width.coerceAtLeast(1)
            val h = bitmap.height.coerceAtLeast(1)
            val stepX = (w / 12).coerceAtLeast(1)
            val stepY = (h / 12).coerceAtLeast(1)

            var sumR = 0L
            var sumG = 0L
            var sumB = 0L
            var count = 0L

            var bestAccentArgb = 0xFF38BDF8.toInt()
            var bestChroma = -1

            var y = 0
            while (y < h) {
                var x = 0
                while (x < w) {
                    val px = bitmap[x, y]
                    val r = (px ushr 16) and 0xFF
                    val g = (px ushr 8) and 0xFF
                    val b = px and 0xFF
                    sumR += r
                    sumG += g
                    sumB += b
                    count++

                    val maxC = maxOf(r, g, b)
                    val minC = minOf(r, g, b)
                    val chroma = maxC - minC
                    val luma = (r * 299 + g * 587 + b * 114) / 1000
                    if (chroma > bestChroma && luma in 45..225) {
                        bestChroma = chroma
                        bestAccentArgb = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
                    }
                    x += stepX
                }
                y += stepY
            }

            val avgR = if (count > 0) (sumR / count).toInt() else 14
            val avgG = if (count > 0) (sumG / count).toInt() else 19
            val avgB = if (count > 0) (sumB / count).toInt() else 27
            val domR = (avgR * 0.45f).toInt().coerceIn(8, 190)
            val domG = (avgG * 0.45f).toInt().coerceIn(8, 190)
            val domB = (avgB * 0.45f).toInt().coerceIn(8, 190)
            val dominantArgb = (0xFF shl 24) or (domR shl 16) or (domG shl 8) or domB

            return ExtractedArtworkColors(
                dominantHex = ColorMath.toHexRgb(dominantArgb),
                accentHex = ColorMath.toHexRgb(bestAccentArgb),
            )
        }
    }
}
