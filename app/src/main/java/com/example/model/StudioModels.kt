package com.example.model

import androidx.compose.runtime.Immutable

enum class ModuleCategory(val label: String, val folderName: String) {
    INSTRUMENT("Instruments", "Instruments"),
    EFFECT("Effects", "Effects"),
    THIRD_PARTY("3rd-Party FX", "Gross Beat"),
}

enum class PresetFolder(val displayName: String, val diskPath: String) {
    INSTRUMENTS("My Presets / Instruments", "My Presets/Instruments"),
    EFFECTS("My Presets / Effects", "My Presets/Effects"),
    GROSS_BEAT("My Presets / Gross Beat", "My Presets/Gross Beat"),
    NEXUS_STYLE("My Presets / Nexus Style", "My Presets/Nexus Style");

    companion object {
        fun fromDiskPath(path: String): PresetFolder {
            return entries.firstOrNull {
                path.contains(it.diskPath, ignoreCase = true) ||
                    path.equals(it.name, ignoreCase = true)
            } ?: EFFECTS
        }
    }
}

enum class EngineType {
    // Instruments
    HARMOR, SYTRUS, HARMLESS, THREE_X_OSC, FLEX, DIRECTWAVE, FPC, NEXUS_ROMPLER,
    // Effects
    PEQ2, DELAY3, REEVERB2, CHORUS, FLANGER, PHASER, DISTORTION, BLOOD_OVERDRIVE,
    WAVESHAPER, MAXIMUS, LIMITER, COMPRESSOR, MULTIBAND_COMP, SOUNDGOODIZER,
    STEREO_ENHANCER, BALANCE, GROSS_BEAT, EFFECTOR, SLICER, EDISON, NEWTONE, VOCODEX,
    // Third-party style
    GROSS_BEAT_GATE, EFFECTRIX, GLITCH2, KICKSTART, VALHALLA, RC20,
}

enum class ParamFormat {
    PERCENT, HERTZ, MS, DB, RATIO, PAN, SEMITONES, BPM_DIV, MODE_INDEX, NORMALIZED
}

@Immutable
data class ParamDef(
    val id: String,
    val name: String,
    val shortLabel: String,
    val defaultValue: Float = 0.5f, // Always normalized 0f..1f for uniform storage & automation
    val minDisplay: Float = 0f,
    val maxDisplay: Float = 100f,
    val unit: String = "%",
    val format: ParamFormat = ParamFormat.PERCENT,
) {
    fun formatValue(normalized: Float): String {
        val v = normalized.coerceIn(0f, 1f)
        val scaled = minDisplay + (maxDisplay - minDisplay) * v
        return when (format) {
            ParamFormat.PERCENT -> "${scaled.toInt()}%"
            ParamFormat.HERTZ -> if (scaled >= 1000f) String.format("%.1fkHz", scaled / 1000f) else "${scaled.toInt()}Hz"
            ParamFormat.MS -> if (scaled >= 1000f) String.format("%.2fs", scaled / 1000f) else "${scaled.toInt()}ms"
            ParamFormat.DB -> String.format("%+.1fdB", scaled)
            ParamFormat.RATIO -> String.format("%.1f:1", scaled)
            ParamFormat.PAN -> {
                val p = (scaled).toInt()
                when {
                    p < -2 -> "L${-p}"
                    p > 2 -> "R$p"
                    else -> "C"
                }
            }
            ParamFormat.SEMITONES -> String.format("%+d st", scaled.toInt())
            ParamFormat.BPM_DIV -> {
                val divs = arrayOf("1/16", "1/8", "1/8D", "1/4", "1/4D", "1/2", "1 Bar", "2 Bars")
                divs[(v * (divs.size - 1)).toInt().coerceIn(0, divs.lastIndex)]
            }
            ParamFormat.MODE_INDEX -> {
                val idx = scaled.toInt().coerceAtLeast(1)
                "M$idx"
            }
            ParamFormat.NORMALIZED -> String.format("%.2f", v)
        }
    }
}

@Immutable
data class ModuleDef(
    val id: String,
    val name: String,
    val shortName: String,
    val category: ModuleCategory,
    val defaultFolder: PresetFolder,
    val engineType: EngineType,
    val description: String,
    val badge: String,
    val presetCategories: List<String>,
    val params: List<ParamDef>,
    val vstEquivalents: List<String> = emptyList(),
)

@Immutable
data class Preset(
    val id: String,
    val name: String,
    val moduleId: String,
    val category: String,
    val folder: PresetFolder,
    val author: String,
    val isFactory: Boolean,
    val isFavorite: Boolean = false,
    val createdAt: Long = 0L,
    val sourceFormat: String = "flmpst",
    val params: Map<String, Float>,
)

@Immutable
data class FlmpstDocument(
    val formatVersion: Int = 1,
    val app: String = "PatchRack",
    val presetName: String,
    val moduleId: String,
    val moduleName: String,
    val category: String,
    val folder: String,
    val author: String = "User",
    val sourceFormat: String = "flmpst",
    val convertedFromVst: String? = null,
    val params: Map<String, Float>,
    val savedAt: Long = System.currentTimeMillis(),
)

@Immutable
data class RackNode(
    val id: String,
    val moduleId: String,
    val label: String,
    val bypassed: Boolean = false,
    val posX: Float = 0.5f, // 0f..1f relative canvas coords
    val posY: Float = 0.5f,
    val activePresetName: String = "Init",
    val params: Map<String, Float>,
)

@Immutable
data class PatchCable(
    val id: String,
    val fromNodeId: String,
    val toNodeId: String,
    val gain: Float = 1f,
    val isSidechain: Boolean = false,
)

@Immutable
data class AutomationClip(
    val id: String,
    val name: String,
    val targetNodeId: String,
    val targetParamId: String,
    val targetLabel: String,
    val rateBeats: Float = 4f, // 1, 2, 4, 8 beats loop
    val depth: Float = 1f,
    val enabled: Boolean = true,
    val points: List<Float>, // 16 normalized control points 0f..1f
)

@Immutable
data class SidechainState(
    val enabled: Boolean = true,
    val source: String = "Kick Bus",
    val threshold: Float = 0.35f,
    val ratio: Float = 0.65f,
    val attackMs: Float = 0.12f,
    val releaseMs: Float = 0.38f,
    val depth: Float = 0.68f,
    val tempoSync: Boolean = true,
)

@Immutable
data class FstConversionResult(
    val success: Boolean,
    val fileName: String,
    val headerMagic: String,
    val ppq: Int,
    val channelCount: Int,
    val detectedPluginName: String,
    val mappedModuleId: String,
    val mappedModuleName: String,
    val isVstReplacedByDsp: Boolean,
    val explanation: String,
    val extractedEvents: List<String>,
    val convertedParams: Map<String, Float>,
    val suggestedPresetName: String,
    val targetFolder: PresetFolder,
)

enum class AppTab(val label: String) {
    RACK("Rack"),
    PRESETS("Presets"),
    PATCHER("Patcher"),
    AUTO("Auto"),
    TOOLS("Tools"),
}

const val MASTER_NODE_ID = "node_master"
