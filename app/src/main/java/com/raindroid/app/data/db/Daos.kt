package com.raindroid.app.data.db

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface WidgetConfigDao {
    @Query("SELECT * FROM widget_configs ORDER BY updatedAtEpochMs DESC")
    fun observeAll(): Flow<List<WidgetConfigEntity>>

    @Query("SELECT * FROM widget_configs ORDER BY updatedAtEpochMs DESC")
    suspend fun getAll(): List<WidgetConfigEntity>

    @Query("SELECT * FROM widget_configs WHERE appWidgetId = :appWidgetId LIMIT 1")
    suspend fun getById(appWidgetId: Int): WidgetConfigEntity?

    @Query("SELECT * FROM widget_configs WHERE appWidgetId = :appWidgetId LIMIT 1")
    fun observeById(appWidgetId: Int): Flow<WidgetConfigEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: WidgetConfigEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<WidgetConfigEntity>)

    @Query("DELETE FROM widget_configs WHERE appWidgetId = :appWidgetId")
    suspend fun deleteById(appWidgetId: Int)

    @Query("DELETE FROM widget_configs")
    suspend fun deleteAll()
}

@Dao
interface SmartFolderDao {
    @Query("SELECT * FROM smart_folders ORDER BY sortOrder ASC, name ASC")
    fun observeFolders(): Flow<List<SmartFolderEntity>>

    @Query("SELECT * FROM smart_folders ORDER BY sortOrder ASC, name ASC")
    suspend fun getFolders(): List<SmartFolderEntity>

    @Query("SELECT * FROM smart_folders WHERE folderId = :folderId LIMIT 1")
    suspend fun getFolderById(folderId: String): SmartFolderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFolder(folder: SmartFolderEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFolders(folders: List<SmartFolderEntity>)

    @Query("DELETE FROM smart_folders WHERE folderId = :folderId")
    suspend fun deleteFolder(folderId: String)

    @Query("SELECT * FROM deck_folder_items ORDER BY sortOrder ASC, label ASC")
    fun observeAllItems(): Flow<List<DeckFolderItemEntity>>

    @Query("SELECT * FROM deck_folder_items WHERE folderId = :folderId ORDER BY sortOrder ASC, label ASC")
    fun observeItemsForFolder(folderId: String): Flow<List<DeckFolderItemEntity>>

    @Query("SELECT * FROM deck_folder_items WHERE folderId = :folderId ORDER BY sortOrder ASC, label ASC")
    suspend fun getItemsForFolder(folderId: String): List<DeckFolderItemEntity>

    @Query("SELECT * FROM deck_folder_items ORDER BY sortOrder ASC")
    suspend fun getAllItems(): List<DeckFolderItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertItem(item: DeckFolderItemEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertItems(items: List<DeckFolderItemEntity>)

    @Query("DELETE FROM deck_folder_items WHERE itemId = :itemId")
    suspend fun deleteItem(itemId: String)

    @Query("DELETE FROM smart_folders")
    suspend fun deleteAllFolders()
}

@Dao
interface PinnedNoteDao {
    @Query("SELECT * FROM pinned_notes ORDER BY isPinned DESC, updatedAtEpochMs DESC")
    fun observeAll(): Flow<List<PinnedNoteEntity>>

    @Query("SELECT * FROM pinned_notes ORDER BY isPinned DESC, updatedAtEpochMs DESC")
    suspend fun getAll(): List<PinnedNoteEntity>

    @Query("SELECT * FROM pinned_notes WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): PinnedNoteEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(note: PinnedNoteEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(notes: List<PinnedNoteEntity>)

    @Query("DELETE FROM pinned_notes WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM pinned_notes")
    suspend fun deleteAll()
}

@Dao
interface StylePresetDao {
    @Query("SELECT * FROM style_presets ORDER BY createdAtEpochMs DESC")
    fun observeAll(): Flow<List<StylePresetEntity>>

    @Query("SELECT * FROM style_presets ORDER BY createdAtEpochMs DESC")
    suspend fun getAll(): List<StylePresetEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(preset: StylePresetEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(presets: List<StylePresetEntity>)

    @Query("DELETE FROM style_presets WHERE presetId = :presetId")
    suspend fun deleteById(presetId: String)

    @Query("DELETE FROM style_presets")
    suspend fun deleteAll()
}

@Dao
interface SavedWidgetDesignDao {
    @Query("SELECT * FROM saved_widget_designs ORDER BY updatedAtEpochMs DESC")
    fun observeAll(): Flow<List<SavedWidgetDesignEntity>>

    @Query("SELECT * FROM saved_widget_designs ORDER BY updatedAtEpochMs DESC")
    suspend fun getAll(): List<SavedWidgetDesignEntity>

    @Query("SELECT * FROM saved_widget_designs WHERE designId = :designId LIMIT 1")
    suspend fun getById(designId: String): SavedWidgetDesignEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(design: SavedWidgetDesignEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(designs: List<SavedWidgetDesignEntity>)

    @Query("DELETE FROM saved_widget_designs WHERE designId = :designId")
    suspend fun deleteById(designId: String)
}

@Dao
interface SmartDeckProfileDao {
    @Query("SELECT * FROM smart_deck_profiles ORDER BY priority DESC, name ASC")
    fun observeAll(): Flow<List<SmartDeckProfileEntity>>

    @Query("SELECT * FROM smart_deck_profiles ORDER BY priority DESC, name ASC")
    suspend fun getAll(): List<SmartDeckProfileEntity>

    @Query("SELECT * FROM smart_deck_profiles WHERE profileId = :profileId LIMIT 1")
    suspend fun getById(profileId: String): SmartDeckProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(profile: SmartDeckProfileEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(profiles: List<SmartDeckProfileEntity>)

    @Query("DELETE FROM smart_deck_profiles WHERE profileId = :profileId")
    suspend fun deleteById(profileId: String)
}
