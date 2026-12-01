package com.raindroid.app.widget

import com.raindroid.app.core.design.BuiltInSkinPacks
import com.raindroid.app.core.design.CardStyleOverride
import com.raindroid.app.core.design.SkinPack
import com.raindroid.app.core.design.SurfaceStyle
import com.raindroid.app.core.design.ThemeTokens
import com.raindroid.app.data.db.StylePresetDao
import com.raindroid.app.data.db.StylePresetEntity
import com.raindroid.app.data.db.WidgetConfigDao
import com.raindroid.app.data.db.WidgetConfigEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

data class DecodedWidgetConfig(
    val appWidgetId: Int,
    val displayName: String,
    val archetype: WidgetArchetype,
    val canvasSpec: GridCanvasSpec,
    val themeTokens: ThemeTokens,
    val containerSurfaceStyle: SurfaceStyle,
    val profileId: String,
    val showSettingsGear: Boolean,
    val updatedAtEpochMs: Long,
)

class WidgetConfigRepository(
    private val widgetConfigDao: WidgetConfigDao,
    private val stylePresetDao: StylePresetDao,
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    val configsFlow: Flow<List<WidgetConfigEntity>> = widgetConfigDao.observeAll()
    val customPresetsFlow: Flow<List<StylePresetEntity>> = stylePresetDao.observeAll()

    suspend fun getAllRaw(): List<WidgetConfigEntity> = widgetConfigDao.getAll()

    suspend fun getAllPresetsRaw(): List<StylePresetEntity> = stylePresetDao.getAll()

    suspend fun getOrCreateConfig(
        appWidgetId: Int,
        archetype: WidgetArchetype = WidgetArchetype.FULL_DECK,
        skinPack: SkinPack = BuiltInSkinPacks.frostedGlassDeck,
        defaultFolderId: String? = null,
    ): DecodedWidgetConfig {
        val existing = widgetConfigDao.getById(appWidgetId)
        if (existing != null) {
            return decode(existing)
        }
        val created = buildDefaultConfig(
            appWidgetId = appWidgetId,
            archetype = archetype,
            skinPack = skinPack,
            defaultFolderId = defaultFolderId,
        )
        saveConfig(created)
        return created
    }

    suspend fun saveConfig(config: DecodedWidgetConfig) {
        widgetConfigDao.upsert(encode(config))
    }

    suspend fun deleteConfig(appWidgetId: Int) {
        widgetConfigDao.deleteById(appWidgetId)
    }

    suspend fun applyThemeToAllWidgets(
        tokens: ThemeTokens,
        surfaceStyle: SurfaceStyle,
    ) {
        val all = widgetConfigDao.getAll()
        val encodedTokens = json.encodeToString(tokens.clamped())
        val now = System.currentTimeMillis()
        val updated = all.map { entity ->
            entity.copy(
                themeTokensJson = encodedTokens,
                containerSurfaceStyle = surfaceStyle.name,
                updatedAtEpochMs = now,
            )
        }
        widgetConfigDao.upsertAll(updated)
    }

    suspend fun applySkinPackToWidget(appWidgetId: Int, skinPack: SkinPack) {
        val existing = getOrCreateConfig(appWidgetId)
        val updated = existing.copy(
            themeTokens = skinPack.themeTokens,
            containerSurfaceStyle = skinPack.containerSurfaceStyle,
            canvasSpec = if (existing.archetype == WidgetArchetype.FULL_DECK || existing.archetype == WidgetArchetype.MODULAR_GRID) {
                skinPack.sampleCanvasSpec
            } else {
                existing.canvasSpec
            },
            updatedAtEpochMs = System.currentTimeMillis(),
        )
        saveConfig(updated)
    }

    suspend fun saveCustomPreset(
        name: String,
        tokens: ThemeTokens,
        surfaceStyle: SurfaceStyle,
        defaultCardOverride: CardStyleOverride = CardStyleOverride(),
        canvasSpec: GridCanvasSpec = GridCanvasSpec(),
    ): StylePresetEntity {
        val entity = StylePresetEntity(
            presetId = "preset_${UUID.randomUUID().toString().take(8)}",
            name = name.trim().ifBlank { "Custom Skin" },
            themeTokensJson = json.encodeToString(tokens.clamped()),
            containerSurfaceStyle = surfaceStyle.name,
            defaultCardOverrideJson = json.encodeToString(defaultCardOverride),
            sampleCanvasSpecJson = json.encodeToString(canvasSpec),
            createdAtEpochMs = System.currentTimeMillis(),
        )
        stylePresetDao.upsert(entity)
        return entity
    }

    suspend fun deleteCustomPreset(presetId: String) {
        stylePresetDao.deleteById(presetId)
    }

    fun decodePresetToSkinPack(entity: StylePresetEntity): SkinPack {
        val tokens = runCatching { json.decodeFromString<ThemeTokens>(entity.themeTokensJson) }
            .getOrDefault(BuiltInSkinPacks.frostedGlassDeck.themeTokens)
        val surface = runCatching { SurfaceStyle.valueOf(entity.containerSurfaceStyle) }
            .getOrDefault(SurfaceStyle.FROSTED_GLASS)
        val override = runCatching { json.decodeFromString<CardStyleOverride>(entity.defaultCardOverrideJson) }
            .getOrDefault(CardStyleOverride())
        val canvas = runCatching { json.decodeFromString<GridCanvasSpec>(entity.sampleCanvasSpecJson) }
            .getOrDefault(BuiltInSkinPacks.frostedGlassDeck.sampleCanvasSpec)
        return SkinPack(
            id = entity.presetId,
            name = entity.name,
            tagline = "Saved custom RainDroid skin",
            themePresetId = tokens.presetId,
            containerSurfaceStyle = surface,
            themeTokens = tokens,
            defaultCardOverride = override,
            sampleCanvasSpec = canvas,
        )
    }

    fun decode(entity: WidgetConfigEntity): DecodedWidgetConfig {
        val archetype = runCatching { WidgetArchetype.valueOf(entity.archetype) }
            .getOrDefault(WidgetArchetype.FULL_DECK)
        val surface = runCatching { SurfaceStyle.valueOf(entity.containerSurfaceStyle) }
            .getOrDefault(SurfaceStyle.FROSTED_GLASS)
        val canvas = runCatching { json.decodeFromString<GridCanvasSpec>(entity.canvasSpecJson) }
            .getOrDefault(defaultCanvasForArchetype(archetype, null))
        val tokens = runCatching { json.decodeFromString<ThemeTokens>(entity.themeTokensJson) }
            .getOrDefault(BuiltInSkinPacks.frostedGlassDeck.themeTokens)

        return DecodedWidgetConfig(
            appWidgetId = entity.appWidgetId,
            displayName = entity.displayName.ifBlank { archetype.defaultDisplayName },
            archetype = archetype,
            canvasSpec = canvas,
            themeTokens = tokens.clamped(),
            containerSurfaceStyle = surface,
            profileId = entity.profileId,
            showSettingsGear = entity.showSettingsGear,
            updatedAtEpochMs = entity.updatedAtEpochMs,
        )
    }

    fun encode(config: DecodedWidgetConfig): WidgetConfigEntity = WidgetConfigEntity(
        appWidgetId = config.appWidgetId,
        displayName = config.displayName.trim().ifBlank { config.archetype.defaultDisplayName },
        archetype = config.archetype.name,
        gridColumnsPhone = config.canvasSpec.columnsPhone,
        gridColumnsDesktop = config.canvasSpec.columnsDesktop,
        canvasSpecJson = json.encodeToString(config.canvasSpec),
        themeTokensJson = json.encodeToString(config.themeTokens.clamped()),
        containerSurfaceStyle = config.containerSurfaceStyle.name,
        profileId = config.profileId,
        showSettingsGear = config.showSettingsGear,
        updatedAtEpochMs = System.currentTimeMillis(),
    )

    fun buildDefaultConfig(
        appWidgetId: Int,
        archetype: WidgetArchetype,
        skinPack: SkinPack = BuiltInSkinPacks.frostedGlassDeck,
        defaultFolderId: String? = null,
    ): DecodedWidgetConfig {
        val canvas = when (archetype) {
            WidgetArchetype.FULL_DECK -> skinPack.sampleCanvasSpec.copy(
                tiles = skinPack.sampleCanvasSpec.tiles.map { t ->
                    if (t.moduleType == WidgetModuleType.SMART_FOLDER && t.folderId == null) {
                        t.copy(folderId = defaultFolderId)
                    } else {
                        t
                    }
                },
            )
            else -> defaultCanvasForArchetype(archetype, defaultFolderId)
        }
        return DecodedWidgetConfig(
            appWidgetId = appWidgetId,
            displayName = archetype.defaultDisplayName,
            archetype = archetype,
            canvasSpec = canvas,
            themeTokens = skinPack.themeTokens,
            containerSurfaceStyle = skinPack.containerSurfaceStyle,
            profileId = "default",
            showSettingsGear = archetype != WidgetArchetype.COMMAND_PILL,
            updatedAtEpochMs = System.currentTimeMillis(),
        )
    }

    fun defaultCanvasForArchetype(
        archetype: WidgetArchetype,
        defaultFolderId: String?,
    ): GridCanvasSpec = when (archetype) {
        WidgetArchetype.FULL_DECK -> BuiltInSkinPacks.frostedGlassDeck.sampleCanvasSpec
        WidgetArchetype.MODULAR_GRID -> GridCanvasSpec(
            columnsPhone = 4,
            columnsDesktop = 6,
            tiles = listOf(
                GridTileSpec("mod_clock", WidgetModuleType.CLOCK, 0, 0, 2, 1),
                GridTileSpec("mod_telemetry", WidgetModuleType.TELEMETRY, 2, 0, 2, 1),
                GridTileSpec("mod_notes", WidgetModuleType.NOTES, 0, 1, 4, 1),
            ),
        )
        WidgetArchetype.SMART_FOLDER_TILE -> GridCanvasSpec(
            columnsPhone = 2,
            columnsDesktop = 2,
            tiles = listOf(
                GridTileSpec("fld_tile", WidgetModuleType.SMART_FOLDER, 0, 0, 2, 1, folderId = defaultFolderId),
            ),
        )
        WidgetArchetype.COMMAND_PILL -> GridCanvasSpec(
            columnsPhone = 4,
            columnsDesktop = 4,
            tiles = listOf(
                GridTileSpec("cmd_tile", WidgetModuleType.COMMAND_PILL, 0, 0, 4, 1),
            ),
        )
    }
}
