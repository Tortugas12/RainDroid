package com.raindroid.app.data.db

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RainDroidDatabaseMigrationTest {

    @Test
    fun migration1To2CreatesSavedWidgetDesignsNonDestructively() {
        val migration = RainDroidDatabase.MIGRATION_1_2
        assertEquals(1, migration.startVersion)
        assertEquals(2, migration.endVersion)

        val sql = RainDroidDatabase.MIGRATION_1_2_SQL
        assertTrue(sql.contains("CREATE TABLE IF NOT EXISTS `saved_widget_designs`"))
        assertTrue(sql.contains("`designId` TEXT NOT NULL"))
        assertTrue(sql.contains("`canvasSpecJson` TEXT NOT NULL"))
        assertTrue(sql.contains("PRIMARY KEY(`designId`)"))
    }

    @Test
    fun migration2To3CreatesSmartDeckProfilesNonDestructively() {
        val migration = RainDroidDatabase.MIGRATION_2_3
        assertEquals(2, migration.startVersion)
        assertEquals(3, migration.endVersion)

        val sql = RainDroidDatabase.MIGRATION_2_3_SQL
        assertTrue(sql.contains("CREATE TABLE IF NOT EXISTS `smart_deck_profiles`"))
        assertTrue(sql.contains("`profileId` TEXT NOT NULL"))
        assertTrue(sql.contains("`triggerType` TEXT NOT NULL"))
        assertTrue(sql.contains("PRIMARY KEY(`profileId`)"))
    }

    @Test
    fun migration3To4AddsGridSlotToDeckFolderItemsNonDestructively() {
        val migration = RainDroidDatabase.MIGRATION_3_4
        assertEquals(3, migration.startVersion)
        assertEquals(4, migration.endVersion)

        val sql = RainDroidDatabase.MIGRATION_3_4_SQL
        assertTrue(sql.contains("ALTER TABLE `deck_folder_items`"))
        assertTrue(sql.contains("ADD COLUMN `gridSlot` INTEGER NOT NULL DEFAULT -1"))
    }
}
