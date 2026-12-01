package com.raindroid.app.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaSourceAdapterRegistryTest {

    private val registry = MediaSourceAdapterRegistry()

    @Test
    fun resolvesAllSevenDedicatedAdaptersPlusGenericFallback() {
        assertEquals(AudioSource.SPOTIFY, registry.resolveForPackage("com.spotify.music").source)
        assertEquals(AudioSource.YOUTUBE, registry.resolveForPackage("com.google.android.youtube").source)
        assertEquals(AudioSource.YOUTUBE_MUSIC, registry.resolveForPackage("com.google.android.apps.youtube.music").source)
        assertEquals(AudioSource.APPLE_MUSIC, registry.resolveForPackage("com.apple.android.music").source)
        assertEquals(AudioSource.AMAZON_MUSIC, registry.resolveForPackage("com.amazon.mp3").source)
        assertEquals(AudioSource.AUDIBLE, registry.resolveForPackage("com.audible.application").source)
        assertEquals(AudioSource.LIBBY, registry.resolveForPackage("com.overdrive.mobile.android.libby").source)
        assertEquals(AudioSource.GENERIC, registry.resolveForPackage("com.unknown.player").source)
    }

    @Test
    fun audiobookAndVideoAdaptersPreferSkipSecondsWhileMusicAdaptersPreferTracks() {
        val audible = registry.resolveForSource(AudioSource.AUDIBLE)
        assertTrue(audible.prefersSkipOverNextPrev)
        assertEquals(30, audible.defaultSkipSeconds)

        val libby = registry.resolveForSource(AudioSource.LIBBY)
        assertTrue(libby.prefersSkipOverNextPrev)
        assertEquals(15, libby.defaultSkipSeconds)

        val spotify = registry.resolveForSource(AudioSource.SPOTIFY)
        assertFalse(spotify.prefersSkipOverNextPrev)
        assertTrue(spotify.isLikeActionTitle("Add to Liked Songs"))
        assertTrue(spotify.isShuffleActionTitle("Toggle Shuffle"))
    }
}
