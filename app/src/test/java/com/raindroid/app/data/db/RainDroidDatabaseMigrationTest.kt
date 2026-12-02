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
}
