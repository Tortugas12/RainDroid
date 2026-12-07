package com.raindroid.app.data.backup

import com.raindroid.app.core.design.CardStyleOverride
import com.raindroid.app.core.design.SkinPack
import com.raindroid.app.core.design.SurfaceStyle
import com.raindroid.app.core.design.ThemeTokens
import com.raindroid.app.data.db.DeckFolderItemEntity
import com.raindroid.app.data.db.PinnedNoteEntity
import com.raindroid.app.data.db.SmartFolderEntity
import com.raindroid.app.data.db.StylePresetEntity
import com.raindroid.app.data.db.WidgetConfigEntity
import com.raindroid.app.data.prefs.AppPreferencesSnapshot
import com.raindroid.app.widget.GridCanvasSpec
import com.raindroid.app.widget.GridLayoutReducer
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class WidgetConfigBackupRecord(
    val appWidgetId: Int,
    val displayName: String,
    val archetype: String,
    val gridColumnsPhone: Int,
    val gridColumnsDesktop: Int,
    val canvasSpecJson: String,
    val themeTokensJson: String,
    val containerSurfaceStyle: String,
    val profileId: String,
    val showSettingsGear: Boolean,
    val updatedAtEpochMs: Long,
)

@Serializable
data class SmartFolderBackupRecord(
    val folderId: String,
    val name: String,
    val iconName: String,
    val tintHex: String,
    val presentationMode: String,
    val popupMaxColumns: Int,
    val sortOrder: Int,
)

@Serializable
data class DeckFolderItemBackupRecord(
    val itemId: String,
    val folderId: String,
    val itemType: String,
    val sortOrder: Int,
    val label: String,
    val payloadJson: String,
    val gridSlot: Int = -1,
)

@Serializable
data class PinnedNoteBackupRecord(
    val id: String,
    val title: String,
    val body: String,
    val checklistJson: String,
    val isPinned: Boolean,
    val sourcePackage: String? = null,
    val updatedAtEpochMs: Long,
)

@Serializable
data class StylePresetBackupRecord(
    val presetId: String,
    val name: String,
    val themeTokensJson: String,
    val containerSurfaceStyle: String,
    val defaultCardOverrideJson: String,
    val sampleCanvasSpecJson: String,
    val createdAtEpochMs: Long,
)

@Serializable
data class RainDroidBackupV2(
    val schemaVersion: Int = 2,
    val exportedAtEpochMs: Long,
    val preferences: AppPreferencesSnapshot,
    val widgets: List<WidgetConfigBackupRecord> = emptyList(),
    val smartFolders: List<SmartFolderBackupRecord> = emptyList(),
    val folderItems: List<DeckFolderItemBackupRecord> = emptyList(),
    val pinnedNotes: List<PinnedNoteBackupRecord> = emptyList(),
    val stylePresets: List<StylePresetBackupRecord> = emptyList(),
)

/**
 * Portable single-skin sharing package (.rainskin.json) inspired by Rainmeter .rmskin packs.
 */
@Serializable
data class RainSkinPackage(
    val format: String = "rainskin",
    val schemaVersion: Int = 1,
    val name: String,
    val tagline: String = "",
    val author: String = "RainDroid User",
    val exportedAtEpochMs: Long,
    val containerSurfaceStyle: SurfaceStyle,
    val themeTokens: ThemeTokens,
    val defaultCardOverride: CardStyleOverride = CardStyleOverride(),
    val canvasSpec: GridCanvasSpec = GridCanvasSpec(),
)

object BackupSerializerV2 {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun exportFullBackup(
        preferences: AppPreferencesSnapshot,
        widgets: List<WidgetConfigEntity>,
        smartFolders: List<SmartFolderEntity>,
        folderItems: List<DeckFolderItemEntity>,
        pinnedNotes: List<PinnedNoteEntity>,
        stylePresets: List<StylePresetEntity>,
        exportedAtEpochMs: Long = System.currentTimeMillis(),
    ): String {
        val bundle = RainDroidBackupV2(
            schemaVersion = 2,
            exportedAtEpochMs = exportedAtEpochMs,
            preferences = preferences,
            widgets = widgets.map {
                WidgetConfigBackupRecord(
                    appWidgetId = it.appWidgetId,
                    displayName = it.displayName,
                    archetype = it.archetype,
                    gridColumnsPhone = it.gridColumnsPhone,
                    gridColumnsDesktop = it.gridColumnsDesktop,
                    canvasSpecJson = it.canvasSpecJson,
                    themeTokensJson = it.themeTokensJson,
                    containerSurfaceStyle = it.containerSurfaceStyle,
                    profileId = it.profileId,
                    showSettingsGear = it.showSettingsGear,
                    updatedAtEpochMs = it.updatedAtEpochMs,
                )
            },
            smartFolders = smartFolders.map {
                SmartFolderBackupRecord(
                    folderId = it.folderId,
                    name = it.name,
                    iconName = it.iconName,
                    tintHex = it.tintHex,
                    presentationMode = it.presentationMode,
                    popupMaxColumns = it.popupMaxColumns,
                    sortOrder = it.sortOrder,
                )
            },
            folderItems = folderItems.map {
                DeckFolderItemBackupRecord(
                    itemId = it.itemId,
                    folderId = it.folderId,
                    itemType = it.itemType,
                    sortOrder = it.sortOrder,
                    label = it.label,
                    payloadJson = it.payloadJson,
                    gridSlot = it.gridSlot,
                )
            },
            pinnedNotes = pinnedNotes.map {
                PinnedNoteBackupRecord(
                    id = it.id,
                    title = it.title,
                    body = it.body,
                    checklistJson = it.checklistJson,
                    isPinned = it.isPinned,
                    sourcePackage = it.sourcePackage,
                    updatedAtEpochMs = it.updatedAtEpochMs,
                )
            },
            stylePresets = stylePresets.map {
                StylePresetBackupRecord(
                    presetId = it.presetId,
                    name = it.name,
                    themeTokensJson = it.themeTokensJson,
                    containerSurfaceStyle = it.containerSurfaceStyle,
                    defaultCardOverrideJson = it.defaultCardOverrideJson,
                    sampleCanvasSpecJson = it.sampleCanvasSpecJson,
                    createdAtEpochMs = it.createdAtEpochMs,
                )
            },
        )
        return json.encodeToString(bundle)
    }

    fun importFullBackup(rawJson: String): Result<RainDroidBackupV2> {
        return runCatching {
            val decoded = json.decodeFromString<RainDroidBackupV2>(
                GridLayoutReducer.migrateLegacyCanvasJson(rawJson),
            )
            require(decoded.schemaVersion in 1..2) {
                "Unsupported RainDroid backup schema version: ${decoded.schemaVersion}"
            }
            decoded.copy(
                widgets = decoded.widgets.map {
                    it.copy(canvasSpecJson = GridLayoutReducer.migrateLegacyCanvasJson(it.canvasSpecJson))
                },
                stylePresets = decoded.stylePresets.map {
                    it.copy(sampleCanvasSpecJson = GridLayoutReducer.migrateLegacyCanvasJson(it.sampleCanvasSpecJson))
                },
            )
        }
    }

    fun exportSkinPack(
        skinPack: SkinPack,
        author: String = "RainDroid User",
        exportedAtEpochMs: Long = System.currentTimeMillis(),
    ): String {
        val pkg = RainSkinPackage(
            name = skinPack.name,
            tagline = skinPack.tagline,
            author = author,
            exportedAtEpochMs = exportedAtEpochMs,
            containerSurfaceStyle = skinPack.containerSurfaceStyle,
            themeTokens = skinPack.themeTokens,
            defaultCardOverride = skinPack.defaultCardOverride,
            canvasSpec = skinPack.sampleCanvasSpec,
        )
        return json.encodeToString(pkg)
    }

    fun importSkinPack(rawJson: String): Result<RainSkinPackage> {
        return runCatching {
            val decoded = json.decodeFromString<RainSkinPackage>(
                GridLayoutReducer.migrateLegacyCanvasJson(rawJson),
            )
            require(decoded.format == "rainskin") {
                "Invalid skin file format: expected 'rainskin', got '${decoded.format}'"
            }
            require(decoded.name.isNotBlank()) { "Skin name cannot be blank" }
            decoded.copy(themeTokens = decoded.themeTokens.clamped())
        }
    }

    fun toWidgetEntities(records: List<WidgetConfigBackupRecord>): List<WidgetConfigEntity> =
        records.map {
            WidgetConfigEntity(
                appWidgetId = it.appWidgetId,
                displayName = it.displayName,
                archetype = it.archetype,
                gridColumnsPhone = it.gridColumnsPhone,
                gridColumnsDesktop = it.gridColumnsDesktop,
                canvasSpecJson = it.canvasSpecJson,
                themeTokensJson = it.themeTokensJson,
                containerSurfaceStyle = it.containerSurfaceStyle,
                profileId = it.profileId,
                showSettingsGear = it.showSettingsGear,
                updatedAtEpochMs = it.updatedAtEpochMs,
            )
        }

    fun toSmartFolderEntities(records: List<SmartFolderBackupRecord>): List<SmartFolderEntity> =
        records.map {
            SmartFolderEntity(
                folderId = it.folderId,
                name = it.name,
                iconName = it.iconName,
                tintHex = it.tintHex,
                presentationMode = it.presentationMode,
                popupMaxColumns = it.popupMaxColumns,
                sortOrder = it.sortOrder,
            )
        }

    fun toDeckFolderItemEntities(records: List<DeckFolderItemBackupRecord>): List<DeckFolderItemEntity> =
        records.map {
            DeckFolderItemEntity(
                itemId = it.itemId,
                folderId = it.folderId,
                itemType = it.itemType,
                sortOrder = it.sortOrder,
                label = it.label,
                payloadJson = it.payloadJson,
                gridSlot = it.gridSlot,
            )
        }

    fun toPinnedNoteEntities(records: List<PinnedNoteBackupRecord>): List<PinnedNoteEntity> =
        records.map {
            PinnedNoteEntity(
                id = it.id,
                title = it.title,
                body = it.body,
                checklistJson = it.checklistJson,
                isPinned = it.isPinned,
                sourcePackage = it.sourcePackage,
                updatedAtEpochMs = it.updatedAtEpochMs,
            )
        }

    fun toStylePresetEntities(records: List<StylePresetBackupRecord>): List<StylePresetEntity> =
        records.map {
            StylePresetEntity(
                presetId = it.presetId,
                name = it.name,
                themeTokensJson = it.themeTokensJson,
                containerSurfaceStyle = it.containerSurfaceStyle,
                defaultCardOverrideJson = it.defaultCardOverrideJson,
                sampleCanvasSpecJson = it.sampleCanvasSpecJson,
                createdAtEpochMs = it.createdAtEpochMs,
            )
        }
}
