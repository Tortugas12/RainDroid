package com.raindroid.app.data.repo

import java.net.URI
import java.util.Locale

data class NormalizedShortcutTarget(
    val pageUrl: String,
    val originUrl: String,
    val host: String,
    val scheme: String,
    val port: Int,
    val isPrivateLan: Boolean,
    val hadExplicitScheme: Boolean,
)

object FaviconUrlResolver {

    private val LINK_TAG_REGEX = Regex("""<link\b[^>]*>""", RegexOption.IGNORE_CASE)
    private val ATTR_REGEX = Regex("""([a-zA-Z0-9_-]+)\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s"'>]+))""")
    private val SIZE_REGEX = Regex("""(\d+)\s*x\s*(\d+)""", RegexOption.IGNORE_CASE)
    private val PNG_MAGIC = byteArrayOf(
        0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
    )

    fun canFetchFavicon(rawUrl: String): Boolean = normalizeTarget(rawUrl) != null

    fun isPrivateLanHost(rawHost: String): Boolean {
        val host = rawHost.trim().lowercase(Locale.ROOT).trimStart('[').trimEnd(']').trimEnd('.')
        if (host.isEmpty()) return false
        if (host == "localhost" || host == "::1" || host == "pi.hole") return true
        if (host.endsWith(".local") || host.endsWith(".lan") || host.endsWith(".home") ||
            host.endsWith(".internal") || host.endsWith(".arpa") || host.endsWith(".home.arpa")
        ) {
            return true
        }
        // Single-label hostname (e.g. "nas", "unraid", "pihole")
        if ('.' !in host && ':' !in host) return true
        // IPv4 private / loopback / link-local ranges
        val octets = host.split('.')
        if (octets.size == 4) {
            val nums = octets.map { it.toIntOrNull() ?: return false }
            if (nums.any { it !in 0..255 }) return false
            val (a, b) = nums[0] to nums[1]
            if (a == 10 || a == 127) return true
            if (a == 192 && b == 168) return true
            if (a == 172 && b in 16..31) return true
            if (a == 169 && b == 254) return true
        }
        return false
    }

    fun normalizeTarget(rawUrl: String): NormalizedShortcutTarget? {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty() || trimmed.startsWith("intent:", ignoreCase = true)) return null

        val hadExplicitScheme = trimmed.contains("://")
        val initialCandidate = if (hadExplicitScheme) trimmed else "https://$trimmed"
        val parsed = runCatching { URI(initialCandidate) }.getOrNull() ?: return null
        val host = parsed.host?.takeIf { it.isNotBlank() } ?: return null
        val isLan = isPrivateLanHost(host)

        val rawScheme = parsed.scheme?.lowercase(Locale.ROOT).orEmpty()
        if (rawScheme != "http" && rawScheme != "https") return null

        // Enforce HTTPS for public hosts; default schemeless LAN hosts to http:// first
        val effectiveScheme = when {
            !isLan -> "https"
            !hadExplicitScheme -> "http"
            else -> rawScheme
        }
        val port = parsed.port
        val portSuffix = if (port > 0) ":$port" else ""
        val origin = "$effectiveScheme://$host$portSuffix"
        val pathPart = parsed.rawPath.orEmpty()
        val queryPart = parsed.rawQuery?.let { "?$it" }.orEmpty()
        val pageUrl = "$origin$pathPart$queryPart"

        return NormalizedShortcutTarget(
            pageUrl = pageUrl,
            originUrl = origin,
            host = host,
            scheme = effectiveScheme,
            port = port,
            isPrivateLan = isLan,
            hadExplicitScheme = hadExplicitScheme,
        )
    }

    fun parseHtmlIconLinks(html: String, baseUrl: String): List<String> {
        val baseUri = runCatching { URI(baseUrl) }.getOrNull() ?: return emptyList()
        val scored = mutableListOf<Pair<Int, String>>()

        LINK_TAG_REGEX.findAll(html).forEach { match ->
            val attrs = HashMap<String, String>()
            ATTR_REGEX.findAll(match.value).forEach { attrMatch ->
                val key = attrMatch.groupValues[1].lowercase(Locale.ROOT)
                val value = attrMatch.groupValues[2]
                    .ifEmpty { attrMatch.groupValues[3] }
                    .ifEmpty { attrMatch.groupValues[4] }
                attrs[key] = value
            }
            val relTokens = attrs["rel"].orEmpty().lowercase(Locale.ROOT).split(Regex("\\s+")).filter { it.isNotEmpty() }
            val isAppleTouch = "apple-touch-icon" in relTokens || "apple-touch-icon-precomposed" in relTokens
            val isIcon = isAppleTouch || "icon" in relTokens
            if (!isIcon) return@forEach

            val href = attrs["href"].orEmpty().trim()
            if (href.isEmpty() || href.startsWith("data:", ignoreCase = true)) return@forEach

            val mime = attrs["type"].orEmpty().lowercase(Locale.ROOT)
            val pathNoQuery = href.substringBefore('?').substringBefore('#').lowercase(Locale.ROOT)
            if (mime.contains("svg") || pathNoQuery.endsWith(".svg")) return@forEach

            val resolved = runCatching { baseUri.resolve(href).toString() }.getOrNull() ?: return@forEach
            val sizeScore = SIZE_REGEX.find(attrs["sizes"].orEmpty())
                ?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
            val baseScore = when {
                isAppleTouch -> 1000
                pathNoQuery.endsWith(".png") || pathNoQuery.endsWith(".webp") -> 500
                else -> 200
            }
            scored += (baseScore + sizeScore) to resolved
        }

        return scored
            .sortedByDescending { it.first }
            .map { it.second }
            .distinct()
    }

    fun buildDirectOriginCandidates(target: NormalizedShortcutTarget): List<String> {
        val list = mutableListOf<String>()
        fun addForOrigin(origin: String) {
            list += "$origin/apple-touch-icon.png"
            list += "$origin/favicon.png"
            list += "$origin/favicon.ico"
        }
        addForOrigin(target.originUrl)
        if (target.isPrivateLan && !target.hadExplicitScheme) {
            val altScheme = if (target.scheme == "http") "https" else "http"
            val portSuffix = if (target.port > 0) ":${target.port}" else ""
            addForOrigin("$altScheme://${target.host}$portSuffix")
        }
        return list.distinct()
    }

    fun buildPublicFallbackCandidates(target: NormalizedShortcutTarget): List<String> {
        if (target.isPrivateLan) return emptyList()
        return listOf(
            "https://www.google.com/s2/favicons?domain_url=https://${target.host}&sz=128",
            "https://icons.duckduckgo.com/ip3/${target.host}.ico",
        )
    }

    /**
     * Extracts the largest embedded PNG frame from a Windows .ico container, since Android's
     * BitmapFactory often fails to decode multi-entry ICO files directly.
     */
    fun extractBestPngFromIco(bytes: ByteArray): ByteArray? {
        if (bytes.size < 22) return null
        val reserved = readU16Le(bytes, 0)
        val type = readU16Le(bytes, 2)
        val count = readU16Le(bytes, 4)
        if (reserved != 0 || type != 1 || count <= 0 || count > 64) return null

        var bestDim = -1
        var bestSlice: ByteArray? = null
        for (i in 0 until count) {
            val entryOffset = 6 + i * 16
            if (entryOffset + 16 > bytes.size) break
            val rawW = bytes[entryOffset].toInt() and 0xFF
            val rawH = bytes[entryOffset + 1].toInt() and 0xFF
            val width = if (rawW == 0) 256 else rawW
            val height = if (rawH == 0) 256 else rawH
            val dataSize = readU32Le(bytes, entryOffset + 8)
            val dataOffset = readU32Le(bytes, entryOffset + 12)
            if (dataSize <= PNG_MAGIC.size || dataOffset < 6 || dataOffset + dataSize > bytes.size) continue
            if (matchesPngMagic(bytes, dataOffset)) {
                val dim = maxOf(width, height)
                if (dim > bestDim) {
                    bestDim = dim
                    bestSlice = bytes.copyOfRange(dataOffset, dataOffset + dataSize)
                }
            }
        }
        return bestSlice
    }

    private fun readU16Le(b: ByteArray, off: Int): Int =
        (b[off].toInt() and 0xFF) or ((b[off + 1].toInt() and 0xFF) shl 8)

    private fun readU32Le(b: ByteArray, off: Int): Int =
        (b[off].toInt() and 0xFF) or
            ((b[off + 1].toInt() and 0xFF) shl 8) or
            ((b[off + 2].toInt() and 0xFF) shl 16) or
            ((b[off + 3].toInt() and 0xFF) shl 24)

    private fun matchesPngMagic(b: ByteArray, off: Int): Boolean {
        for (i in PNG_MAGIC.indices) {
            if (b[off + i] != PNG_MAGIC[i]) return false
        }
        return true
    }
}
