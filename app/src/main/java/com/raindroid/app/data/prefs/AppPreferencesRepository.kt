package com.raindroid.app.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.raindroid.app.core.design.BuiltInSkinPacks
import com.raindroid.app.core.design.SurfaceStyle
import com.raindroid.app.core.design.ThemePresetId
import com.raindroid.app.core.design.ThemeTokens
import com.raindroid.app.media.MediaTrackState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.rainDroidDataStore: DataStore<Preferences> by preferencesDataStore(name = "raindroid_prefs")

@Serializable
enum class NotificationFilterMode {
    ALLOW_ALL_EXCEPT_BLOCKED,
    ONLY_ALLOWED,
}

@Serializable
data class AppPreferencesSnapshot(
    // Domain 1: Appearance & Skin Studio
    val themePresetId: ThemePresetId = ThemePresetId.FOLLOW_SYSTEM,
    val globalSurfaceStyle: SurfaceStyle = SurfaceStyle.FROSTED_GLASS,
    val customThemeTokens: ThemeTokens = BuiltInSkinPacks.systemDarkTokens,
    val activeSkinPackId: String = BuiltInSkinPacks.frostedGlassDeck.id,

    // Domain 2: Media & Audio
    val preferredMediaSources: List<String> = listOf("SPOTIFY", "YOUTUBE_MUSIC", "AUDIBLE", "YOUTUBE"),
    val customMediaPackages: Set<String> = emptySet(),
    val pinnedMediaPackages: List<String> = emptyList(),
    val hiddenMediaPackages: Set<String> = emptySet(),
    val mediaSkipIntervalSeconds: Int = 0, // 0 = Per-App default
    val enableMediaShuffle: Boolean = true,
    val enableMediaLike: Boolean = true,
    val sleepTimerPresetMinutes: List<Int> = listOf(10, 15, 30, 45, 60),
    val sleepTimerEndEpochMs: Long = 0L,
    val lastMediaTrackJson: String = "",
    val lastTrackBySourceJson: String = "{}",

    // Domain 3: Clock, Weather & Calendar + Focus Timer
    val use24HourClock: Boolean = false,
    val clockStyle: String = "BOLD_STACKED",
    val weatherEnabled: Boolean = true,
    val weatherUseCelsius: Boolean = false,
    val weatherLocationLabel: String = "San Francisco, CA",
    val weatherLatitude: Double = 37.7749,
    val weatherLongitude: Double = -122.4194,
    val weatherUseDeviceLocation: Boolean = false,
    val weatherCachedJson: String = "",
    val weatherLastSyncEpochMs: Long = 0L,
    val weatherLastError: String = "",
    val visibleCalendarIds: Set<String> = emptySet(),
    val focusTimerRunning: Boolean = false,
    val focusTimerEndEpochMs: Long = 0L,
    val focusTimerDurationSeconds: Int = 25 * 60,
    val focusTimerRemainingSeconds: Int = 25 * 60,

    // Domain 4: Notifications & Privacy
    val privacyModeEnabled: Boolean = false,
    val notificationFilterMode: NotificationFilterMode = NotificationFilterMode.ALLOW_ALL_EXCEPT_BLOCKED,
    val notificationFilterPackages: Set<String> = emptySet(),

    // Domain 5: Backup, Permissions, Pinning & Smart Decks
    val periodicSyncIntervalMinutes: Int = 30,
    val lastPeriodicSyncEpochMs: Long = 0L,
    val onboardingCompleted: Boolean = false,
    val pendingPinDesignId: String = "",
    val pendingPinTimestampMs: Long = 0L,
    val activeSmartDeckProfileId: String = "default",
    val smartDecksAutoSwitchEnabled: Boolean = false,
)

/**
 * Pure JSON codec for persisting and restoring global & per-source last-played MediaTrackState.
 */
object MediaPersistenceCodec {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun encodeTrack(track: MediaTrackState): String =
        json.encodeToString(track.copy(isPlaying = false, hasActiveSession = false))

    fun decodeTrack(raw: String): MediaTrackState? {
        if (raw.isBlank()) return null
        return runCatching { json.decodeFromString<MediaTrackState>(raw) }.getOrNull()
    }

    fun encodePerSourceMap(map: Map<String, MediaTrackState>): String {
        val sanitized = map.mapValues { (_, v) -> v.copy(isPlaying = false, hasActiveSession = false) }
        return json.encodeToString(sanitized)
    }

    fun decodePerSourceMap(raw: String): Map<String, MediaTrackState> {
        if (raw.isBlank()) return emptyMap()
        return runCatching { json.decodeFromString<Map<String, MediaTrackState>>(raw) }.getOrDefault(emptyMap())
    }
}

class AppPreferencesRepository(
    context: Context,
) {
    private val dataStore = context.applicationContext.rainDroidDataStore
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private object Keys {
        val THEME_PRESET = stringPreferencesKey("theme_preset")
        val GLOBAL_SURFACE = stringPreferencesKey("global_surface")
        val CUSTOM_TOKENS = stringPreferencesKey("custom_tokens")
        val ACTIVE_SKIN_PACK = stringPreferencesKey("active_skin_pack")

        val PREFERRED_MEDIA_SOURCES = stringPreferencesKey("preferred_media_sources")
        val CUSTOM_MEDIA_PACKAGES = stringSetPreferencesKey("custom_media_packages")
        val PINNED_MEDIA_PACKAGES = stringPreferencesKey("pinned_media_packages")
        val HIDDEN_MEDIA_PACKAGES = stringSetPreferencesKey("hidden_media_packages")
        val MEDIA_SKIP_INTERVAL = intPreferencesKey("media_skip_interval")
        val ENABLE_SHUFFLE = booleanPreferencesKey("enable_shuffle")
        val ENABLE_LIKE = booleanPreferencesKey("enable_like")
        val SLEEP_END_EPOCH = longPreferencesKey("sleep_end_epoch")
        val LAST_MEDIA_TRACK_JSON = stringPreferencesKey("last_media_track_json")
        val LAST_TRACK_BY_SOURCE_JSON = stringPreferencesKey("last_track_by_source_json")

        val USE_24H_CLOCK = booleanPreferencesKey("use_24h_clock")
        val CLOCK_STYLE = stringPreferencesKey("clock_style")
        val WEATHER_ENABLED = booleanPreferencesKey("weather_enabled")
        val WEATHER_CELSIUS = booleanPreferencesKey("weather_celsius")
        val WEATHER_LABEL = stringPreferencesKey("weather_label")
        val WEATHER_LAT = doublePreferencesKey("weather_lat")
        val WEATHER_LON = doublePreferencesKey("weather_lon")
        val WEATHER_USE_LOCATION = booleanPreferencesKey("weather_use_location")
        val WEATHER_CACHED_JSON = stringPreferencesKey("weather_cached_json")
        val WEATHER_LAST_SYNC = longPreferencesKey("weather_last_sync")
        val WEATHER_LAST_ERROR = stringPreferencesKey("weather_last_error")
        val VISIBLE_CALENDARS = stringSetPreferencesKey("visible_calendars")
        val FOCUS_TIMER_RUNNING = booleanPreferencesKey("focus_timer_running")
        val FOCUS_TIMER_END_MS = longPreferencesKey("focus_timer_end_ms")
        val FOCUS_TIMER_DURATION_SEC = intPreferencesKey("focus_timer_duration_sec")
        val FOCUS_TIMER_REMAINING_SEC = intPreferencesKey("focus_timer_remaining_sec")

        val PRIVACY_MODE = booleanPreferencesKey("privacy_mode")
        val NOTIF_FILTER_MODE = stringPreferencesKey("notif_filter_mode")
        val NOTIF_FILTER_PACKAGES = stringSetPreferencesKey("notif_filter_packages")

        val PERIODIC_SYNC_MIN = intPreferencesKey("periodic_sync_min")
        val LAST_PERIODIC_SYNC = longPreferencesKey("last_periodic_sync")
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val PENDING_PIN_DESIGN_ID = stringPreferencesKey("pending_pin_design_id")
        val PENDING_PIN_TIMESTAMP_MS = longPreferencesKey("pending_pin_timestamp_ms")
        val ACTIVE_SMART_DECK_PROFILE_ID = stringPreferencesKey("active_smart_deck_profile_id")
        val SMART_DECKS_AUTO_SWITCH = booleanPreferencesKey("smart_decks_auto_switch")
    }

    val preferencesFlow: Flow<AppPreferencesSnapshot> = dataStore.data.map { prefs ->
        decode(prefs)
    }

    suspend fun snapshot(): AppPreferencesSnapshot = preferencesFlow.first()

    suspend fun update(transform: (AppPreferencesSnapshot) -> AppPreferencesSnapshot) {
        dataStore.edit { prefs ->
            val current = decode(prefs)
            val updated = transform(current)
            encode(prefs, updated)
        }
    }

    suspend fun persistLastPlayedMedia(
        globalLast: MediaTrackState,
        bySource: Map<String, MediaTrackState>,
    ) {
        update { cur ->
            cur.copy(
                lastMediaTrackJson = MediaPersistenceCodec.encodeTrack(globalLast),
                lastTrackBySourceJson = MediaPersistenceCodec.encodePerSourceMap(bySource),
            )
        }
    }

    suspend fun setPendingPinDesign(designId: String, timestampMs: Long = System.currentTimeMillis()) {
        update { cur ->
            cur.copy(
                pendingPinDesignId = designId,
                pendingPinTimestampMs = timestampMs,
            )
        }
    }

    suspend fun clearPendingPinDesign() {
        update { cur ->
            cur.copy(
                pendingPinDesignId = "",
                pendingPinTimestampMs = 0L,
            )
        }
    }

    suspend fun restoreFromSnapshot(snapshot: AppPreferencesSnapshot) {
        dataStore.edit { prefs ->
            encode(prefs, snapshot)
        }
    }

    private fun decode(prefs: Preferences): AppPreferencesSnapshot {
        val preset = prefs[Keys.THEME_PRESET]
            ?.let { runCatching { ThemePresetId.valueOf(it) }.getOrNull() }
            ?: ThemePresetId.FOLLOW_SYSTEM
        val surface = prefs[Keys.GLOBAL_SURFACE]
            ?.let { runCatching { SurfaceStyle.valueOf(it) }.getOrNull() }
            ?: SurfaceStyle.FROSTED_GLASS
        val customTokens = prefs[Keys.CUSTOM_TOKENS]
            ?.let { runCatching { json.decodeFromString<ThemeTokens>(it) }.getOrNull() }
            ?: BuiltInSkinPacks.systemDarkTokens
        val mediaSources = prefs[Keys.PREFERRED_MEDIA_SOURCES]
            ?.split(",")
            ?.filter { it.isNotBlank() }
            ?: listOf("SPOTIFY", "YOUTUBE_MUSIC", "AUDIBLE", "YOUTUBE")
        val pinnedMedia = prefs[Keys.PINNED_MEDIA_PACKAGES]
            ?.split(",")
            ?.filter { it.isNotBlank() }
            ?: emptyList()
        val filterMode = prefs[Keys.NOTIF_FILTER_MODE]
            ?.let { runCatching { NotificationFilterMode.valueOf(it) }.getOrNull() }
            ?: NotificationFilterMode.ALLOW_ALL_EXCEPT_BLOCKED

        return AppPreferencesSnapshot(
            themePresetId = preset,
            globalSurfaceStyle = surface,
            customThemeTokens = customTokens,
            activeSkinPackId = prefs[Keys.ACTIVE_SKIN_PACK] ?: BuiltInSkinPacks.frostedGlassDeck.id,
            preferredMediaSources = mediaSources,
            customMediaPackages = prefs[Keys.CUSTOM_MEDIA_PACKAGES] ?: emptySet(),
            pinnedMediaPackages = pinnedMedia,
            hiddenMediaPackages = prefs[Keys.HIDDEN_MEDIA_PACKAGES] ?: emptySet(),
            mediaSkipIntervalSeconds = prefs[Keys.MEDIA_SKIP_INTERVAL] ?: 0,
            enableMediaShuffle = prefs[Keys.ENABLE_SHUFFLE] ?: true,
            enableMediaLike = prefs[Keys.ENABLE_LIKE] ?: true,
            sleepTimerEndEpochMs = prefs[Keys.SLEEP_END_EPOCH] ?: 0L,
            lastMediaTrackJson = prefs[Keys.LAST_MEDIA_TRACK_JSON] ?: "",
            lastTrackBySourceJson = prefs[Keys.LAST_TRACK_BY_SOURCE_JSON] ?: "{}",
            use24HourClock = prefs[Keys.USE_24H_CLOCK] ?: false,
            clockStyle = prefs[Keys.CLOCK_STYLE] ?: "BOLD_STACKED",
            weatherEnabled = prefs[Keys.WEATHER_ENABLED] ?: true,
            weatherUseCelsius = prefs[Keys.WEATHER_CELSIUS] ?: false,
            weatherLocationLabel = prefs[Keys.WEATHER_LABEL] ?: "San Francisco, CA",
            weatherLatitude = prefs[Keys.WEATHER_LAT] ?: 37.7749,
            weatherLongitude = prefs[Keys.WEATHER_LON] ?: -122.4194,
            weatherUseDeviceLocation = prefs[Keys.WEATHER_USE_LOCATION] ?: false,
            weatherCachedJson = prefs[Keys.WEATHER_CACHED_JSON] ?: "",
            weatherLastSyncEpochMs = prefs[Keys.WEATHER_LAST_SYNC] ?: 0L,
            weatherLastError = prefs[Keys.WEATHER_LAST_ERROR] ?: "",
            visibleCalendarIds = prefs[Keys.VISIBLE_CALENDARS] ?: emptySet(),
            focusTimerRunning = prefs[Keys.FOCUS_TIMER_RUNNING] ?: false,
            focusTimerEndEpochMs = prefs[Keys.FOCUS_TIMER_END_MS] ?: 0L,
            focusTimerDurationSeconds = prefs[Keys.FOCUS_TIMER_DURATION_SEC] ?: (25 * 60),
            focusTimerRemainingSeconds = prefs[Keys.FOCUS_TIMER_REMAINING_SEC] ?: (25 * 60),
            privacyModeEnabled = prefs[Keys.PRIVACY_MODE] ?: false,
            notificationFilterMode = filterMode,
            notificationFilterPackages = prefs[Keys.NOTIF_FILTER_PACKAGES] ?: emptySet(),
            periodicSyncIntervalMinutes = prefs[Keys.PERIODIC_SYNC_MIN] ?: 30,
            lastPeriodicSyncEpochMs = prefs[Keys.LAST_PERIODIC_SYNC] ?: 0L,
            onboardingCompleted = prefs[Keys.ONBOARDING_DONE] ?: false,
            pendingPinDesignId = prefs[Keys.PENDING_PIN_DESIGN_ID] ?: "",
            pendingPinTimestampMs = prefs[Keys.PENDING_PIN_TIMESTAMP_MS] ?: 0L,
            activeSmartDeckProfileId = prefs[Keys.ACTIVE_SMART_DECK_PROFILE_ID] ?: "default",
            smartDecksAutoSwitchEnabled = prefs[Keys.SMART_DECKS_AUTO_SWITCH] ?: false,
        )
    }

    private fun encode(
        prefs: androidx.datastore.preferences.core.MutablePreferences,
        s: AppPreferencesSnapshot,
    ) {
        prefs[Keys.THEME_PRESET] = s.themePresetId.name
        prefs[Keys.GLOBAL_SURFACE] = s.globalSurfaceStyle.name
        prefs[Keys.CUSTOM_TOKENS] = json.encodeToString(s.customThemeTokens)
        prefs[Keys.ACTIVE_SKIN_PACK] = s.activeSkinPackId
        prefs[Keys.PREFERRED_MEDIA_SOURCES] = s.preferredMediaSources.joinToString(",")
        prefs[Keys.CUSTOM_MEDIA_PACKAGES] = s.customMediaPackages
        prefs[Keys.PINNED_MEDIA_PACKAGES] = s.pinnedMediaPackages.joinToString(",")
        prefs[Keys.HIDDEN_MEDIA_PACKAGES] = s.hiddenMediaPackages
        prefs[Keys.MEDIA_SKIP_INTERVAL] = s.mediaSkipIntervalSeconds
        prefs[Keys.ENABLE_SHUFFLE] = s.enableMediaShuffle
        prefs[Keys.ENABLE_LIKE] = s.enableMediaLike
        prefs[Keys.SLEEP_END_EPOCH] = s.sleepTimerEndEpochMs
        prefs[Keys.LAST_MEDIA_TRACK_JSON] = s.lastMediaTrackJson
        prefs[Keys.LAST_TRACK_BY_SOURCE_JSON] = s.lastTrackBySourceJson
        prefs[Keys.USE_24H_CLOCK] = s.use24HourClock
        prefs[Keys.CLOCK_STYLE] = s.clockStyle
        prefs[Keys.WEATHER_ENABLED] = s.weatherEnabled
        prefs[Keys.WEATHER_CELSIUS] = s.weatherUseCelsius
        prefs[Keys.WEATHER_LABEL] = s.weatherLocationLabel
        prefs[Keys.WEATHER_LAT] = s.weatherLatitude
        prefs[Keys.WEATHER_LON] = s.weatherLongitude
        prefs[Keys.WEATHER_USE_LOCATION] = s.weatherUseDeviceLocation
        prefs[Keys.WEATHER_CACHED_JSON] = s.weatherCachedJson
        prefs[Keys.WEATHER_LAST_SYNC] = s.weatherLastSyncEpochMs
        prefs[Keys.WEATHER_LAST_ERROR] = s.weatherLastError
        prefs[Keys.VISIBLE_CALENDARS] = s.visibleCalendarIds
        prefs[Keys.FOCUS_TIMER_RUNNING] = s.focusTimerRunning
        prefs[Keys.FOCUS_TIMER_END_MS] = s.focusTimerEndEpochMs
        prefs[Keys.FOCUS_TIMER_DURATION_SEC] = s.focusTimerDurationSeconds
        prefs[Keys.FOCUS_TIMER_REMAINING_SEC] = s.focusTimerRemainingSeconds
        prefs[Keys.PRIVACY_MODE] = s.privacyModeEnabled
        prefs[Keys.NOTIF_FILTER_MODE] = s.notificationFilterMode.name
        prefs[Keys.NOTIF_FILTER_PACKAGES] = s.notificationFilterPackages
        prefs[Keys.PERIODIC_SYNC_MIN] = s.periodicSyncIntervalMinutes
        prefs[Keys.LAST_PERIODIC_SYNC] = s.lastPeriodicSyncEpochMs
        prefs[Keys.ONBOARDING_DONE] = s.onboardingCompleted
        prefs[Keys.PENDING_PIN_DESIGN_ID] = s.pendingPinDesignId
        prefs[Keys.PENDING_PIN_TIMESTAMP_MS] = s.pendingPinTimestampMs
        prefs[Keys.ACTIVE_SMART_DECK_PROFILE_ID] = s.activeSmartDeckProfileId
        prefs[Keys.SMART_DECKS_AUTO_SWITCH] = s.smartDecksAutoSwitchEnabled
    }
}
