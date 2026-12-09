package com.raindroid.app.data.db

import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey
import com.raindroid.app.core.design.SurfaceStyle
import com.raindroid.app.widget.WidgetArchetype
import com.raindroid.app.widget.WidgetModuleType
import kotlinx.serialization.Serializable

@Entity(tableName = "widget_configs")
data class WidgetConfigEntity(
    @PrimaryKey val appWidgetId: Int,
    val displayName: String,
    val archetype: String = WidgetArchetype.FULL_DECK.name,
    val gridColumnsPhone: Int = 4,
    val gridColumnsDesktop: Int = 6,
    val canvasSpecJson: String,
    val themeTokensJson: String,
    val containerSurfaceStyle: String = SurfaceStyle.FROSTED_GLASS.name,
    val profileId: String = "default",
    val showSettingsGear: Boolean = false,
    val updatedAtEpochMs: Long,
)

@Serializable
enum class FolderPresentationMode {
    POPUP_OVERLAY,
    INLINE_EXPANSION,
}

@Entity(tableName = "smart_folders")
data class SmartFolderEntity(
    @PrimaryKey val folderId: String,
    val name: String,
    val iconName: String = "folder",
    val tintHex: String = "#38BDF8",
    val presentationMode: String = FolderPresentationMode.POPUP_OVERLAY.name,
    val popupMaxColumns: Int = 4,
    val sortOrder: Int = 0,
)

/**
 * Polymorphic Smart Folder item types.
 * EXTERNAL_APPWIDGET_HOOK reserves the Rev 02 AppWidgetHost slot with zero schema migration.
 */
@Serializable
enum class DeckItemType {
    APP,
    SHORTCUT,
    INTERNAL_WIDGET,
    EXTERNAL_APPWIDGET_HOOK,
}

@Serializable
data class AppPayload(
    val packageName: String,
    val activityName: String = "",
)

@Serializable
data class ShortcutPayload(
    val uriOrIntent: String,
    val iconName: String = "shortcut",
    val tintHex: String = "#38BDF8",
    val customIconPath: String? = null,
)

@Serializable
data class InternalWidgetPayload(
    val moduleType: WidgetModuleType,
    val configJson: String = "{}",
)

@Serializable
data class ExternalAppWidgetPayload(
    val hostWidgetId: Int = -1,
    val providerComponent: String = "",
)

@Entity(
    tableName = "deck_folder_items",
    foreignKeys = [
        ForeignKey(
            entity = SmartFolderEntity::class,
            parentColumns = ["folderId"],
            childColumns = ["folderId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["folderId"])],
)
data class DeckFolderItemEntity(
    @PrimaryKey val itemId: String,
    val folderId: String,
    val itemType: String = DeckItemType.APP.name,
    val sortOrder: Int = 0,
    val label: String,
    val payloadJson: String,
    val gridSlot: Int = -1,
)

@Serializable
data class ChecklistItem(
    val id: String,
    val text: String,
    val checked: Boolean = false,
)

@Entity(tableName = "pinned_notes")
data class PinnedNoteEntity(
    @PrimaryKey val id: String,
    val title: String,
    val body: String = "",
    val checklistJson: String = "[]",
    val isPinned: Boolean = true,
    val sourcePackage: String? = null,
    val updatedAtEpochMs: Long,
)

@Entity(tableName = "style_presets")
data class StylePresetEntity(
    @PrimaryKey val presetId: String,
    val name: String,
    val themeTokensJson: String,
    val containerSurfaceStyle: String = SurfaceStyle.FROSTED_GLASS.name,
    val defaultCardOverrideJson: String = "{}",
    val sampleCanvasSpecJson: String = "{}",
    val createdAtEpochMs: Long,
)

@Entity(tableName = "saved_widget_designs")
data class SavedWidgetDesignEntity(
    @PrimaryKey val designId: String,
    val name: String,
    val category: String = "Custom",
    val archetype: String = WidgetArchetype.FULL_DECK.name,
    val canvasSpecJson: String,
    val themeTokensJson: String,
    val containerSurfaceStyle: String = SurfaceStyle.FROSTED_GLASS.name,
    val updatedAtEpochMs: Long,
)

@Serializable
enum class SmartDeckTriggerType(val displayName: String) {
    MANUAL("Manual"),
    TIME_WINDOW("Time Window"),
    BLUETOOTH_AUDIO("Bluetooth Audio"),
    DESKTOP_MODE("Desktop / External Display"),
}

@Entity(tableName = "smart_deck_profiles")
data class SmartDeckProfileEntity(
    @PrimaryKey val profileId: String,
    val name: String,
    val description: String = "",
    val targetDesignId: String? = null,
    val themePresetId: String = "FOLLOW_SYSTEM",
    val triggerType: String = SmartDeckTriggerType.MANUAL.name,
    val timeStartMinuteOfDay: Int = -1,
    val timeEndMinuteOfDay: Int = -1,
    val bluetoothDeviceFilter: String = "",
    val priority: Int = 0,
    val enabled: Boolean = true,
    val updatedAtEpochMs: Long = 0L,
)
