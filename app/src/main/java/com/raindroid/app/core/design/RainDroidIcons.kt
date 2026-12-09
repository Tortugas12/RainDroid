package com.raindroid.app.core.design

import androidx.annotation.DrawableRes
import com.raindroid.app.R

/**
 * Central custom vector icon registry for both Jetpack Compose and Jetpack Glance.
 * Every icon maps to a custom 24dp x 24dp 1.75dp-stroke Android Vector Drawable (ic_rd_*).
 * Raw Unicode emojis are strictly prohibited across the entire codebase.
 */
object RainDroidIcons {
    // Brand & Navigation
    @DrawableRes val Logo: Int = R.drawable.ic_rd_logo
    @DrawableRes val Widgets: Int = R.drawable.ic_rd_widgets
    @DrawableRes val Folders: Int = R.drawable.ic_rd_folders
    @DrawableRes val Settings: Int = R.drawable.ic_rd_settings
    @DrawableRes val Command: Int = R.drawable.ic_rd_command
    @DrawableRes val PinWidget: Int = R.drawable.ic_rd_pin_widget
    @DrawableRes val SkinPack: Int = R.drawable.ic_rd_skin_pack

    // Media & Audio
    @DrawableRes val Play: Int = R.drawable.ic_rd_play
    @DrawableRes val Pause: Int = R.drawable.ic_rd_pause
    @DrawableRes val SkipPrev: Int = R.drawable.ic_rd_skip_prev
    @DrawableRes val SkipNext: Int = R.drawable.ic_rd_skip_next
    @DrawableRes val Replay15: Int = R.drawable.ic_rd_replay_15
    @DrawableRes val Replay30: Int = R.drawable.ic_rd_replay_30
    @DrawableRes val Forward15: Int = R.drawable.ic_rd_forward_15
    @DrawableRes val Forward30: Int = R.drawable.ic_rd_forward_30
    @DrawableRes val Shuffle: Int = R.drawable.ic_rd_shuffle
    @DrawableRes val HeartOutline: Int = R.drawable.ic_rd_heart_outline
    @DrawableRes val HeartFilled: Int = R.drawable.ic_rd_heart_filled
    @DrawableRes val VolumeUp: Int = R.drawable.ic_rd_volume_up
    @DrawableRes val VolumeDown: Int = R.drawable.ic_rd_volume_down
    @DrawableRes val VolumeMute: Int = R.drawable.ic_rd_volume_mute
    @DrawableRes val SleepTimer: Int = R.drawable.ic_rd_sleep_timer
    @DrawableRes val AudioOutput: Int = R.drawable.ic_rd_audio_output

    // Folders, Notes & Assistant
    @DrawableRes val Folder: Int = R.drawable.ic_rd_folder
    @DrawableRes val FolderOpen: Int = R.drawable.ic_rd_folder_open
    @DrawableRes val WidgetDrawer: Int = R.drawable.ic_rd_widget_drawer
    @DrawableRes val CheckboxOn: Int = R.drawable.ic_rd_checkbox_on
    @DrawableRes val CheckboxOff: Int = R.drawable.ic_rd_checkbox_off
    @DrawableRes val Calendar: Int = R.drawable.ic_rd_calendar
    @DrawableRes val Clock: Int = R.drawable.ic_rd_clock
    @DrawableRes val Notifications: Int = R.drawable.ic_rd_notifications
    @DrawableRes val Shortcut: Int = R.drawable.ic_rd_shortcut
    @DrawableRes val Battery: Int = R.drawable.ic_rd_battery
    @DrawableRes val Storage: Int = R.drawable.ic_rd_storage
    @DrawableRes val Ram: Int = R.drawable.ic_rd_ram
    @DrawableRes val Gear: Int = R.drawable.ic_rd_gear

    // Weather
    @DrawableRes val WeatherSun: Int = R.drawable.ic_rd_weather_sun
    @DrawableRes val WeatherMoon: Int = R.drawable.ic_rd_weather_moon
    @DrawableRes val WeatherPartly: Int = R.drawable.ic_rd_weather_partly
    @DrawableRes val WeatherCloud: Int = R.drawable.ic_rd_weather_cloud
    @DrawableRes val WeatherRain: Int = R.drawable.ic_rd_weather_rain
    @DrawableRes val WeatherSnow: Int = R.drawable.ic_rd_weather_snow
    @DrawableRes val WeatherStorm: Int = R.drawable.ic_rd_weather_storm
    @DrawableRes val WeatherFog: Int = R.drawable.ic_rd_weather_fog

    // Common UI actions
    @DrawableRes val Add: Int = R.drawable.ic_rd_add
    @DrawableRes val Close: Int = R.drawable.ic_rd_close
    @DrawableRes val Back: Int = R.drawable.ic_rd_back
    @DrawableRes val ChevronLeft: Int = R.drawable.ic_rd_back
    @DrawableRes val ChevronRight: Int = R.drawable.ic_rd_chevron_right
    @DrawableRes val Check: Int = R.drawable.ic_rd_check
    @DrawableRes val Delete: Int = R.drawable.ic_rd_delete
    @DrawableRes val Edit: Int = R.drawable.ic_rd_edit
    @DrawableRes val Refresh: Int = R.drawable.ic_rd_refresh
    @DrawableRes val Search: Int = R.drawable.ic_rd_search
    @DrawableRes val Note: Int = R.drawable.ic_rd_note
    @DrawableRes val ArrowUp: Int = R.drawable.ic_rd_arrow_up
    @DrawableRes val ArrowDown: Int = R.drawable.ic_rd_arrow_down
    @DrawableRes val Export: Int = R.drawable.ic_rd_export
    @DrawableRes val Import: Int = R.drawable.ic_rd_import
    @DrawableRes val Copy: Int = R.drawable.ic_rd_copy
    @DrawableRes val Info: Int = R.drawable.ic_rd_info
    @DrawableRes val Warning: Int = R.drawable.ic_rd_warning
    @DrawableRes val Webhook: Int = R.drawable.ic_rd_webhook
    @DrawableRes val Globe: Int = R.drawable.ic_rd_globe
    @DrawableRes val Home: Int = R.drawable.ic_rd_home
    @DrawableRes val Server: Int = R.drawable.ic_rd_server
    @DrawableRes val Terminal: Int = R.drawable.ic_rd_terminal
    @DrawableRes val Video: Int = R.drawable.ic_rd_video
    @DrawableRes val Music: Int = R.drawable.ic_rd_music
    @DrawableRes val Mail: Int = R.drawable.ic_rd_mail
    @DrawableRes val Chat: Int = R.drawable.ic_rd_chat
    @DrawableRes val Code: Int = R.drawable.ic_rd_code
    @DrawableRes val Star: Int = R.drawable.ic_rd_star

    val folderIconChoices: List<Pair<String, Int>> = listOf(
        "folder" to Folder,
        "widget_drawer" to WidgetDrawer,
        "command" to Command,
        "shortcut" to Shortcut,
        "calendar" to Calendar,
        "note" to Note,
        "play" to Play,
        "clock" to Clock,
        "battery" to Battery,
        "skin_pack" to SkinPack,
    )

    val shortcutIconChoices: List<Pair<String, Int>> = listOf(
        "shortcut" to Shortcut,
        "globe" to Globe,
        "home" to Home,
        "server" to Server,
        "terminal" to Terminal,
        "code" to Code,
        "video" to Video,
        "music" to Music,
        "mail" to Mail,
        "chat" to Chat,
        "star" to Star,
        "search" to Search,
        "calendar" to Calendar,
        "note" to Note,
        "clock" to Clock,
        "play" to Play,
        "notifications" to Notifications,
        "webhook" to Webhook,
        "folder" to Folder,
        "settings" to Settings,
        "battery" to Battery,
        "storage" to Storage,
    )

    @DrawableRes
    fun byKey(key: String?): Int = when (key?.lowercase()) {
        "logo" -> Logo
        "widgets" -> Widgets
        "folders", "folder" -> Folder
        "folder_open" -> FolderOpen
        "widget_drawer" -> WidgetDrawer
        "settings" -> Settings
        "command" -> Command
        "pin_widget" -> PinWidget
        "skin_pack" -> SkinPack
        "play" -> Play
        "pause" -> Pause
        "calendar" -> Calendar
        "clock" -> Clock
        "notifications" -> Notifications
        "shortcut" -> Shortcut
        "battery" -> Battery
        "storage" -> Storage
        "ram" -> Ram
        "note" -> Note
        "gear" -> Gear
        "webhook" -> Webhook
        "search" -> Search
        "globe" -> Globe
        "home" -> Home
        "server" -> Server
        "terminal" -> Terminal
        "video" -> Video
        "music" -> Music
        "mail" -> Mail
        "chat" -> Chat
        "code" -> Code
        "star" -> Star
        else -> Folder
    }

    @DrawableRes
    fun forWmoWeatherCode(code: Int, isDay: Boolean = true): Int = when (code) {
        0 -> if (isDay) WeatherSun else WeatherMoon
        1, 2 -> WeatherPartly
        3 -> WeatherCloud
        45, 48 -> WeatherFog
        51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82 -> WeatherRain
        71, 73, 75, 77, 85, 86 -> WeatherSnow
        95, 96, 99 -> WeatherStorm
        else -> WeatherCloud
    }
}
