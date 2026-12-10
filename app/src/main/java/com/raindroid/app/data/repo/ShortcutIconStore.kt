package com.raindroid.app.data.repo

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.core.graphics.scale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.UUID
import javax.net.ssl.HostnameVerifier
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocketFactory
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

object ShortcutIconStore {
    private const val DIR_NAME = "shortcut_icons"
    private const val ICON_SIZE_PX = 96
    private const val CONNECT_TIMEOUT_MS = 4_000
    private const val READ_TIMEOUT_MS = 5_000
    private const val MAX_REDIRECTS = 5
    private const val MAX_HTML_BYTES = 65_536
    private const val MAX_ICON_BYTES = 2 * 1024 * 1024
    private const val BROWSER_UA =
        "Mozilla/5.0 (Linux; Android 15) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

    private data class FetchedResponse(
        val finalUrl: String,
        val bytes: ByteArray,
    )

    private val lanTrustManagers: Array<TrustManager> by lazy { createLanTrustManagers() }

    @SuppressLint("TrustAllX509TrustManager", "CustomX509TrustManager")
    private fun createLanTrustManagers(): Array<TrustManager> = arrayOf(
        object : X509TrustManager {
            override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
            override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
            override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
        },
    )

    private val lanSslSocketFactory: SSLSocketFactory? by lazy {
        runCatching {
            SSLContext.getInstance("TLS").apply {
                init(null, lanTrustManagers, SecureRandom())
            }.socketFactory
        }.getOrNull()
    }

    @SuppressLint("BadHostnameVerifier")
    private val lanHostnameVerifier = HostnameVerifier { hostname, _ ->
        hostname != null && FaviconUrlResolver.isPrivateLanHost(hostname)
    }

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
        val target = FaviconUrlResolver.normalizeTarget(rawUrl) ?: return@withContext null
        val candidates = LinkedHashSet<String>()

        // Stage 1: Discover <link rel="icon" / "apple-touch-icon"> from the target page HTML
        val pageFetch = fetchBytesWithRedirects(target.pageUrl, maxBytes = MAX_HTML_BYTES)
        if (pageFetch != null) {
            val html = pageFetch.bytes.toString(Charsets.UTF_8)
            candidates.addAll(FaviconUrlResolver.parseHtmlIconLinks(html, pageFetch.finalUrl))
        }

        // Stage 2: Direct origin icon paths (preserving scheme + port)
        candidates.addAll(FaviconUrlResolver.buildDirectOriginCandidates(target))

        // Stage 3: Public-only favicon services (skipped for private LAN hosts)
        candidates.addAll(FaviconUrlResolver.buildPublicFallbackCandidates(target))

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

    private fun downloadBitmap(urlString: String): Bitmap? {
        val response = fetchBytesWithRedirects(urlString, maxBytes = MAX_ICON_BYTES) ?: return null
        val bytes = response.bytes
        if (bytes.isEmpty()) return null
        val direct = runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size) }.getOrNull()
        if (direct != null) return direct
        val icoPng = FaviconUrlResolver.extractBestPngFromIco(bytes) ?: return null
        return runCatching { BitmapFactory.decodeByteArray(icoPng, 0, icoPng.size) }.getOrNull()
    }

    private fun fetchBytesWithRedirects(startUrl: String, maxBytes: Int): FetchedResponse? = runCatching {
        var currentUrl = startUrl
        repeat(MAX_REDIRECTS + 1) {
            val uri = URI(currentUrl)
            val scheme = uri.scheme?.lowercase().orEmpty()
            val host = uri.host.orEmpty()
            if (host.isEmpty()) return@runCatching null
            val isLan = FaviconUrlResolver.isPrivateLanHost(host)
            // Enforce HTTPS for all public hosts
            if (scheme == "http" && !isLan) {
                currentUrl = "https://" + currentUrl.substringAfter("://")
            }

            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", BROWSER_UA)
                setRequestProperty("Accept", "image/*,text/html;q=0.9,*/*;q=0.8")
                if (this is HttpsURLConnection && isLan) {
                    lanSslSocketFactory?.let { sslSocketFactory = it }
                    hostnameVerifier = lanHostnameVerifier
                }
            }

            try {
                val code = conn.responseCode
                if (code in listOf(301, 302, 303, 307, 308)) {
                    val location = conn.getHeaderField("Location")?.trim().orEmpty()
                    if (location.isEmpty()) return@runCatching null
                    currentUrl = URI(currentUrl).resolve(location).toString()
                    return@repeat
                }
                if (code !in 200..299) return@runCatching null
                val bytes = conn.inputStream.use { input ->
                    val out = ByteArrayOutputStream()
                    val buf = ByteArray(8_192)
                    var total = 0
                    while (total < maxBytes) {
                        val read = input.read(buf, 0, minOf(buf.size, maxBytes - total))
                        if (read <= 0) break
                        out.write(buf, 0, read)
                        total += read
                    }
                    out.toByteArray()
                }
                return@runCatching FetchedResponse(finalUrl = currentUrl, bytes = bytes)
            } finally {
                conn.disconnect()
            }
        }
        null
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
