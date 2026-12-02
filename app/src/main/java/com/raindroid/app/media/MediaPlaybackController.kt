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

    suspend fun wakeAndPlayPackage(packageName: String): Boolean {
        val known = AudioSource.fromPackageName(packageName)
        return wakeAndPlaySource(known)
    }

    suspend fun startSourceInBackground(source: AudioSource, packageName: String): Boolean = false

    suspend fun pauseAllOtherPlayingSources(keepPackage: String)

    fun setVolume(volumeLevel: Int)

    fun adjustVolume(direction: Int)

    fun toggleMute()
}

/**
 * Pure media playback state machine enforcing:
 * - SOURCE_SWITCH_GRACE_PERIOD_MS (15_000ms) so stale callbacks cannot hijack UI state.
 * - Optimistic Play/Pause updates + 300ms / 900ms post-command session sync.
 * - Last-played state retention across idle sessions & source switching.
 */
class MediaPlaybackController(
    private val bridge: MediaSystemBridge,
    private val adapterRegistry: MediaSourceAdapterRegistry = MediaSourceAdapterRegistry(),
    private val clockMs: () -> Long = { System.currentTimeMillis() },
    private val onPostCommandSync: (Long) -> Unit = {},
) {
    private val _state = MutableStateFlow(MediaTrackState())
    val state: StateFlow<MediaTrackState> = _state.asStateFlow()

    private val perSourceLastTrack = LinkedHashMap<String, MediaTrackState>()

    @Volatile
    private var lastSwitchedTargetPackage: String? = null

    @Volatile
    private var lastSwitchEpochMs: Long = 0L

    private var onPersistTrack: ((MediaTrackState, Map<String, MediaTrackState>) -> Unit)? = null

    fun setOnPersistTrackListener(listener: (MediaTrackState, Map<String, MediaTrackState>) -> Unit) {
        onPersistTrack = listener
    }

    fun seedPersistedTracks(
        globalLast: MediaTrackState?,
        bySource: Map<String, MediaTrackState>,
    ) {
        perSourceLastTrack.clear()
        perSourceLastTrack.putAll(bySource)
        if (globalLast != null && (globalLast.title.isNotBlank() || globalLast.sourcePackage.isNotBlank())) {
            if (!_state.value.hasActiveSession) {
                _state.value = globalLast.copy(isPlaying = false, hasActiveSession = false)
            }
        }
    }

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

        // Retain last-known track metadata if incoming idle state is completely blank
        val effective = if (!incoming.hasActiveSession && incoming.title.isBlank() && _state.value.title.isNotBlank()) {
            _state.value.copy(isPlaying = false, hasActiveSession = false, updatedAtEpochMs = now)
        } else {
            incoming
        }

        _state.value = effective

        if (effective.title.isNotBlank() || effective.sourcePackage.isNotBlank()) {
            val key = effective.sourcePackage.ifBlank { effective.source.packageName }
            if (key.isNotBlank()) {
                perSourceLastTrack[key] = effective
            }
            onPersistTrack?.invoke(effective, perSourceLastTrack.toMap())
        }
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

        // Optimistic UI feedback so home-screen widget play/pause icon flips immediately
        when (command) {
            MediaTransportCommand.PLAY_PAUSE -> _state.value = current.copy(isPlaying = !current.isPlaying, updatedAtEpochMs = clockMs())
            MediaTransportCommand.PLAY -> _state.value = current.copy(isPlaying = true, updatedAtEpochMs = clockMs())
            MediaTransportCommand.PAUSE -> _state.value = current.copy(isPlaying = false, updatedAtEpochMs = clockMs())
            else -> Unit
        }

        val targetPkg = current.sourcePackage.ifBlank { current.source.packageName }.takeIf { it.isNotBlank() }
        val ok = bridge.executeCommand(
            command = command,
            targetPackage = targetPkg,
            skipSeconds = effectiveSkip,
        )
        onPostCommandSync(POST_COMMAND_SYNC_DELAY_MS)
        return ok
    }

    suspend fun seekTo(positionMs: Long): Boolean {
        val clamped = positionMs.coerceIn(0L, _state.value.durationMs.coerceAtLeast(0L))
        val ok = bridge.seekTo(clamped, _state.value.sourcePackage.takeIf { it.isNotBlank() })
        if (ok) {
            _state.value = _state.value.copy(positionMs = clamped)
        }
        onPostCommandSync(POST_COMMAND_SYNC_DELAY_MS)
        return ok
    }

    suspend fun switchSource(target: AudioSource): Boolean {
        return switchToPackage(target.packageName, target)
    }

    suspend fun switchToPackage(
        packageName: String,
        sourceHint: AudioSource? = null,
        autoPlay: Boolean = true,
    ): Boolean {
        val now = clockMs()
        val resolvedSource = sourceHint ?: AudioSource.fromPackageName(packageName)

        // Save outgoing source's state before switching
        val outgoing = _state.value
        val outgoingKey = outgoing.sourcePackage.ifBlank { outgoing.source.packageName }
        if (outgoingKey.isNotBlank() && outgoing.title.isNotBlank()) {
            perSourceLastTrack[outgoingKey] = outgoing.copy(isPlaying = false, updatedAtEpochMs = now)
        }

        lastSwitchedTargetPackage = packageName
        lastSwitchEpochMs = now
        bridge.pauseAllOtherPlayingSources(keepPackage = packageName)

        val remembered = perSourceLastTrack[packageName]
        val next = remembered?.copy(
            source = resolvedSource,
            sourcePackage = packageName,
            isPlaying = false,
            updatedAtEpochMs = now,
        ) ?: _state.value.copy(
            source = resolvedSource,
            sourcePackage = packageName,
            title = if (_state.value.sourcePackage == packageName) _state.value.title else "",
            artist = if (_state.value.sourcePackage == packageName) _state.value.artist else "",
            album = if (_state.value.sourcePackage == packageName) _state.value.album else "",
            durationMs = if (_state.value.sourcePackage == packageName) _state.value.durationMs else 0L,
            positionMs = if (_state.value.sourcePackage == packageName) _state.value.positionMs else 0L,
            isPlaying = false,
            updatedAtEpochMs = now,
        )
        _state.value = next
        onPersistTrack?.invoke(next, perSourceLastTrack.toMap())

        val woken = if (autoPlay) {
            if (resolvedSource != AudioSource.GENERIC) {
                bridge.wakeAndPlaySource(resolvedSource)
            } else {
                bridge.wakeAndPlayPackage(packageName)
            }
        } else {
            bridge.startSourceInBackground(resolvedSource, packageName)
        }
        onPostCommandSync(POST_COMMAND_SYNC_DELAY_MS)
        return woken
    }

    fun lastKnownForPackage(packageName: String): MediaTrackState? = perSourceLastTrack[packageName]

    fun setVolume(level: Int) = bridge.setVolume(level)
    fun adjustVolume(direction: Int) = bridge.adjustVolume(direction)
    fun toggleMute() = bridge.toggleMute()

    companion object {
        const val SOURCE_SWITCH_GRACE_PERIOD_MS: Long = 15_000L
        const val POST_COMMAND_SYNC_DELAY_MS: Long = 300L
    }
}

/**
 * Deterministic in-memory test double for unit-testing MediaPlaybackController.
 */
class FakeMediaSystemBridge : MediaSystemBridge {
    val executedCommands = mutableListOf<Triple<MediaTransportCommand, String?, Int>>()
    val wokenSources = mutableListOf<AudioSource>()
    val wokenPackages = mutableListOf<String>()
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

    override suspend fun wakeAndPlayPackage(packageName: String): Boolean {
        wokenPackages += packageName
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
