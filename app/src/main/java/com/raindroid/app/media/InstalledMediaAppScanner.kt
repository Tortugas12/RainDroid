package com.raindroid.app.media

import android.content.Context
import android.content.Intent

data class InstalledMediaApp(
    val packageName: String,
    val displayName: String,
    val source: AudioSource,
    val isInstalled: Boolean,
    val isCustom: Boolean = false,
)

/**
 * Discovers installed media & audio apps on the device without requiring QUERY_ALL_PACKAGES.
 */
object InstalledMediaAppScanner {
    data class KnownMediaCatalogEntry(
        val packageName: String,
        val displayName: String,
        val source: AudioSource,
    )

    val catalog: List<KnownMediaCatalogEntry> = listOf(
        KnownMediaCatalogEntry("com.spotify.music", "Spotify", AudioSource.SPOTIFY),
        KnownMediaCatalogEntry("com.audible.application", "Audible", AudioSource.AUDIBLE),
        KnownMediaCatalogEntry("com.overdrive.mobile.android.libby", "Libby", AudioSource.LIBBY),
        KnownMediaCatalogEntry("com.google.android.apps.youtube.music", "YouTube Music", AudioSource.YOUTUBE_MUSIC),
        KnownMediaCatalogEntry("com.google.android.youtube", "YouTube", AudioSource.YOUTUBE),
        KnownMediaCatalogEntry("com.apple.android.music", "Apple Music", AudioSource.APPLE_MUSIC),
        KnownMediaCatalogEntry("com.amazon.mp3", "Amazon Music", AudioSource.AMAZON_MUSIC),
        KnownMediaCatalogEntry("com.aspiro.tidal", "TIDAL", AudioSource.GENERIC),
        KnownMediaCatalogEntry("com.qobuz.music", "Qobuz", AudioSource.GENERIC),
        KnownMediaCatalogEntry("in.krosbits.musicolet", "Musicolet", AudioSource.GENERIC),
    )

    fun scanInstalled(
        context: Context,
        customPackages: Set<String> = emptySet(),
        activePackages: Set<String> = emptySet(),
    ): List<InstalledMediaApp> {
        val pm = context.packageManager
        val discovered = LinkedHashMap<String, InstalledMediaApp>()

        // 1. Known catalog entries (check if launchable)
        catalog.forEach { entry ->
            val launchable = runCatching { pm.getLaunchIntentForPackage(entry.packageName) != null }.getOrDefault(false)
            if (launchable || entry.packageName in activePackages) {
                discovered[entry.packageName] = InstalledMediaApp(
                    packageName = entry.packageName,
                    displayName = entry.displayName,
                    source = entry.source,
                    isInstalled = launchable,
                )
            }
        }

        // 2. Discover any MediaBrowserService providers declared on device
        runCatching {
            val browserIntent = Intent("android.media.browse.MediaBrowserService")
            pm.queryIntentServices(browserIntent, 0).forEach { ri ->
                val pkg = ri.serviceInfo?.packageName ?: return@forEach
                if (pkg == context.packageName || discovered.containsKey(pkg)) return@forEach
                val label = runCatching {
                    val info = pm.getApplicationInfo(pkg, 0)
                    pm.getApplicationLabel(info).toString()
                }.getOrDefault(pkg)
                discovered[pkg] = InstalledMediaApp(
                    packageName = pkg,
                    displayName = label,
                    source = AudioSource.fromPackageName(pkg),
                    isInstalled = true,
                )
            }
        }

        // 3. User-added custom media apps & active session packages
        (customPackages + activePackages).forEach { pkg ->
            if (pkg.isBlank() || pkg == context.packageName || discovered.containsKey(pkg)) return@forEach
            val launchable = runCatching { pm.getLaunchIntentForPackage(pkg) != null }.getOrDefault(false)
            val label = runCatching {
                val info = pm.getApplicationInfo(pkg, 0)
                pm.getApplicationLabel(info).toString()
            }.getOrDefault(pkg.substringAfterLast('.'))
            discovered[pkg] = InstalledMediaApp(
                packageName = pkg,
                displayName = label,
                source = AudioSource.fromPackageName(pkg),
                isInstalled = launchable,
                isCustom = pkg in customPackages,
            )
        }

        return discovered.values.toList()
    }
}
