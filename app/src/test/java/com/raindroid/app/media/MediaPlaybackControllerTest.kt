package com.raindroid.app.media

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaPlaybackControllerTest {

    @Test
    fun switchSourcePausesOtherPlayersAndHonorsGracePeriodAgainstStaleCallbacks() = runTest {
        var nowMs = 10_000L
        val fakeBridge = FakeMediaSystemBridge()
        val controller = MediaPlaybackController(
            bridge = fakeBridge,
            clockMs = { nowMs },
        )

        // Initial Spotify session
        controller.onExternalTrackState(
            MediaTrackState(
                source = AudioSource.SPOTIFY,
                sourcePackage = AudioSource.SPOTIFY.packageName,
                title = "Midnight Rain",
                isPlaying = true,
                hasActiveSession = true,
            ),
        )
        assertEquals(AudioSource.SPOTIFY, controller.state.value.source)

        // Switch to Audible
        val switched = controller.switchSource(AudioSource.AUDIBLE)
        assertTrue(switched)
        assertEquals(listOf(AudioSource.AUDIBLE.packageName), fakeBridge.pausedOtherKeepPackages)
        assertEquals(listOf(AudioSource.AUDIBLE), fakeBridge.wokenSources)
        assertEquals(AudioSource.AUDIBLE, controller.state.value.source)

        // Stale Spotify callback arrives within 4000ms grace period -> MUST be ignored
        nowMs += 1_500L
        controller.onExternalTrackState(
            MediaTrackState(
                source = AudioSource.SPOTIFY,
                sourcePackage = AudioSource.SPOTIFY.packageName,
                title = "Stale Spotify Track",
                isPlaying = false,
                hasActiveSession = true,
            ),
        )
        assertEquals(AudioSource.AUDIBLE, controller.state.value.source)

        // Audible callback arrives -> accepted and clears grace lock
        nowMs += 500L
        controller.onExternalTrackState(
            MediaTrackState(
                source = AudioSource.AUDIBLE,
                sourcePackage = AudioSource.AUDIBLE.packageName,
                title = "Project Hail Mary",
                isPlaying = true,
                hasActiveSession = true,
            ),
        )
        assertEquals("Project Hail Mary", controller.state.value.title)
    }

    @Test
    fun sendCommandResolvesAdapterSkipIntervalAndOverride() = runTest {
        val fakeBridge = FakeMediaSystemBridge()
        val controller = MediaPlaybackController(bridge = fakeBridge)
        controller.onExternalTrackState(
            MediaTrackState(
                source = AudioSource.AUDIBLE,
                sourcePackage = AudioSource.AUDIBLE.packageName,
                durationMs = 120_000L,
                hasActiveSession = true,
            ),
        )

        controller.sendCommand(MediaTransportCommand.SKIP_FORWARD, userSkipOverrideSeconds = 0)
        assertEquals(30, fakeBridge.executedCommands.last().third)

        controller.sendCommand(MediaTransportCommand.SKIP_BACKWARD, userSkipOverrideSeconds = 10)
        assertEquals(10, fakeBridge.executedCommands.last().third)

        controller.seekTo(45_000L)
        assertEquals(45_000L, fakeBridge.seekTargets.last())
        assertEquals(45_000L, controller.state.value.positionMs)
    }
}
