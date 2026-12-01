package com.raindroid.app.media

import kotlinx.serialization.Serializable

@Serializable
enum class AudioSource(
    val displayName: String,
    val packageName: String,
    val defaultSkipSeconds: Int = 0, // 0 = standard next/prev track; >0 = jump skip seconds
) {
    SPOTIFY("Spotify", "com.spotify.music", 0),
    YOUTUBE_MUSIC("YouTube Music", "com.google.android.apps.youtube.music", 0),
    YOUTUBE("YouTube", "com.google.android.youtube", 15),
    APPLE_MUSIC("Apple Music", "com.apple.android.music", 0),
    AMAZON_MUSIC("Amazon Music", "com.amazon.mp3", 0),
    AUDIBLE("Audible", "com.audible.application", 30),
    LIBBY("Libby", "com.overdrive.mobile.android.libby", 15),
    GENERIC("Media", "", 0);

    companion object {
        fun fromPackageName(packageName: String?): AudioSource {
            if (packageName.isNullOrBlank()) return GENERIC
            return entries.firstOrNull { it.packageName.equals(packageName, ignoreCase = true) } ?: GENERIC
        }
    }
}

@Serializable
data class MediaTrackState(
    val source: AudioSource = AudioSource.GENERIC,
    val sourcePackage: String = "",
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playbackSpeed: Float = 1f,
    val supportsShuffle: Boolean = false,
    val shuffleEnabled: Boolean = false,
    val supportsLike: Boolean = false,
    val isLiked: Boolean = false,
    val supportsSkipSeconds: Boolean = false,
    val skipSeconds: Int = 15,
    val hasActiveSession: Boolean = false,
    val artworkKey: String? = null,
    val updatedAtEpochMs: Long = 0L,
) {
    val progressFraction: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
}

@Serializable
data class MediaVolumeState(
    val current: Int = 0,
    val max: Int = 15,
    val isMuted: Boolean = false,
) {
    val fraction: Float
        get() = if (max > 0) (current.toFloat() / max.toFloat()).coerceIn(0f, 1f) else 0f
}

@Serializable
data class SessionDiagnosticSnapshot(
    val listenerConnected: Boolean = false,
    val activePackage: String = "None",
    val discoveryPath: String = "None",
    val playbackStateName: String = "STATE_NONE",
    val trackTitle: String = "",
    val trackArtist: String = "",
    val supportedActionsMask: Long = 0L,
    val supportsShuffle: Boolean = false,
    val supportsLike: Boolean = false,
    val notificationActionLabels: List<String> = emptyList(),
    val lastWakePipelineStep: String = "Idle",
    val activeSessionPackages: List<String> = emptyList(),
    val capturedAtEpochMs: Long = 0L,
) {
    fun toDebugReport(): String = buildString {
        appendLine("RainDroid Media Session Diagnostics")
        appendLine("Listener Connected: $listenerConnected")
        appendLine("Active Package: $activePackage")
        appendLine("Discovery Path: $discoveryPath")
        appendLine("Playback State: $playbackStateName")
        appendLine("Track: $trackTitle — $trackArtist")
        appendLine("Supported Actions Mask: $supportedActionsMask")
        appendLine("Capabilities: shuffle=$supportsShuffle, like=$supportsLike")
        appendLine("Notification Actions: ${notificationActionLabels.joinToString(", ").ifBlank { "None" }}")
        appendLine("Last Wake Step: $lastWakePipelineStep")
        appendLine("All Active Sessions: ${activeSessionPackages.joinToString(", ").ifBlank { "None" }}")
    }
}
