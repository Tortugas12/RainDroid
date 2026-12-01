package com.raindroid.app.data.db

import android.content.Context
import androidx.room3.Database
import androidx.room3.Room
import androidx.room3.RoomDatabase

@Database(
    entities = [
        WidgetConfigEntity::class,
        SmartFolderEntity::class,
        DeckFolderItemEntity::class,
        PinnedNoteEntity::class,
        StylePresetEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class RainDroidDatabase : RoomDatabase() {
    abstract fun widgetConfigDao(): WidgetConfigDao
    abstract fun smartFolderDao(): SmartFolderDao
    abstract fun pinnedNoteDao(): PinnedNoteDao
    abstract fun stylePresetDao(): StylePresetDao

    companion object {
        private const val DB_NAME = "raindroid_v1.db"

        fun create(context: Context): RainDroidDatabase {
            return Room.databaseBuilder<RainDroidDatabase>(
                context = context.applicationContext,
                name = DB_NAME,
            ).build()
        }
    }
}
