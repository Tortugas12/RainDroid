package com.raindroid.app.data.repo

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FaviconUrlResolverTest {

    @Test
    fun isPrivateLanHostDetectsRfc1918LocalAndSingleLabelHosts() {
        assertTrue(FaviconUrlResolver.isPrivateLanHost("192.168.1.50"))
        assertTrue(FaviconUrlResolver.isPrivateLanHost("10.0.0.5"))
        assertTrue(FaviconUrlResolver.isPrivateLanHost("172.16.0.2"))
        assertTrue(FaviconUrlResolver.isPrivateLanHost("homeassistant.local"))
        assertTrue(FaviconUrlResolver.isPrivateLanHost("pi.hole"))
        assertTrue(FaviconUrlResolver.isPrivateLanHost("nas"))
        assertTrue(FaviconUrlResolver.isPrivateLanHost("localhost"))

        assertFalse(FaviconUrlResolver.isPrivateLanHost("github.com"))
        assertFalse(FaviconUrlResolver.isPrivateLanHost("172.32.0.1"))
        assertFalse(FaviconUrlResolver.isPrivateLanHost("8.8.8.8"))
    }

    @Test
    fun normalizeTargetPreservesLanSchemeAndPortAndEnforcesPublicHttps() {
        val lanTarget = FaviconUrlResolver.normalizeTarget("http://192.168.1.50:8080/admin")
        assertNotNull(lanTarget)
        assertEquals("http://192.168.1.50:8080/admin", lanTarget!!.pageUrl)
        assertEquals("http://192.168.1.50:8080", lanTarget.originUrl)
        assertTrue(lanTarget.isPrivateLan)

        val publicTarget = FaviconUrlResolver.normalizeTarget("http://example.com/docs")
        assertNotNull(publicTarget)
        assertEquals("https://example.com/docs", publicTarget!!.pageUrl)
        assertEquals("https://example.com", publicTarget.originUrl)
        assertFalse(publicTarget.isPrivateLan)

        assertTrue(FaviconUrlResolver.canFetchFavicon("http://nas:8080"))
        assertTrue(FaviconUrlResolver.canFetchFavicon("pihole/admin"))
        assertFalse(FaviconUrlResolver.canFetchFavicon("intent://scan/#Intent;end"))
        assertFalse(FaviconUrlResolver.canFetchFavicon("https://"))
    }

    @Test
    fun parseHtmlIconLinksPrioritizesAppleTouchAndLargePngAndSkipsSvg() {
        val html = """
            <html><head>
                <link rel="stylesheet" href="/app.css">
                <link rel="icon" type="image/svg+xml" href="/logo.svg">
                <link rel="icon" type="image/x-icon" href="/favicon.ico">
                <link rel="icon" type="image/png" sizes="32x32" href="/icons/icon-32.png">
                <link rel="icon" type="image/png" sizes="192x192" href="/icons/icon-192.png">
                <link rel="apple-touch-icon" sizes="180x180" href="apple-touch.png">
            </head></html>
        """.trimIndent()
        val links = FaviconUrlResolver.parseHtmlIconLinks(html, "http://nas:8080/ui/")
        assertEquals(
            listOf(
                "http://nas:8080/ui/apple-touch.png",
                "http://nas:8080/icons/icon-192.png",
                "http://nas:8080/icons/icon-32.png",
                "http://nas:8080/favicon.ico",
            ),
            links,
        )
    }

    @Test
    fun buildPublicFallbackCandidatesSkipsLanAndReturnsPublicServices() {
        val lan = FaviconUrlResolver.normalizeTarget("nas:8080")!!
        assertTrue(FaviconUrlResolver.buildPublicFallbackCandidates(lan).isEmpty())

        val pub = FaviconUrlResolver.normalizeTarget("https://github.com")!!
        val fallbacks = FaviconUrlResolver.buildPublicFallbackCandidates(pub)
        assertEquals(2, fallbacks.size)
        assertTrue(fallbacks[0].contains("google.com/s2/favicons"))
        assertTrue(fallbacks[1].contains("icons.duckduckgo.com"))
    }

    @Test
    fun extractBestPngFromIcoSelectsLargestPngFrameAndRejectsInvalidData() {
        val pngMagic = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
        val smallPng = pngMagic + byteArrayOf(1, 2)
        val largePng = pngMagic + byteArrayOf(3, 4, 5, 6)
        val bmpStub = byteArrayOf(0x28, 0x00, 0x00, 0x00, 1, 2, 3, 4, 5, 6)

        // ICO header (6 bytes) + 3 directory entries (48 bytes) = 54 bytes header
        val headerSize = 6 + 3 * 16
        val bmpOffset = headerSize
        val smallOffset = bmpOffset + bmpStub.size
        val largeOffset = smallOffset + smallPng.size

        fun u16(v: Int) = byteArrayOf((v and 0xFF).toByte(), ((v ushr 8) and 0xFF).toByte())
        fun u32(v: Int) = byteArrayOf(
            (v and 0xFF).toByte(),
            ((v ushr 8) and 0xFF).toByte(),
            ((v ushr 16) and 0xFF).toByte(),
            ((v ushr 24) and 0xFF).toByte(),
        )
        fun dirEntry(w: Int, h: Int, size: Int, offset: Int) =
            byteArrayOf(w.toByte(), h.toByte(), 0, 0) + u16(1) + u16(32) + u32(size) + u32(offset)

        val icoBytes =
            u16(0) + u16(1) + u16(3) +
                dirEntry(16, 16, bmpStub.size, bmpOffset) +
                dirEntry(32, 32, smallPng.size, smallOffset) +
                dirEntry(0, 0, largePng.size, largeOffset) + // 0x0 means 256x256
                bmpStub + smallPng + largePng

        val extracted = FaviconUrlResolver.extractBestPngFromIco(icoBytes)
        assertNotNull(extracted)
        assertArrayEquals(largePng, extracted)

        assertNull(FaviconUrlResolver.extractBestPngFromIco(byteArrayOf(1, 2, 3, 4)))
        assertNull(FaviconUrlResolver.extractBestPngFromIco(pngMagic + byteArrayOf(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14)))
    }
}
