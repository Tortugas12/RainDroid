package com.raindroid.app.media

import com.raindroid.app.data.prefs.MediaPersistenceCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Test

class MediaLastPlayedPersistenceTest {

    @Test
    fun globalAndPerSourceTracksRoundTripAndAlwaysRestorePaused() {
        val audibleTrack = MediaTrackState(
            source = AudioSource.AUDIBLE,
            sourcePackage = AudioSource.AUDIBLE.packageName,
            title = "Dune: Chapter 4",
            artist = "Frank Herbert",
            isPlaying = true,
            positionMs = 420_000L,
            durationMs = 1_800_000L,
            hasActiveSession = true,
        )
        val spotifyTrack = MediaTrackState(
            source = AudioSource.SPOTIFY,
            sourcePackage = AudioSource.SPOTIFY.packageName,
            title = "Starlight",
            artist = "Muse",
            isPlaying = true,
            hasActiveSession = true,
        )

        val encodedGlobal = MediaPersistenceCodec.encodeTrack(audibleTrack)
        val restoredGlobal = MediaPersistenceCodec.decodeTrack(encodedGlobal)
        assertNotNull(restoredGlobal)
        assertEquals("Dune: Chapter 4", restoredGlobal?.title)
        assertEquals(AudioSource.AUDIBLE, restoredGlobal?.source)
        assertFalse(restoredGlobal?.isPlaying == true)
        assertFalse(restoredGlobal?.hasActiveSession == true)

        val encodedMap = MediaPersistenceCodec.encodePerSourceMap(
            mapOf(
                AudioSource.AUDIBLE.packageName to audibleTrack,
                AudioSource.SPOTIFY.packageName to spotifyTrack,
            ),
        )
        val restoredMap = MediaPersistenceCodec.decodePerSourceMap(encodedMap)
        assertEquals(2, restoredMap.size)
        assertEquals("Starlight", restoredMap[AudioSource.SPOTIFY.packageName]?.title)
    }

    @Test
    fun retainLastKnownWhenIdleNeverWipesTrackMetadataToBlank() {
        val last = MediaTrackState(
            source = AudioSource.LIBBY,
            sourcePackage = AudioSource.LIBBY.packageName,
            title = "Atomic Habits",
            artist = "James Clear",
            isPlaying = true,
            hasActiveSession = true,
        )
        val idle = ActiveMediaSessionRegistry.retainLastKnownWhenIdle(last, nowEpochMs = 999L)
        assertEquals("Atomic Habits", idle.title)
        assertEquals("James Clear", idle.artist)
        assertEquals(AudioSource.LIBBY, idle.source)
        assertFalse(idle.isPlaying)
        assertFalse(idle.hasActiveSession)
    }
}
