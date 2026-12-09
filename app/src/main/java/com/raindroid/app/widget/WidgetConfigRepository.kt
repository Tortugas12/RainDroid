package com.raindroid.app.widget

import androidx.compose.runtime.Immutable
import com.raindroid.app.core.design.BuiltInSkinPacks
import com.raindroid.app.core.design.CardStyleOverride
import com.raindroid.app.core.design.SkinPack
import com.raindroid.app.core.design.SurfaceStyle
import com.raindroid.app.core.design.ThemeTokens
import com.raindroid.app.core.design.WidgetDesignTemplate
import com.raindroid.app.data.db.SavedWidgetDesignDao
import com.raindroid.app.data.db.SavedWidgetDesignEntity
import com.raindroid.app.data.db.StylePresetDao
import com.raindroid.app.data.db.StylePresetEntity
import com.raindroid.app.data.db.WidgetConfigDao
import com.raindroid.app.data.db.WidgetConfigEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

@Immutable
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
    private val savedWidgetDesignDao: SavedWidgetDesignDao,
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    companion object {
        const val DASHBOARD_WIDGET_ID = 0
    }

    @Volatile
    private var cachedDashboard: DecodedWidgetConfig? = null

    fun getCachedDashboardConfig(): DecodedWidgetConfig? = cachedDashboard

    val configsFlow: Flow<List<WidgetConfigEntity>> = widgetConfigDao.observeAll()
    val customPresetsFlow: Flow<List<StylePresetEntity>> = stylePresetDao.observeAll()
    val savedDesignsFlow: Flow<List<SavedWidgetDesignEntity>> = savedWidgetDesignDao.observeAll()

    suspend fun getAllRaw(): List<WidgetConfigEntity> = widgetConfigDao.getAll()

    suspend fun getAllPresetsRaw(): List<StylePresetEntity> = stylePresetDao.getAll()

    suspend fun getAllSavedDesignsRaw(): List<SavedWidgetDesignEntity> = savedWidgetDesignDao.getAll()

    suspend fun getExistingConfig(appWidgetId: Int): DecodedWidgetConfig? {
        return widgetConfigDao.getById(appWidgetId)?.let { decode(it) }
    }

    fun observeConfig(appWidgetId: Int): Flow<DecodedWidgetConfig?> {
        return widgetConfigDao.observeById(appWidgetId).map { entity -> entity?.let { decode(it) } }
    }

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

    suspend fun getOrCreateDashboardConfig(defaultFolderId: String? = null): DecodedWidgetConfig {
        val existing = widgetConfigDao.getById(DASHBOARD_WIDGET_ID)
        if (existing != null) {
            return decode(existing).also { cachedDashboard = it }
        }
        val migrated = widgetConfigDao.getAll()
            .maxByOrNull { it.updatedAtEpochMs }
            ?.let { decode(it).copy(appWidgetId = DASHBOARD_WIDGET_ID) }
        val created = migrated ?: buildDefaultConfig(
            appWidgetId = DASHBOARD_WIDGET_ID,
            archetype = WidgetArchetype.FULL_DECK,
            skinPack = BuiltInSkinPacks.frostedGlassDeck,
            defaultFolderId = defaultFolderId,
        )
        saveDashboardConfig(created)
        return created
    }

    fun observeDashboardConfig(): Flow<DecodedWidgetConfig?> {
        return widgetConfigDao.observeById(DASHBOARD_WIDGET_ID)
            .map { entity -> entity?.let { decode(it) } }
            .onEach { decoded ->
                if (decoded != null) {
                    cachedDashboard = decoded
                }
            }
    }

    suspend fun saveDashboardConfig(config: DecodedWidgetConfig) {
        val normalized = config.copy(
            appWidgetId = DASHBOARD_WIDGET_ID,
            updatedAtEpochMs = System.currentTimeMillis(),
        )
        cachedDashboard = normalized
        widgetConfigDao.upsert(encode(normalized))
    }

    suspend fun saveConfig(config: DecodedWidgetConfig) {
        if (config.appWidgetId == DASHBOARD_WIDGET_ID) {
            cachedDashboard = config
        }
        widgetConfigDao.upsert(encode(config))
    }

    suspend fun deleteConfig(appWidgetId: Int) {
        widgetConfigDao.deleteById(appWidgetId)
    }

    suspend fun saveWidgetDesign(
        config: DecodedWidgetConfig,
        designId: String? = null,
        category: String = "Custom",
    ): SavedWidgetDesignEntity {
        val entity = SavedWidgetDesignEntity(
            designId = designId ?: "design_${UUID.randomUUID().toString().take(8)}",
            name = config.displayName.trim().ifBlank { "Custom Widget" },
            category = category,
            archetype = config.archetype.name,
            canvasSpecJson = json.encodeToString(config.canvasSpec),
            themeTokensJson = json.encodeToString(config.themeTokens.clamped()),
            containerSurfaceStyle = config.containerSurfaceStyle.name,
            updatedAtEpochMs = System.currentTimeMillis(),
        )
        savedWidgetDesignDao.upsert(entity)
        return entity
    }

    suspend fun deleteSavedDesign(designId: String) {
        savedWidgetDesignDao.deleteById(designId)
    }

    fun decodeSavedDesign(entity: SavedWidgetDesignEntity): WidgetDesignTemplate {
        val archetype = runCatching { WidgetArchetype.valueOf(entity.archetype) }
            .getOrDefault(WidgetArchetype.FULL_DECK)
        val surface = runCatching { SurfaceStyle.valueOf(entity.containerSurfaceStyle) }
            .getOrDefault(SurfaceStyle.FROSTED_GLASS)
        val canvas = runCatching {
            json.decodeFromString<GridCanvasSpec>(
                GridLayoutReducer.migrateLegacyCanvasJson(entity.canvasSpecJson),
            )
        }.getOrDefault(defaultCanvasForArchetype(archetype, null))
        val tokens = runCatching { json.decodeFromString<ThemeTokens>(entity.themeTokensJson) }
            .getOrDefault(BuiltInSkinPacks.frostedGlassDeck.themeTokens)
        return WidgetDesignTemplate(
            designId = entity.designId,
            name = entity.name.ifBlank { "Custom Widget" },
            category = entity.category,
            tagline = "${canvas.tiles.size} cards · ${surface.displayName}",
            archetype = archetype,
            containerSurfaceStyle = surface,
            themeTokens = tokens.clamped(),
            canvasSpec = canvas,
            isBuiltIn = false,
        )
    }

    fun instantiateFromTemplate(
        appWidgetId: Int,
        template: WidgetDesignTemplate,
        defaultFolderId: String? = null,
    ): DecodedWidgetConfig {
        val normalizedCanvas = template.canvasSpec.copy(
            tiles = template.canvasSpec.tiles.map { t ->
                if (t.moduleType == WidgetModuleType.SMART_FOLDER && t.folderId == null) {
                    t.copy(folderId = defaultFolderId)
                } else {
                    t
                }
            },
        )
        return DecodedWidgetConfig(
            appWidgetId = appWidgetId,
            displayName = template.name,
            archetype = template.archetype,
            canvasSpec = normalizedCanvas,
            themeTokens = template.themeTokens.clamped(),
            containerSurfaceStyle = template.containerSurfaceStyle,
            profileId = "default",
            showSettingsGear = false,
            updatedAtEpochMs = System.currentTimeMillis(),
        )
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

    fun decode(entity: WidgetConfigEntity): DecodedWidgetConfig {
        val archetype = runCatching { WidgetArchetype.valueOf(entity.archetype) }
            .getOrDefault(WidgetArchetype.FULL_DECK)
        val surface = runCatching { SurfaceStyle.valueOf(entity.containerSurfaceStyle) }
            .getOrDefault(SurfaceStyle.FROSTED_GLASS)
        val canvas = runCatching {
            json.decodeFromString<GridCanvasSpec>(
                GridLayoutReducer.migrateLegacyCanvasJson(entity.canvasSpecJson),
            )
        }.getOrDefault(defaultCanvasForArchetype(archetype, null))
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
            showSettingsGear = false,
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
            minRows = 2,
            tiles = listOf(
                GridTileSpec("mod_clock", WidgetModuleType.CLOCK, 0, 0, 2, 1),
                GridTileSpec("mod_telemetry", WidgetModuleType.TELEMETRY, 2, 0, 2, 1),
                GridTileSpec("mod_notes", WidgetModuleType.NOTES, 0, 1, 4, 1),
            ),
        )
        WidgetArchetype.SMART_FOLDER_TILE -> GridCanvasSpec(
            columnsPhone = 2,
            columnsDesktop = 2,
            minRows = 1,
            tiles = listOf(
                GridTileSpec("fld_tile", WidgetModuleType.SMART_FOLDER, 0, 0, 2, 1, folderId = defaultFolderId),
            ),
        )
        WidgetArchetype.COMMAND_PILL -> GridCanvasSpec(
            columnsPhone = 4,
            columnsDesktop = 4,
            minRows = 1,
            tiles = listOf(
                GridTileSpec("cmd_tile", WidgetModuleType.COMMAND_PILL, 0, 0, 4, 1),
            ),
        )
    }
}
