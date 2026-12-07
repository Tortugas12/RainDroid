package com.raindroid.app.data.db

import android.content.Context
import androidx.room3.Database
import androidx.room3.Room
import androidx.room3.RoomDatabase
import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

@Database(
    entities = [
        WidgetConfigEntity::class,
        SmartFolderEntity::class,
        DeckFolderItemEntity::class,
        PinnedNoteEntity::class,
        StylePresetEntity::class,
        SavedWidgetDesignEntity::class,
        SmartDeckProfileEntity::class,
    ],
    version = 4,
    exportSchema = true,
)
abstract class RainDroidDatabase : RoomDatabase() {
    abstract fun widgetConfigDao(): WidgetConfigDao
    abstract fun smartFolderDao(): SmartFolderDao
    abstract fun pinnedNoteDao(): PinnedNoteDao
    abstract fun stylePresetDao(): StylePresetDao
    abstract fun savedWidgetDesignDao(): SavedWidgetDesignDao
    abstract fun smartDeckProfileDao(): SmartDeckProfileDao

    companion object {
        private const val DB_NAME = "raindroid_v1.db"

        const val MIGRATION_1_2_SQL =
            "CREATE TABLE IF NOT EXISTS `saved_widget_designs` (" +
                "`designId` TEXT NOT NULL, " +
                "`name` TEXT NOT NULL, " +
                "`category` TEXT NOT NULL, " +
                "`archetype` TEXT NOT NULL, " +
                "`canvasSpecJson` TEXT NOT NULL, " +
                "`themeTokensJson` TEXT NOT NULL, " +
                "`containerSurfaceStyle` TEXT NOT NULL, " +
                "`updatedAtEpochMs` INTEGER NOT NULL, " +
                "PRIMARY KEY(`designId`))"

        const val MIGRATION_2_3_SQL =
            "CREATE TABLE IF NOT EXISTS `smart_deck_profiles` (" +
                "`profileId` TEXT NOT NULL, " +
                "`name` TEXT NOT NULL, " +
                "`description` TEXT NOT NULL, " +
                "`targetDesignId` TEXT, " +
                "`themePresetId` TEXT NOT NULL, " +
                "`triggerType` TEXT NOT NULL, " +
                "`timeStartMinuteOfDay` INTEGER NOT NULL, " +
                "`timeEndMinuteOfDay` INTEGER NOT NULL, " +
                "`bluetoothDeviceFilter` TEXT NOT NULL, " +
                "`priority` INTEGER NOT NULL, " +
                "`enabled` INTEGER NOT NULL, " +
                "`updatedAtEpochMs` INTEGER NOT NULL, " +
                "PRIMARY KEY(`profileId`))"

        const val MIGRATION_3_4_SQL =
            "ALTER TABLE `deck_folder_items` ADD COLUMN `gridSlot` INTEGER NOT NULL DEFAULT -1"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override suspend fun migrate(connection: SQLiteConnection) {
                connection.execSQL(MIGRATION_1_2_SQL)
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override suspend fun migrate(connection: SQLiteConnection) {
                connection.execSQL(MIGRATION_2_3_SQL)
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override suspend fun migrate(connection: SQLiteConnection) {
                connection.execSQL(MIGRATION_3_4_SQL)
            }
        }

        fun create(context: Context): RainDroidDatabase {
            return Room.databaseBuilder<RainDroidDatabase>(
                context = context.applicationContext,
                name = DB_NAME,
            )
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                .build()
        }
    }
}
