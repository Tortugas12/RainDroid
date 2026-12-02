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
    ],
    version = 2,
    exportSchema = true,
)
abstract class RainDroidDatabase : RoomDatabase() {
    abstract fun widgetConfigDao(): WidgetConfigDao
    abstract fun smartFolderDao(): SmartFolderDao
    abstract fun pinnedNoteDao(): PinnedNoteDao
    abstract fun stylePresetDao(): StylePresetDao
    abstract fun savedWidgetDesignDao(): SavedWidgetDesignDao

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

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override suspend fun migrate(connection: SQLiteConnection) {
                connection.execSQL(MIGRATION_1_2_SQL)
            }
        }

        fun create(context: Context): RainDroidDatabase {
            return Room.databaseBuilder<RainDroidDatabase>(
                context = context.applicationContext,
                name = DB_NAME,
            )
                .addMigrations(MIGRATION_1_2)
                .build()
        }
    }
}
