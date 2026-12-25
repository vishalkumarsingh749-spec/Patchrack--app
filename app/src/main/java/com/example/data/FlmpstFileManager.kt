package com.example.data

import android.content.Context
import com.example.model.FlmpstDocument
import com.example.model.ModuleCatalog
import com.example.model.Preset
import com.example.model.PresetFactory
import com.example.model.PresetFolder
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.io.File

class FlmpstFileManager(private val context: Context) {

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val docAdapter = moshi.adapter(FlmpstDocument::class.java).indent("  ")

    val rootDir: File
        get() = File(context.filesDir, "My Presets")

    fun ensurePackFoldersAndSeedStarters() {
        PresetFolder.entries.forEach { folder ->
            val dir = File(context.filesDir, folder.diskPath)
            if (!dir.exists()) dir.mkdirs()
        }

        // Seed signature starter .flmpst files once if folders are empty so users see real files immediately
        val marker = File(rootDir, ".seeded_v1")
        if (!marker.exists()) {
            val signatures = PresetFactory.getSignaturePresets()
            signatures.forEach { preset ->
                savePresetFile(preset, overwrite = false)
            }
            try {
                marker.writeText("ok")
            } catch (_: Exception) {
            }
        }
    }

    fun sanitizeFileName(name: String): String {
        val cleaned = name.replace(Regex("[^a-zA-Z0-9 _-]"), "").trim()
        return (if (cleaned.isEmpty()) "Untitled Preset" else cleaned).take(48)
    }

    fun savePresetFile(preset: Preset, overwrite: Boolean = true): File {
        val dir = File(context.filesDir, preset.folder.diskPath)
        if (!dir.exists()) dir.mkdirs()
        val file = File(dir, "${sanitizeFileName(preset.name)}.flmpst")
        if (overwrite || !file.exists()) {
            val json = serializePreset(preset)
            file.writeText(json)
        }
        return file
    }

    fun deletePresetFile(preset: Preset) {
        val dir = File(context.filesDir, preset.folder.diskPath)
        val file = File(dir, "${sanitizeFileName(preset.name)}.flmpst")
        if (file.exists()) file.delete()
    }

    fun serializePreset(preset: Preset, convertedFromVst: String? = null): String {
        val mod = ModuleCatalog.get(preset.moduleId)
        val doc = FlmpstDocument(
            formatVersion = 1,
            app = "PatchRack",
            presetName = preset.name,
            moduleId = preset.moduleId,
            moduleName = mod.name,
            category = preset.category,
            folder = preset.folder.diskPath,
            author = preset.author,
            sourceFormat = preset.sourceFormat,
            convertedFromVst = convertedFromVst,
            params = preset.params,
            savedAt = if (preset.createdAt > 0L) preset.createdAt else System.currentTimeMillis(),
        )
        return docAdapter.toJson(doc)
    }

    fun parseFlmpstJson(rawJson: String, fallbackName: String = "Imported Preset"): Preset? {
        return try {
            val doc = docAdapter.fromJson(rawJson) ?: return null
            val mod = ModuleCatalog.get(doc.moduleId)
            val defaults = ModuleCatalog.defaultParamsFor(mod.id).toMutableMap()
            doc.params.forEach { (k, v) ->
                if (defaults.containsKey(k)) {
                    defaults[k] = v.coerceIn(0f, 1f)
                }
            }
            Preset(
                id = "usr_${System.currentTimeMillis()}_${doc.presetName.hashCode()}",
                name = doc.presetName.ifBlank { fallbackName },
                moduleId = mod.id,
                category = doc.category.ifBlank { mod.presetCategories.first() },
                folder = PresetFolder.fromDiskPath(doc.folder),
                author = doc.author.ifBlank { "Imported" },
                isFactory = false,
                createdAt = System.currentTimeMillis(),
                sourceFormat = doc.sourceFormat.ifBlank { "flmpst" },
                params = defaults,
            )
        } catch (_: Exception) {
            null
        }
    }

    fun listFolderFiles(folder: PresetFolder): List<File> {
        val dir = File(context.filesDir, folder.diskPath)
        if (!dir.exists()) return emptyList()
        return dir.listFiles { f -> f.isFile && f.extension.equals("flmpst", ignoreCase = true) }
            ?.sortedBy { it.name.lowercase() }
            .orEmpty()
    }
}
