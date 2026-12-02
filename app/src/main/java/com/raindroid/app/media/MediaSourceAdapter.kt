package com.raindroid.app.media

interface MediaSourceAdapter {
    val source: AudioSource
    val packageName: String
    val defaultSkipSeconds: Int
    val prefersSkipOverNextPrev: Boolean
    val supportsMediaBrowserWake: Boolean
    val preferNativeSkipAction: Boolean
        get() = false

    fun matchesPackage(pkg: String): Boolean =
        packageName.isNotEmpty() && packageName.equals(pkg, ignoreCase = true)

    fun normalizeTrack(raw: MediaTrackState, userSkipOverrideSeconds: Int): MediaTrackState {
        val effectiveSkip = when {
            userSkipOverrideSeconds > 0 -> userSkipOverrideSeconds
            defaultSkipSeconds > 0 -> defaultSkipSeconds
            else -> 15
        }
        return raw.copy(
            source = source,
            supportsSkipSeconds = prefersSkipOverNextPrev || userSkipOverrideSeconds > 0,
            skipSeconds = effectiveSkip,
        )
    }

    fun isLikeActionTitle(actionTitle: String): Boolean {
        val lower = actionTitle.lowercase()
        return lower.contains("like") ||
            lower.contains("heart") ||
            lower.contains("favorite") ||
            lower.contains("thumbs up") ||
            lower.contains("save to") ||
            lower.contains("love")
    }

    fun isShuffleActionTitle(actionTitle: String): Boolean {
        return actionTitle.lowercase().contains("shuffle")
    }
}

class SpotifyAdapter : MediaSourceAdapter {
    override val source = AudioSource.SPOTIFY
    override val packageName = AudioSource.SPOTIFY.packageName
    override val defaultSkipSeconds = 0
    override val prefersSkipOverNextPrev = false
    override val supportsMediaBrowserWake = true

    override fun isLikeActionTitle(actionTitle: String): Boolean {
        val lower = actionTitle.lowercase()
        return super.isLikeActionTitle(actionTitle) || lower.contains("add to liked") || lower.contains("remove from liked")
    }
}

class YouTubeAdapter : MediaSourceAdapter {
    override val source = AudioSource.YOUTUBE
    override val packageName = AudioSource.YOUTUBE.packageName
    override val defaultSkipSeconds = 15
    override val prefersSkipOverNextPrev = true
    override val supportsMediaBrowserWake = false
}

class YouTubeMusicAdapter : MediaSourceAdapter {
    override val source = AudioSource.YOUTUBE_MUSIC
    override val packageName = AudioSource.YOUTUBE_MUSIC.packageName
    override val defaultSkipSeconds = 0
    override val prefersSkipOverNextPrev = false
    override val supportsMediaBrowserWake = true
}

class AppleMusicAdapter : MediaSourceAdapter {
    override val source = AudioSource.APPLE_MUSIC
    override val packageName = AudioSource.APPLE_MUSIC.packageName
    override val defaultSkipSeconds = 0
    override val prefersSkipOverNextPrev = false
    override val supportsMediaBrowserWake = true
}

class AmazonMusicAdapter : MediaSourceAdapter {
    override val source = AudioSource.AMAZON_MUSIC
    override val packageName = AudioSource.AMAZON_MUSIC.packageName
    override val defaultSkipSeconds = 0
    override val prefersSkipOverNextPrev = false
    override val supportsMediaBrowserWake = true
}

class AudibleAdapter : MediaSourceAdapter {
    override val source = AudioSource.AUDIBLE
    override val packageName = AudioSource.AUDIBLE.packageName
    override val defaultSkipSeconds = 30
    override val prefersSkipOverNextPrev = true
    override val supportsMediaBrowserWake = true
    override val preferNativeSkipAction = true
}

class LibbyAdapter : MediaSourceAdapter {
    override val source = AudioSource.LIBBY
    override val packageName = AudioSource.LIBBY.packageName
    override val defaultSkipSeconds = 15
    override val prefersSkipOverNextPrev = true
    override val supportsMediaBrowserWake = true
    override val preferNativeSkipAction = true
}

class GenericMediaSourceAdapter : MediaSourceAdapter {
    override val source = AudioSource.GENERIC
    override val packageName = ""
    override val defaultSkipSeconds = 15
    override val prefersSkipOverNextPrev = false
    override val supportsMediaBrowserWake = false
    override fun matchesPackage(pkg: String): Boolean = true
}

class MediaSourceAdapterRegistry(
    private val adapters: List<MediaSourceAdapter> = listOf(
        SpotifyAdapter(),
        YouTubeMusicAdapter(),
        YouTubeAdapter(),
        AppleMusicAdapter(),
        AmazonMusicAdapter(),
        AudibleAdapter(),
        LibbyAdapter(),
    ),
    private val fallback: MediaSourceAdapter = GenericMediaSourceAdapter(),
) {
    fun resolveForPackage(packageName: String?): MediaSourceAdapter {
        if (packageName.isNullOrBlank()) return fallback
        return adapters.firstOrNull { it.matchesPackage(packageName) } ?: fallback
    }

    fun resolveForSource(source: AudioSource): MediaSourceAdapter {
        return adapters.firstOrNull { it.source == source } ?: fallback
    }

    fun allKnownAdapters(): List<MediaSourceAdapter> = adapters
}
