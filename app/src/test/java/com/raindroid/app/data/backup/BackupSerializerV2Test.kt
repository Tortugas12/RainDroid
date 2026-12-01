package com.raindroid.app.data.backup

import com.raindroid.app.core.design.BuiltInSkinPacks
import com.raindroid.app.core.design.SurfaceStyle
import com.raindroid.app.core.design.ThemePresetId
import com.raindroid.app.data.db.DeckFolderItemEntity
import com.raindroid.app.data.db.DeckItemType
import com.raindroid.app.data.db.PinnedNoteEntity
import com.raindroid.app.data.db.SmartFolderEntity
import com.raindroid.app.data.db.StylePresetEntity
import com.raindroid.app.data.db.WidgetConfigEntity
import com.raindroid.app.data.prefs.AppPreferencesSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupSerializerV2Test {

    @Test
    fun fullBackupRoundTripPreservesAllEntitiesAndPreferences() {
        val prefs = AppPreferencesSnapshot(
            themePresetId = ThemePresetId.OBSIDIAN_HUD,
            globalSurfaceStyle = SurfaceStyle.FRAMELESS,
            weatherUseCelsius = true,
            weatherLocationLabel = "Tokyo, JP",
            privacyModeEnabled = true,
        )
        val widget = WidgetConfigEntity(
            appWidgetId = 42,
            displayName = "Main HUD",
            canvasSpecJson = """{"columnsPhone":4,"columnsDesktop":6,"tiles":[]}""",
            themeTokensJson = "{}",
            containerSurfaceStyle = SurfaceStyle.FRAMELESS.name,
            updatedAtEpochMs = 1_700_000_000L,
        )
        val folder = SmartFolderEntity(
            folderId = "fld_work",
            name = "Work Deck",
            iconName = "folder",
            tintHex = "#38BDF8",
            sortOrder = 1,
        )
        val folderItem = DeckFolderItemEntity(
            itemId = "itm_1",
            folderId = "fld_work",
            itemType = DeckItemType.INTERNAL_WIDGET.name,
            sortOrder = 0,
            label = "Month Calendar",
            payloadJson = """{"moduleType":"CALENDAR","configJson":"{}"}""",
        )
        val note = PinnedNoteEntity(
            id = "note_1",
            title = "Release Checklist",
            body = "Ship RainDroid",
            checklistJson = """[{"id":"c1","text":"Run lint","checked":true}]""",
            updatedAtEpochMs = 1_700_000_123L,
        )
        val preset = StylePresetEntity(
            presetId = "preset_custom",
            name = "Midnight Cyan",
            themeTokensJson = "{}",
            containerSurfaceStyle = SurfaceStyle.FROSTED_GLASS.name,
            createdAtEpochMs = 1_700_000_200L,
        )

        val serialized = BackupSerializerV2.exportFullBackup(
            preferences = prefs,
            widgets = listOf(widget),
            smartFolders = listOf(folder),
            folderItems = listOf(folderItem),
            pinnedNotes = listOf(note),
            stylePresets = listOf(preset),
            exportedAtEpochMs = 1_700_000_999L,
        )

        val restored = BackupSerializerV2.importFullBackup(serialized).getOrThrow()
        assertEquals(2, restored.schemaVersion)
        assertEquals(ThemePresetId.OBSIDIAN_HUD, restored.preferences.themePresetId)
        assertEquals("Tokyo, JP", restored.preferences.weatherLocationLabel)
        assertEquals(true, restored.preferences.privacyModeEnabled)
        assertEquals(1, restored.widgets.size)
        assertEquals("Main HUD", restored.widgets.first().displayName)
        assertEquals(1, restored.smartFolders.size)
        assertEquals(1, restored.folderItems.size)
        assertEquals(DeckItemType.INTERNAL_WIDGET.name, restored.folderItems.first().itemType)
        assertEquals(1, restored.pinnedNotes.size)
        assertEquals(1, restored.stylePresets.size)
    }

    @Test
    fun singleRainSkinJsonRoundTripPreservesSkinPack() {
        val raw = BackupSerializerV2.exportSkinPack(
            skinPack = BuiltInSkinPacks.obsidianHud,
            author = "Tortugas12",
            exportedAtEpochMs = 1_700_000_000L,
        )
        val imported = BackupSerializerV2.importSkinPack(raw).getOrThrow()
        assertEquals("rainskin", imported.format)
        assertEquals("Obsidian HUD", imported.name)
        assertEquals("Tortugas12", imported.author)
        assertEquals(SurfaceStyle.FRAMELESS, imported.containerSurfaceStyle)
        assertEquals(BuiltInSkinPacks.obsidianHud.sampleCanvasSpec.tiles.size, imported.canvasSpec.tiles.size)
    }

    @Test
    fun importRejectsCorruptOrWrongFormatSkin() {
        val badSkin = """{"format":"wrong","name":"Bad","exportedAtEpochMs":1,"containerSurfaceStyle":"SOLID_CARD","themeTokens":{}}"""
        assertTrue(BackupSerializerV2.importSkinPack(badSkin).isFailure)
        assertTrue(BackupSerializerV2.importFullBackup("{not valid json").isFailure)
    }
}
