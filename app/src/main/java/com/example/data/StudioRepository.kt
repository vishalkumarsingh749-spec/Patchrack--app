package com.example.data

import com.example.model.AutomationClip
import com.example.model.Preset
import com.example.model.PresetFactory
import com.example.model.PresetFolder
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.withContext

class StudioRepository(
    private val dao: PresetDao,
    val fileManager: FlmpstFileManager,
) {
    private val moshi: Moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    private val mapType = Types.newParameterizedType(Map::class.java, String::class.java, Float::class.javaObjectType)
    private val floatListType = Types.newParameterizedType(List::class.java, Float::class.javaObjectType)
    private val mapAdapter = moshi.adapter<Map<String, Float>>(mapType)
    private val listAdapter = moshi.adapter<List<Float>>(floatListType)

    val allPresetsFlow: Flow<List<Preset>> = combine(
        dao.getAllUserPresets(),
        dao.getAllFavoriteIds(),
    ) { userEntities, favIds ->
        val favSet = favIds.toSet()
        val userPresets = userEntities.map { it.toPreset(favSet.contains(it.id)) }
        val factoryPresets = PresetFactory.allFactoryPresets.map {
            if (favSet.contains(it.id)) it.copy(isFavorite = true) else it
        }
        userPresets + factoryPresets
    }

    val automationClipsFlow: Flow<List<AutomationClip>> =
        dao.getAllAutomationClips().combine(dao.getAllFavoriteIds()) { entities, _ ->
            entities.mapNotNull { it.toModel() }
        }

    suspend fun saveUserPreset(preset: Preset): Preset = withContext(Dispatchers.IO) {
        val cleanPreset = preset.copy(
            id = if (preset.id.startsWith("usr_")) preset.id else "usr_${System.currentTimeMillis()}_${preset.name.hashCode()}",
            isFactory = false,
            createdAt = System.currentTimeMillis(),
        )
        fileManager.savePresetFile(cleanPreset, overwrite = true)
        dao.insertUserPreset(cleanPreset.toEntity())
        cleanPreset
    }

    suspend fun deleteUserPreset(preset: Preset) = withContext(Dispatchers.IO) {
        if (!preset.isFactory) {
            dao.deleteUserPreset(preset.id)
            fileManager.deletePresetFile(preset)
        }
    }

    suspend fun toggleFavorite(preset: Preset) = withContext(Dispatchers.IO) {
        if (preset.isFavorite) {
            dao.removeFavorite(preset.id)
        } else {
            dao.addFavorite(FavoritePresetEntity(presetId = preset.id))
        }
    }

    suspend fun saveAutomationClip(clip: AutomationClip) = withContext(Dispatchers.IO) {
        dao.insertAutomationClip(
            AutomationClipEntity(
                id = clip.id,
                name = clip.name,
                targetNodeId = clip.targetNodeId,
                targetParamId = clip.targetParamId,
                targetLabel = clip.targetLabel,
                rateBeats = clip.rateBeats,
                depth = clip.depth,
                enabled = clip.enabled,
                pointsJson = listAdapter.toJson(clip.points),
            ),
        )
    }

    suspend fun deleteAutomationClip(id: String) = withContext(Dispatchers.IO) {
        dao.deleteAutomationClip(id)
    }

    private fun UserPresetEntity.toPreset(isFav: Boolean): Preset {
        val params = try {
            mapAdapter.fromJson(paramsJson) ?: emptyMap()
        } catch (_: Exception) {
            emptyMap()
        }
        return Preset(
            id = id,
            name = name,
            moduleId = moduleId,
            category = category,
            folder = PresetFolder.fromDiskPath(folderPath),
            author = author,
            isFactory = false,
            isFavorite = isFav || isFavorite,
            createdAt = createdAt,
            sourceFormat = sourceFormat,
            params = params,
        )
    }

    private fun Preset.toEntity(): UserPresetEntity = UserPresetEntity(
        id = id,
        name = name,
        moduleId = moduleId,
        category = category,
        folderPath = folder.diskPath,
        author = author,
        isFavorite = isFavorite,
        createdAt = createdAt,
        sourceFormat = sourceFormat,
        paramsJson = mapAdapter.toJson(params),
    )

    private fun AutomationClipEntity.toModel(): AutomationClip? {
        val pts = try {
            listAdapter.fromJson(pointsJson) ?: return null
        } catch (_: Exception) {
            return null
        }
        return AutomationClip(
            id = id,
            name = name,
            targetNodeId = targetNodeId,
            targetParamId = targetParamId,
            targetLabel = targetLabel,
            rateBeats = rateBeats,
            depth = depth,
            enabled = enabled,
            points = pts,
        )
    }
}
