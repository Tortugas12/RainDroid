package com.raindroid.app.media

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Verifies rev_02 Media Engine invariants:
 * - Active-playing promotion outside the 15-second manual switch grace window
 * - Respecting the 15-second switch grace window after manual source switch
 * - Per-source last-played metadata preservation
 * - Strict junk system package filtering & user pinned/hidden overrides in InstalledMediaAppScanner
 */
class MediaEngineStateTest {

    @Test
    fun selectPrimaryPackagePromotesActivelyPlayingOutside15sGraceWindow() {
        val candidates = listOf(
            SessionSelectionCandidate(
                packageName = AudioSource.SPOTIFY.packageName,
                isPlayingOrBuffering = false,
                isPaused = true,
                lastUpdatedMs = 1_000L,
            ),
            SessionSelectionCandidate(
                packageName = AudioSource.YOUTUBE_MUSIC.packageName,
                isPlayingOrBuffering = true,
                isPaused = false,
                lastUpdatedMs = 2_000L,
            ),
        )

        val chosen = ActiveMediaSessionRegistry.selectPrimaryPackage(
            candidates = candidates,
            preferredPackage = AudioSource.SPOTIFY.packageName,
            switchedAwayPackage = null,
            switchedAwayTimestampMs = 0L,
            nowMs = 25_000L,
        )

        assertEquals(
            "Actively playing YouTube Music should immediately promote over paused preferred Spotify",
            AudioSource.YOUTUBE_MUSIC.packageName,
            chosen,
        )
    }

    @Test
    fun selectPrimaryPackageRespects15sGracePeriodAfterManualSwitch() {
        val switchTime = 10_000L
        val candidates = listOf(
            SessionSelectionCandidate(
                packageName = AudioSource.SPOTIFY.packageName,
                isPlayingOrBuffering = true, // outgoing player still winding down
                isPaused = false,
                lastUpdatedMs = 10_500L,
            ),
            SessionSelectionCandidate(
                packageName = AudioSource.AUDIBLE.packageName,
                isPlayingOrBuffering = false, // newly selected player warming up
                isPaused = true,
                lastUpdatedMs = 10_000L,
            ),
        )

        // 5 seconds after switch -> still inside 15s grace period -> stay on Audible
        val duringGrace = ActiveMediaSessionRegistry.selectPrimaryPackage(
            candidates = candidates,
            preferredPackage = AudioSource.AUDIBLE.packageName,
            switchedAwayPackage = AudioSource.SPOTIFY.packageName,
            switchedAwayTimestampMs = switchTime,
            nowMs = switchTime + 5_000L,
        )
        assertEquals(AudioSource.AUDIBLE.packageName, duringGrace)

        // 16 seconds after switch -> grace expired -> actively playing Spotify promotes
        val afterGrace = ActiveMediaSessionRegistry.selectPrimaryPackage(
            candidates = candidates,
            preferredPackage = AudioSource.AUDIBLE.packageName,
            switchedAwayPackage = AudioSource.SPOTIFY.packageName,
            switchedAwayTimestampMs = switchTime,
            nowMs = switchTime + 16_000L,
        )
        assertEquals(AudioSource.SPOTIFY.packageName, afterGrace)
    }

    @Test
    fun computeLivePositionClampsToDuration() {
        val pos = ActiveMediaSessionRegistry.computeLivePositionMs(
            basePositionMs = 115_000L,
            lastPositionUpdateTimeMs = 1_000L,
            playbackSpeed = 1.0f,
            isPlaying = true,
            durationMs = 120_000L,
            nowElapsedRealtimeMs = 11_000L, // +10s elapsed -> 125s raw -> clamped to 120s
        )
        assertEquals(120_000L, pos)
    }

    @Test
    fun controllerPreservesOutgoingPerSourceMetadataAcrossSwitches() = runTest {
        var now = 5_000L
        val bridge = FakeMediaSystemBridge()
        val controller = MediaPlaybackController(bridge = bridge, clockMs = { now })

        controller.onExternalTrackState(
            MediaTrackState(
                source = AudioSource.SPOTIFY,
                sourcePackage = AudioSource.SPOTIFY.packageName,
                title = "Neon Drift",
                artist = "Synthwave Collective",
                durationMs = 210_000L,
                positionMs = 42_000L,
                isPlaying = true,
                hasActiveSession = true,
            ),
        )

        now += 1_000L
        controller.switchToPackage(AudioSource.AUDIBLE.packageName, AudioSource.AUDIBLE, autoPlay = false)
        controller.onExternalTrackState(
            MediaTrackState(
                source = AudioSource.AUDIBLE,
                sourcePackage = AudioSource.AUDIBLE.packageName,
                title = "Dune Chapter 4",
                artist = "Frank Herbert",
                isPlaying = true,
                hasActiveSession = true,
            ),
        )

        // Switch back to Spotify -> restores Neon Drift immediately
        now += 1_000L
        controller.switchToPackage(AudioSource.SPOTIFY.packageName, AudioSource.SPOTIFY, autoPlay = false)
        assertEquals("Neon Drift", controller.state.value.title)
        assertEquals("Synthwave Collective", controller.state.value.artist)
        assertEquals("Dune Chapter 4", controller.lastKnownForPackage(AudioSource.AUDIBLE.packageName)?.title)
    }

    @Test
    fun scannerFiltersJunkSystemPackagesAndRespectsManualOverrides() {
        // Known junk / non-media packages must be rejected
        assertFalse(InstalledMediaAppScanner.isPackageAllowed("com.android.bluetooth", isSystemApp = true))
        assertFalse(InstalledMediaAppScanner.isPackageAllowed("com.google.android.googlequicksearchbox", isSystemApp = true))
        assertFalse(InstalledMediaAppScanner.isPackageAllowed("com.google.android.apps.translate", isSystemApp = false))
        assertFalse(InstalledMediaAppScanner.isPackageAllowed("com.cxinventor.file.explorer", isSystemApp = false))
        assertFalse(InstalledMediaAppScanner.isPackageAllowed("com.zhiliaoapp.musically", isSystemApp = false))
        assertFalse(InstalledMediaAppScanner.isPackageAllowed("com.vendor.randomsystemservice", isSystemApp = true))

        // Curated allowlist media apps are allowed even when flagged as system apps
        assertTrue(InstalledMediaAppScanner.isPackageAllowed("com.google.android.youtube", isSystemApp = true))
        assertTrue(InstalledMediaAppScanner.isPackageAllowed("com.google.android.apps.youtube.music", isSystemApp = true))
        assertTrue(InstalledMediaAppScanner.isPackageAllowed("com.spotify.music", isSystemApp = false))

        // Hidden packages are excluded; user-pinned packages override ordering
        assertFalse(
            InstalledMediaAppScanner.isPackageAllowed(
                packageName = "com.spotify.music",
                isSystemApp = false,
                hiddenPackages = setOf("com.spotify.music"),
            ),
        )
        val sampleApps = listOf(
            InstalledMediaApp("com.spotify.music", "Spotify", AudioSource.SPOTIFY, true),
            InstalledMediaApp("com.audible.application", "Audible", AudioSource.AUDIBLE, true),
            InstalledMediaApp("org.videolan.vlc", "VLC", AudioSource.GENERIC, true),
        )
        val ordered = InstalledMediaAppScanner.applyUserOrdering(
            discovered = sampleApps,
            pinnedPackages = listOf("org.videolan.vlc", "com.audible.application"),
            hiddenPackages = setOf("com.spotify.music"),
        )
        assertEquals(listOf("org.videolan.vlc", "com.audible.application"), ordered.map { it.packageName })
    }
}
