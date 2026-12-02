package com.raindroid.app.core.decks

import android.content.Context
import android.content.res.Configuration
import android.hardware.display.DisplayManager
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Display
import com.raindroid.app.core.design.BuiltInSkinPacks
import com.raindroid.app.core.design.BuiltInWidgetTemplates
import com.raindroid.app.core.design.ThemePresetId
import com.raindroid.app.core.design.WallpaperChameleonExtractor
import com.raindroid.app.data.db.SmartDeckProfileDao
import com.raindroid.app.data.db.SmartDeckProfileEntity
import com.raindroid.app.data.db.SmartDeckTriggerType
import com.raindroid.app.data.prefs.AppPreferencesRepository
import com.raindroid.app.widget.WidgetConfigRepository
import com.raindroid.app.widget.WidgetSyncCoordinator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import java.time.LocalTime

/**
 * Context-aware Smart Decks engine (Phase 3.2):
 * Evaluates Time Window, Bluetooth Audio (via AudioManager.registerAudioDeviceCallback), and
 * Desktop / External Display triggers to automatically or manually switch active widget profiles.
 */
class SmartDeckEngine(
    private val context: Context,
    private val profileDao: SmartDeckProfileDao,
    private val preferencesRepository: AppPreferencesRepository,
    private val widgetConfigRepository: WidgetConfigRepository,
    private val widgetSyncCoordinator: WidgetSyncCoordinator,
) {
    private val appCtx = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mainHandler = Handler(Looper.getMainLooper())
    private var observersStarted = false

    val profilesFlow: Flow<List<SmartDeckProfileEntity>> = profileDao.observeAll()

    private val audioDeviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            evaluateNow("audio_device_added")
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            evaluateNow("audio_device_removed")
        }
    }

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = evaluateNow("display_added")
        override fun onDisplayRemoved(displayId: Int) = evaluateNow("display_removed")
        override fun onDisplayChanged(displayId: Int) = Unit
    }

    suspend fun ensureDefaultProfilesSeeded() {
        if (profileDao.getAll().isNotEmpty()) return
        val now = System.currentTimeMillis()
        val defaults = listOf(
            SmartDeckProfileEntity(
                profileId = "default",
                name = "Default",
                description = "Balanced everyday HUD layout & system-adaptive theme",
                targetDesignId = BuiltInWidgetTemplates.frostedGlassCommandDesk.designId,
                themePresetId = ThemePresetId.FOLLOW_SYSTEM.name,
                triggerType = SmartDeckTriggerType.MANUAL.name,
                priority = 0,
                enabled = true,
                updatedAtEpochMs = now,
            ),
            SmartDeckProfileEntity(
                profileId = "work_desk",
                name = "Work / Desk",
                description = "Auto-activates on external display / desktop mode",
                targetDesignId = BuiltInWidgetTemplates.focusProductivityDeck.designId,
                themePresetId = ThemePresetId.STUDIO_PAPER.name,
                triggerType = SmartDeckTriggerType.DESKTOP_MODE.name,
                timeStartMinuteOfDay = 9 * 60,
                timeEndMinuteOfDay = 17 * 60,
                priority = 30,
                enabled = true,
                updatedAtEpochMs = now,
            ),
            SmartDeckProfileEntity(
                profileId = "commute_audio",
                name = "Commute / Audio",
                description = "Auto-activates when Bluetooth headphones or car audio connects",
                targetDesignId = BuiltInWidgetTemplates.mediaAudioStrip.designId,
                themePresetId = ThemePresetId.ALBUM_ADAPTIVE.name,
                triggerType = SmartDeckTriggerType.BLUETOOTH_AUDIO.name,
                priority = 40,
                enabled = true,
                updatedAtEpochMs = now,
            ),
            SmartDeckProfileEntity(
                profileId = "night_winddown",
                name = "Night / Wind-Down",
                description = "Quiet dark Obsidian HUD between 22:00 and 06:30",
                targetDesignId = BuiltInWidgetTemplates.minimalEditorialClock.designId,
                themePresetId = ThemePresetId.OBSIDIAN_HUD.name,
                triggerType = SmartDeckTriggerType.TIME_WINDOW.name,
                timeStartMinuteOfDay = 22 * 60,
                timeEndMinuteOfDay = 6 * 60 + 30,
                priority = 20,
                enabled = true,
                updatedAtEpochMs = now,
            ),
        )
        profileDao.upsertAll(defaults)
    }

    fun startContextObservers() {
        if (observersStarted) return
        observersStarted = true
        runCatching {
            val audioManager = appCtx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            audioManager?.registerAudioDeviceCallback(audioDeviceCallback, mainHandler)
        }
        runCatching {
            val displayManager = appCtx.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
            displayManager?.registerDisplayListener(displayListener, mainHandler)
        }
        evaluateNow("startup")
    }

    suspend fun getAllProfiles(): List<SmartDeckProfileEntity> = profileDao.getAll()

    suspend fun saveProfile(profile: SmartDeckProfileEntity) {
        profileDao.upsert(profile.copy(updatedAtEpochMs = System.currentTimeMillis()))
    }

    fun evaluateNow(reason: String) {
        scope.launch {
            evaluateAndApplyIfEnabled(reason)
        }
    }

    suspend fun evaluateAndApplyIfEnabled(reason: String): SmartDeckProfileEntity? {
        val prefs = preferencesRepository.snapshot()
        if (!prefs.smartDecksAutoSwitchEnabled) return null

        val profiles = profileDao.getAll()
        if (profiles.isEmpty()) return null

        val now = LocalTime.now()
        val minuteOfDay = now.hour * 60 + now.minute
        val btDevices = queryConnectedBluetoothAudioDevices()
        val isDesktop = isDesktopOrExternalDisplayActive()

        val matched = evaluateMatchingProfile(
            profiles = profiles,
            nowMinuteOfDay = minuteOfDay,
            isBluetoothAudioConnected = btDevices.isNotEmpty(),
            connectedBluetoothNames = btDevices,
            isDesktopOrExternalDisplay = isDesktop,
        ) ?: profiles.firstOrNull { it.profileId == "default" } ?: return null

        if (matched.profileId != prefs.activeSmartDeckProfileId) {
            activateProfile(matched.profileId, reason = "auto_$reason")
            return matched
        }
        return null
    }

    suspend fun activateProfile(profileId: String, reason: String = "manual_switch"): Boolean {
        val profile = profileDao.getById(profileId) ?: return false
        val preset = runCatching { ThemePresetId.valueOf(profile.themePresetId) }
            .getOrDefault(ThemePresetId.FOLLOW_SYSTEM)

        preferencesRepository.update { cur ->
            cur.copy(
                activeSmartDeckProfileId = profile.profileId,
                themePresetId = preset,
            )
        }

        val prefs = preferencesRepository.snapshot()
        val isNight = (appCtx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        val wallpaperTokens = if (preset == ThemePresetId.WALLPAPER_CHAMELEON) {
            WallpaperChameleonExtractor.extractTokens(appCtx, isNight)
        } else {
            null
        }
        val resolvedTokens = BuiltInSkinPacks.resolveTokens(
            presetId = preset,
            isSystemDark = isNight,
            customTokens = prefs.customThemeTokens,
            wallpaperTokens = wallpaperTokens,
        )
        widgetConfigRepository.applyThemeToAllWidgets(
            tokens = resolvedTokens,
            surfaceStyle = prefs.globalSurfaceStyle,
        )
        widgetSyncCoordinator.refreshAllWidgetsNow("smart_deck_${profile.profileId}_$reason")
        return true
    }

    private fun queryConnectedBluetoothAudioDevices(): List<String> {
        val audioManager = appCtx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return emptyList()
        val outputs = runCatching { audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS) }
            .getOrDefault(emptyArray())
        return outputs.filter { info ->
            val type = info.type
            type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    (type == AudioDeviceInfo.TYPE_BLE_HEADSET || type == AudioDeviceInfo.TYPE_BLE_SPEAKER))
        }.map { it.productName?.toString().orEmpty() }
    }

    private fun isDesktopOrExternalDisplayActive(): Boolean {
        val displayManager = appCtx.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        val hasExternalDisplay = runCatching {
            displayManager?.displays?.any { it.displayId != Display.DEFAULT_DISPLAY } == true
        }.getOrDefault(false)
        val uiModeType = appCtx.resources.configuration.uiMode and Configuration.UI_MODE_TYPE_MASK
        val isDeskMode = uiModeType == Configuration.UI_MODE_TYPE_DESK
        val swDp = appCtx.resources.configuration.smallestScreenWidthDp
        return hasExternalDisplay || isDeskMode || swDp >= 840
    }

    companion object {
        /**
         * Pure deterministic trigger evaluation selecting the highest-priority matching profile.
         */
        fun evaluateMatchingProfile(
            profiles: List<SmartDeckProfileEntity>,
            nowMinuteOfDay: Int,
            isBluetoothAudioConnected: Boolean,
            connectedBluetoothNames: List<String> = emptyList(),
            isDesktopOrExternalDisplay: Boolean = false,
        ): SmartDeckProfileEntity? {
            return profiles
                .filter { it.enabled }
                .sortedByDescending { it.priority }
                .firstOrNull { profile ->
                    val trigger = runCatching { SmartDeckTriggerType.valueOf(profile.triggerType) }
                        .getOrDefault(SmartDeckTriggerType.MANUAL)
                    when (trigger) {
                        SmartDeckTriggerType.MANUAL -> false
                        SmartDeckTriggerType.BLUETOOTH_AUDIO -> {
                            if (!isBluetoothAudioConnected) {
                                false
                            } else if (profile.bluetoothDeviceFilter.isBlank()) {
                                true
                            } else {
                                connectedBluetoothNames.any { name ->
                                    name.contains(profile.bluetoothDeviceFilter, ignoreCase = true)
                                }
                            }
                        }
                        SmartDeckTriggerType.DESKTOP_MODE -> isDesktopOrExternalDisplay
                        SmartDeckTriggerType.TIME_WINDOW -> isWithinTimeWindow(
                            minuteOfDay = nowMinuteOfDay,
                            startMinute = profile.timeStartMinuteOfDay,
                            endMinute = profile.timeEndMinuteOfDay,
                        )
                    }
                }
        }

        fun isWithinTimeWindow(minuteOfDay: Int, startMinute: Int, endMinute: Int): Boolean {
            if (startMinute < 0 || endMinute < 0) return false
            val now = minuteOfDay.coerceIn(0, 1439)
            return if (startMinute <= endMinute) {
                now in startMinute..endMinute
            } else {
                // Overnight window (e.g., 22:00 -> 06:30)
                now >= startMinute || now <= endMinute
            }
        }
    }
}
