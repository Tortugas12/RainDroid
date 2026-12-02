package com.raindroid.app.media

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo

data class InstalledMediaApp(
    val packageName: String,
    val displayName: String,
    val source: AudioSource,
    val isInstalled: Boolean,
    val isCustom: Boolean = false,
)

/**
 * Discovers installed media & audio apps on the device without requiring QUERY_ALL_PACKAGES.
 * Enforces:
 * 1) Strict system/non-media denylist (Bluetooth, Google app, Interpreter, Cx File Explorer, TikTok, etc.)
 *    plus excluding FLAG_SYSTEM apps not on the curated known media allowlist.
 * 2) Curated 24-app known media allowlist.
 * 3) User overrides: ordered [pinnedMediaPackages] and excluded [hiddenMediaPackages].
 */
object InstalledMediaAppScanner {
    data class KnownMediaCatalogEntry(
        val packageName: String,
        val displayName: String,
        val source: AudioSource,
    )

    val deniedPackages: Set<String> = setOf(
        "com.android.bluetooth",
        "com.google.android.googlequicksearchbox",
        "com.google.android.apps.translate",
        "com.cxinventor.file.explorer",
        "com.zhiliaoapp.musically",
        "com.ss.android.ugc.trill",
        "com.android.settings",
        "com.android.systemui",
        "com.android.telecom",
        "com.android.phone",
        "com.android.server.telecom",
        "com.google.android.tts",
        "com.google.android.gms",
        "com.android.chrome",
        "com.android.vending",
    )

    val catalog: List<KnownMediaCatalogEntry> = listOf(
        KnownMediaCatalogEntry("com.spotify.music", "Spotify", AudioSource.SPOTIFY),
        KnownMediaCatalogEntry("com.google.android.apps.youtube.music", "YouTube Music", AudioSource.YOUTUBE_MUSIC),
        KnownMediaCatalogEntry("com.google.android.youtube", "YouTube", AudioSource.YOUTUBE),
        KnownMediaCatalogEntry("com.apple.android.music", "Apple Music", AudioSource.APPLE_MUSIC),
        KnownMediaCatalogEntry("com.amazon.mp3", "Amazon Music", AudioSource.AMAZON_MUSIC),
        KnownMediaCatalogEntry("com.audible.application", "Audible", AudioSource.AUDIBLE),
        KnownMediaCatalogEntry("com.overdrive.mobile.android.libby", "Libby", AudioSource.LIBBY),
        KnownMediaCatalogEntry("au.com.shiftyjelly.pocketcasts", "Pocket Casts", AudioSource.GENERIC),
        KnownMediaCatalogEntry("com.aspiro.tidal", "TIDAL", AudioSource.GENERIC),
        KnownMediaCatalogEntry("com.soundcloud.android", "SoundCloud", AudioSource.GENERIC),
        KnownMediaCatalogEntry("tv.plex.labs.plexamp", "Plexamp", AudioSource.GENERIC),
        KnownMediaCatalogEntry("com.maxmpz.audioplayer", "Poweramp", AudioSource.GENERIC),
        KnownMediaCatalogEntry("org.videolan.vlc", "VLC", AudioSource.GENERIC),
        KnownMediaCatalogEntry("app.symfonik.music.player", "Symfonium", AudioSource.GENERIC),
        KnownMediaCatalogEntry("com.pandora.android", "Pandora", AudioSource.GENERIC),
        KnownMediaCatalogEntry("com.sirius", "SiriusXM", AudioSource.GENERIC),
        KnownMediaCatalogEntry("com.bandcamp.android", "Bandcamp", AudioSource.GENERIC),
        KnownMediaCatalogEntry("de.danoeh.antennapod", "AntennaPod", AudioSource.GENERIC),
        KnownMediaCatalogEntry("com.bambuna.podcastaddict", "Podcast Addict", AudioSource.GENERIC),
        KnownMediaCatalogEntry("deezer.android.app", "Deezer", AudioSource.GENERIC),
        KnownMediaCatalogEntry("com.qobuz.music", "Qobuz", AudioSource.GENERIC),
        KnownMediaCatalogEntry("org.jellyfin.mobile", "Jellyfin", AudioSource.GENERIC),
        KnownMediaCatalogEntry("com.unicornsonlsd.finamp", "Finamp", AudioSource.GENERIC),
        KnownMediaCatalogEntry("in.krosbits.musicolet", "Musicolet", AudioSource.GENERIC),
        KnownMediaCatalogEntry("com.google.android.apps.books", "Google Play Books", AudioSource.GENERIC),
    )

    val knownAllowlistPackages: Set<String> = catalog.map { it.packageName }.toSet()

    /**
     * Pure predicate determining whether an auto-detected package should be surfaced in Media Sources.
     * Explicit user-pinned packages bypass system/denylist filtering unless explicitly hidden.
     */
    fun isPackageAllowed(
        packageName: String,
        isSystemApp: Boolean,
        hiddenPackages: Set<String> = emptySet(),
        pinnedPackages: List<String> = emptyList(),
        ownPackageName: String = "com.raindroid.app",
    ): Boolean {
        if (packageName.isBlank() || packageName == ownPackageName) return false
        if (packageName in hiddenPackages) return false
        if (packageName in pinnedPackages) return true
        if (packageName in deniedPackages) return false
        if (isSystemApp && packageName !in knownAllowlistPackages) return false
        return true
    }

    /**
     * Pure ordering helper: user-ordered [pinnedPackages] appear first in their exact order,
     * followed by remaining allowed apps in catalog/discovery order.
     */
    fun applyUserOrdering(
        discovered: List<InstalledMediaApp>,
        pinnedPackages: List<String>,
        hiddenPackages: Set<String>,
    ): List<InstalledMediaApp> {
        val visible = discovered.filter { it.packageName !in hiddenPackages }
        if (pinnedPackages.isEmpty()) return visible
        val byPkg = visible.associateBy { it.packageName }
        val ordered = mutableListOf<InstalledMediaApp>()
        pinnedPackages.forEach { pkg ->
            byPkg[pkg]?.let { ordered += it.copy(isCustom = true) }
        }
        visible.forEach { app ->
            if (app.packageName !in pinnedPackages) {
                ordered += app
            }
        }
        return ordered
    }

    fun scanInstalled(
        context: Context,
        customPackages: Set<String> = emptySet(),
        activePackages: Set<String> = emptySet(),
        pinnedPackages: List<String> = emptyList(),
        hiddenPackages: Set<String> = emptySet(),
    ): List<InstalledMediaApp> {
        val pm = context.packageManager
        val discovered = LinkedHashMap<String, InstalledMediaApp>()
        val ownPkg = context.packageName
        val allPinned = (pinnedPackages + customPackages).distinct()

        // 1. Curated known media allowlist (check if launchable or actively playing)
        catalog.forEach { entry ->
            if (entry.packageName in hiddenPackages) return@forEach
            val launchable = runCatching { pm.getLaunchIntentForPackage(entry.packageName) != null }.getOrDefault(false)
            if (launchable || entry.packageName in activePackages || entry.packageName in allPinned) {
                discovered[entry.packageName] = InstalledMediaApp(
                    packageName = entry.packageName,
                    displayName = entry.displayName,
                    source = entry.source,
                    isInstalled = launchable,
                    isCustom = entry.packageName in allPinned,
                )
            }
        }

        // 2. Filtered MediaBrowserService discovery (strictly excludes junk/system non-media apps)
        runCatching {
            val browserIntent = Intent("android.media.browse.MediaBrowserService")
            pm.queryIntentServices(browserIntent, 0).forEach { ri ->
                val pkg = ri.serviceInfo?.packageName ?: return@forEach
                if (discovered.containsKey(pkg)) return@forEach
                val appInfo = runCatching { pm.getApplicationInfo(pkg, 0) }.getOrNull()
                val isSystem = appInfo != null && (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                if (!isPackageAllowed(pkg, isSystem, hiddenPackages, allPinned, ownPkg)) return@forEach
                val launchable = runCatching { pm.getLaunchIntentForPackage(pkg) != null }.getOrDefault(false)
                if (!launchable && pkg !in activePackages) return@forEach
                val label = appInfo?.let { runCatching { pm.getApplicationLabel(it).toString() }.getOrNull() }
                    ?.takeIf { it.isNotBlank() } ?: pkg
                discovered[pkg] = InstalledMediaApp(
                    packageName = pkg,
                    displayName = label,
                    source = AudioSource.fromPackageName(pkg),
                    isInstalled = launchable,
                )
            }
        }

        // 3. Explicit user-pinned & active session packages (still respecting hidden & denylist for active)
        (allPinned + activePackages).forEach { pkg ->
            if (pkg.isBlank() || pkg == ownPkg || discovered.containsKey(pkg)) return@forEach
            if (pkg in hiddenPackages) return@forEach
            val isPinned = pkg in allPinned
            val appInfo = runCatching { pm.getApplicationInfo(pkg, 0) }.getOrNull()
            val isSystem = appInfo != null && (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            if (!isPinned && !isPackageAllowed(pkg, isSystem, hiddenPackages, allPinned, ownPkg)) return@forEach

            val launchable = runCatching { pm.getLaunchIntentForPackage(pkg) != null }.getOrDefault(false)
            val label = catalog.firstOrNull { it.packageName == pkg }?.displayName
                ?: appInfo?.let { runCatching { pm.getApplicationLabel(it).toString() }.getOrNull() }
                    ?.takeIf { it.isNotBlank() }
                ?: pkg.substringAfterLast('.')
            discovered[pkg] = InstalledMediaApp(
                packageName = pkg,
                displayName = label,
                source = AudioSource.fromPackageName(pkg),
                isInstalled = launchable,
                isCustom = isPinned,
            )
        }

        return applyUserOrdering(
            discovered = discovered.values.toList(),
            pinnedPackages = allPinned,
            hiddenPackages = hiddenPackages,
        )
    }
}
