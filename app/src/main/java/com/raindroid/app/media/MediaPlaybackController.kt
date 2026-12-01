package com.raindroid.app.media

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class MediaTransportCommand {
    PLAY_PAUSE,
    PLAY,
    PAUSE,
    NEXT,
    PREVIOUS,
    SKIP_FORWARD,
    SKIP_BACKWARD,
    TOGGLE_SHUFFLE,
    TOGGLE_LIKE,
    OPEN_AUDIO_OUTPUT,
}

interface MediaSystemBridge {
    suspend fun executeCommand(
        command: MediaTransportCommand,
        targetPackage: String?,
        skipSeconds: Int,
    ): Boolean

    suspend fun seekTo(positionMs: Long, targetPackage: String?): Boolean

    suspend fun wakeAndPlaySource(source: AudioSource): Boolean

    suspend fun pauseAllOtherPlayingSources(keepPackage: String)

    fun setVolume(volumeLevel: Int)

    fun adjustVolume(direction: Int)

    fun toggleMute()
}

/**
 * Pure media playback state machine enforcing SOURCE_SWITCH_GRACE_PERIOD_MS (4000ms)
 * so stale callbacks from a recently paused source cannot hijack the UI during a source switch.
 */
class MediaPlaybackController(
    private val bridge: MediaSystemBridge,
    private val adapterRegistry: MediaSourceAdapterRegistry = MediaSourceAdapterRegistry(),
    private val clockMs: () -> Long = { System.currentTimeMillis() },
) {
    private val _state = MutableStateFlow(MediaTrackState())
    val state: StateFlow<MediaTrackState> = _state.asStateFlow()

    @Volatile
    private var lastSwitchedTargetPackage: String? = null

    @Volatile
    private var lastSwitchEpochMs: Long = 0L

    fun onExternalTrackState(incoming: MediaTrackState) {
        val now = clockMs()
        val pinnedPkg = lastSwitchedTargetPackage
        val withinGracePeriod = pinnedPkg != null && (now - lastSwitchEpochMs) < SOURCE_SWITCH_GRACE_PERIOD_MS
        if (withinGracePeriod &&
            incoming.sourcePackage.isNotBlank() &&
            !incoming.sourcePackage.equals(pinnedPkg, ignoreCase = true)
        ) {
            return
        }
        if (pinnedPkg != null && incoming.sourcePackage.equals(pinnedPkg, ignoreCase = true)) {
            lastSwitchedTargetPackage = null
        }
        _state.value = incoming
    }

    suspend fun sendCommand(
        command: MediaTransportCommand,
        userSkipOverrideSeconds: Int = 0,
    ): Boolean {
        val current = _state.value
        val adapter = adapterRegistry.resolveForPackage(current.sourcePackage)
        val effectiveSkip = when {
            userSkipOverrideSeconds > 0 -> userSkipOverrideSeconds
            adapter.defaultSkipSeconds > 0 -> adapter.defaultSkipSeconds
            else -> 15
        }
        return bridge.executeCommand(
            command = command,
            targetPackage = current.sourcePackage.takeIf { it.isNotBlank() },
            skipSeconds = effectiveSkip,
        )
    }

    suspend fun seekTo(positionMs: Long): Boolean {
        val clamped = positionMs.coerceIn(0L, _state.value.durationMs.coerceAtLeast(0L))
        val ok = bridge.seekTo(clamped, _state.value.sourcePackage.takeIf { it.isNotBlank() })
        if (ok) {
            _state.value = _state.value.copy(positionMs = clamped)
        }
        return ok
    }

    suspend fun switchSource(target: AudioSource): Boolean {
        val now = clockMs()
        lastSwitchedTargetPackage = target.packageName
        lastSwitchEpochMs = now
        bridge.pauseAllOtherPlayingSources(keepPackage = target.packageName)
        _state.value = _state.value.copy(
            source = target,
            sourcePackage = target.packageName,
            updatedAtEpochMs = now,
        )
        return bridge.wakeAndPlaySource(target)
    }

    fun setVolume(level: Int) = bridge.setVolume(level)
    fun adjustVolume(direction: Int) = bridge.adjustVolume(direction)
    fun toggleMute() = bridge.toggleMute()

    companion object {
        const val SOURCE_SWITCH_GRACE_PERIOD_MS: Long = 4_000L
    }
}

/**
 * Deterministic in-memory test double for unit-testing MediaPlaybackController.
 */
class FakeMediaSystemBridge : MediaSystemBridge {
    val executedCommands = mutableListOf<Triple<MediaTransportCommand, String?, Int>>()
    val wokenSources = mutableListOf<AudioSource>()
    val pausedOtherKeepPackages = mutableListOf<String>()
    val seekTargets = mutableListOf<Long>()
    var volumeLevel: Int = 8
    var muted: Boolean = false
    var nextCommandSucceeds: Boolean = true

    override suspend fun executeCommand(
        command: MediaTransportCommand,
        targetPackage: String?,
        skipSeconds: Int,
    ): Boolean {
        executedCommands += Triple(command, targetPackage, skipSeconds)
        return nextCommandSucceeds
    }

    override suspend fun seekTo(positionMs: Long, targetPackage: String?): Boolean {
        seekTargets += positionMs
        return nextCommandSucceeds
    }

    override suspend fun wakeAndPlaySource(source: AudioSource): Boolean {
        wokenSources += source
        return nextCommandSucceeds
    }

    override suspend fun pauseAllOtherPlayingSources(keepPackage: String) {
        pausedOtherKeepPackages += keepPackage
    }

    override fun setVolume(volumeLevel: Int) {
        this.volumeLevel = volumeLevel
    }

    override fun adjustVolume(direction: Int) {
        volumeLevel = (volumeLevel + direction).coerceIn(0, 15)
    }

    override fun toggleMute() {
        muted = !muted
    }
}
