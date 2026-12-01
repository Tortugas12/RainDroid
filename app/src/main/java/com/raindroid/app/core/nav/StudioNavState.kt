package com.raindroid.app.core.nav

import androidx.annotation.DrawableRes
import com.raindroid.app.core.design.RainDroidIcons

enum class StudioDestination(
    val title: String,
    @param:DrawableRes val iconRes: Int,
) {
    WIDGETS("Widgets", RainDroidIcons.Widgets),
    FOLDERS_VAULT("Folders & Vault", RainDroidIcons.Folders),
    SETTINGS("Settings", RainDroidIcons.Settings),
}

enum class VaultTab(val label: String) {
    SMART_FOLDERS("Smart Folders"),
    PINNED_NOTES("Pinned Notes"),
    SHORTCUTS("Shortcuts"),
}

/**
 * Strictly 5 functionally isolated Settings domains (Section 3.3).
 */
enum class SettingsCategory(
    val title: String,
    val subtitle: String,
    @param:DrawableRes val iconRes: Int,
) {
    APPEARANCE_SKIN_STUDIO(
        title = "Appearance & Skin Studio",
        subtitle = "Themes, Rainmeter skin packs, opacity, frameless mode & typography",
        iconRes = RainDroidIcons.SkinPack,
    ),
    MEDIA_AUDIO(
        title = "Media & Audio",
        subtitle = "Sources, skip intervals, shuffle/like, sleep timer & session inspector",
        iconRes = RainDroidIcons.Play,
    ),
    CLOCK_WEATHER_CALENDAR(
        title = "Clock, Weather & Calendar",
        subtitle = "Time format, Open-Meteo location, units & visible calendars",
        iconRes = RainDroidIcons.WeatherPartly,
    ),
    NOTIFICATIONS_PRIVACY(
        title = "Notifications & Privacy",
        subtitle = "Privacy redaction mode and per-app allow/block filters",
        iconRes = RainDroidIcons.Notifications,
    ),
    BACKUP_PERMISSIONS_SYSTEM(
        title = "Backup, Permissions & System",
        subtitle = "JSON v2 backup, permissions checklist & periodic sync status",
        iconRes = RainDroidIcons.Gear,
    ),
}

data class StudioNavState(
    val destination: StudioDestination = StudioDestination.WIDGETS,
    val vaultTab: VaultTab = VaultTab.SMART_FOLDERS,
    val selectedSettingsCategory: SettingsCategory? = null,
    val focusedFolderId: String? = null,
) {
    fun selectDestination(next: StudioDestination): StudioNavState = copy(
        destination = next,
        selectedSettingsCategory = if (next == StudioDestination.SETTINGS) selectedSettingsCategory else null,
    )

    fun openSettingsCategory(category: SettingsCategory): StudioNavState = copy(
        destination = StudioDestination.SETTINGS,
        selectedSettingsCategory = category,
    )

    fun navigateBackOnPhone(): Pair<StudioNavState, Boolean> {
        if (destination == StudioDestination.SETTINGS && selectedSettingsCategory != null) {
            return copy(selectedSettingsCategory = null) to true
        }
        return this to false
    }
}
