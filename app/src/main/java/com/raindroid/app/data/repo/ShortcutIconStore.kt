package com.raindroid.app.data.repo

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.core.graphics.scale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.util.UUID

object ShortcutIconStore {
    private const val DIR_NAME = "shortcut_icons"
    private const val ICON_SIZE_PX = 96
    private const val TIMEOUT_MS = 5_000

    private fun iconDir(context: Context): File =
        File(context.filesDir, DIR_NAME).apply { mkdirs() }

    suspend fun importFromUri(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            } ?: return@withContext null
            saveSquarePng(context, decoded)
        }.getOrNull()
    }

    suspend fun fetchFavicon(context: Context, rawUrl: String): String? = withContext(Dispatchers.IO) {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty() || trimmed.startsWith("intent:", ignoreCase = true)) {
            return@withContext null
        }
        val normalized = if ("://" in trimmed) trimmed else "https://$trimmed"
        val host = runCatching { URI(normalized).host }.getOrNull()?.takeIf { it.isNotBlank() }
            ?: return@withContext null

        val candidates = listOf(
            "https://$host/apple-touch-icon.png",
            "https://$host/favicon.ico",
            "https://www.google.com/s2/favicons?domain=$host&sz=128",
        )

        for (candidate in candidates) {
            val bitmap = downloadBitmap(candidate)
            if (bitmap != null && bitmap.width >= 16 && bitmap.height >= 16) {
                val saved = saveSquarePng(context, bitmap)
                if (saved != null) return@withContext saved
            }
        }
        null
    }

    fun deleteIcon(path: String?) {
        if (path.isNullOrBlank()) return
        runCatching {
            val file = File(path)
            if (file.parentFile?.name == DIR_NAME && file.exists()) {
                file.delete()
            }
        }
    }

    private fun downloadBitmap(urlString: String): Bitmap? = runCatching {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "RainDroid/2.6")
        }
        try {
            if (conn.responseCode !in 200..299) return@runCatching null
            conn.inputStream.use { stream ->
                BitmapFactory.decodeStream(stream)
            }
        } finally {
            conn.disconnect()
        }
    }.getOrNull()

    private fun saveSquarePng(context: Context, source: Bitmap): String? = runCatching {
        val side = minOf(source.width, source.height).coerceAtLeast(1)
        val xOffset = ((source.width - side) / 2).coerceAtLeast(0)
        val yOffset = ((source.height - side) / 2).coerceAtLeast(0)
        val cropped = if (source.width != source.height) {
            Bitmap.createBitmap(source, xOffset, yOffset, side, side)
        } else {
            source
        }
        val scaled = if (cropped.width != ICON_SIZE_PX || cropped.height != ICON_SIZE_PX) {
            cropped.scale(ICON_SIZE_PX, ICON_SIZE_PX)
        } else {
            cropped
        }
        val outFile = File(iconDir(context), "icon_${UUID.randomUUID().toString().take(12)}.png")
        FileOutputStream(outFile).use { fos ->
            scaled.compress(Bitmap.CompressFormat.PNG, 100, fos)
        }
        outFile.absolutePath
    }.getOrNull()
}
