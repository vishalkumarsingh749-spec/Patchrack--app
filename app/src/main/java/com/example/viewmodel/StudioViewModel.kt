package com.example.viewmodel

import android.app.Application
import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.AudioDspEngine
import com.example.audio.AudioTelemetry
import com.example.data.FlmpstFileManager
import com.example.data.FstConverter
import com.example.data.PatchRackDatabase
import com.example.data.StudioRepository
import com.example.model.AppTab
import com.example.model.AutomationClip
import com.example.model.FstConversionResult
import com.example.model.MASTER_NODE_ID
import com.example.model.ModuleCatalog
import com.example.model.ModuleCategory
import com.example.model.PatchCable
import com.example.model.Preset
import com.example.model.PresetFactory
import com.example.model.PresetFolder
import com.example.model.RackNode
import com.example.model.SidechainState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

data class StudioUiState(
    val activeTab: AppTab = AppTab.RACK,
    val isPlaying: Boolean = false,
    val bpm: Float = 128f,
    val masterGain: Float = 0.78f,
    val octave: Int = 4,
    val nodes: List<RackNode> = emptyList(),
    val cables: List<PatchCable> = emptyList(),
    val selectedNodeId: String = "",
    val automationClips: List<AutomationClip> = emptyList(),
    val selectedClipId: String = "",
    val sidechain: SidechainState = SidechainState(),
    val presetModuleFilter: String? = null, // null = All
    val presetFolderFilter: PresetFolder? = null,
    val presetCategoryFilter: String = "All",
    val presetSearchQuery: String = "",
    val showFavoritesOnly: Boolean = false,
    val pendingExportPreset: Preset? = null,
    val lastFstResult: FstConversionResult? = null,
    val folderFileCounts: Map<PresetFolder, List<File>> = emptyMap(),
    val connectingFromNodeId: String? = null,
)

class StudioViewModel(application: Application) : AndroidViewModel(application) {

    private val fileManager = FlmpstFileManager(application.applicationContext)
    private val database = PatchRackDatabase.getInstance(application.applicationContext)
    private val repository = StudioRepository(database.presetDao(), fileManager)
    val audioEngine = AudioDspEngine()

    private val _uiState = MutableStateFlow(StudioUiState())
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    val allPresets: StateFlow<List<Preset>> = repository.allPresetsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val telemetry: StateFlow<AudioTelemetry> = audioEngine.telemetry

    private val _snackbar = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbar: SharedFlow<String> = _snackbar.asSharedFlow()

    init {
        val defaultRack = buildDefaultRack()
        _uiState.value = defaultRack
        syncEngine()
        audioEngine.start()

        viewModelScope.launch(Dispatchers.Default) {
            // Warm up full 1,944-preset catalog in the background so the first frame renders instantaneously.
            PresetFactory.allFactoryPresets
            fileManager.ensurePackFoldersAndSeedStarters()
            refreshFolderFiles()
        }

        viewModelScope.launch {
            repository.automationClipsFlow.collect { saved ->
                if (saved.isNotEmpty()) {
                    _uiState.update { state ->
                        val merged = (defaultRack.automationClips + saved).distinctBy { it.id }
                        state.copy(
                            automationClips = merged,
                            selectedClipId = state.selectedClipId.ifEmpty { merged.first().id },
                        )
                    }
                    syncEngine()
                }
            }
        }
    }

    private fun buildDefaultRack(): StudioUiState {
        val nexusPreset = PresetFactory.fastStarterPreset("nexus_style", "Trance Lead")
        val delayPreset = PresetFactory.fastStarterPreset("fruity_delay3", "Choongtai Delay")
        val grossPreset = PresetFactory.fastStarterPreset("gross_beat_gate", "Choongtai Gross Beat")
        val valhallaPreset = PresetFactory.fastStarterPreset("valhalla", "Sunday Pyar Shimmer")

        val n1 = RackNode(
            id = "node_nexus",
            moduleId = "nexus_style",
            label = "Nexus Style",
            posX = 0.16f,
            posY = 0.24f,
            activePresetName = nexusPreset?.name ?: "Trance Lead",
            params = nexusPreset?.params ?: ModuleCatalog.defaultParamsFor("nexus_style"),
        )
        val n2 = RackNode(
            id = "node_delay3",
            moduleId = "fruity_delay3",
            label = "Delay 3",
            posX = 0.48f,
            posY = 0.18f,
            activePresetName = delayPreset?.name ?: "Choongtai Delay",
            params = delayPreset?.params ?: ModuleCatalog.defaultParamsFor("fruity_delay3"),
        )
        val n3 = RackNode(
            id = "node_gross",
            moduleId = "gross_beat_gate",
            label = "GB Time Gate",
            posX = 0.48f,
            posY = 0.56f,
            activePresetName = grossPreset?.name ?: "Choongtai Gross Beat",
            params = grossPreset?.params ?: ModuleCatalog.defaultParamsFor("gross_beat_gate"),
        )
        val n4 = RackNode(
            id = "node_valhalla",
            moduleId = "valhalla",
            label = "Valhalla FX",
            posX = 0.80f,
            posY = 0.34f,
            activePresetName = valhallaPreset?.name ?: "Sunday Pyar Shimmer",
            params = valhallaPreset?.params ?: ModuleCatalog.defaultParamsFor("valhalla"),
        )
        val n5 = RackNode(
            id = "node_maximus",
            moduleId = "maximus",
            label = "Maximus",
            posX = 0.80f,
            posY = 0.72f,
            activePresetName = "Init Master",
            params = ModuleCatalog.defaultParamsFor("maximus"),
        )

        val cables = listOf(
            PatchCable("c1", n1.id, n2.id),
            PatchCable("c2", n2.id, n3.id),
            PatchCable("c3", n3.id, n4.id),
            PatchCable("c4", n4.id, n5.id),
            PatchCable("c5", n5.id, MASTER_NODE_ID),
        )

        val autoClip = AutomationClip(
            id = "auto_cutoff_default",
            name = "Filter Sweep",
            targetNodeId = n1.id,
            targetParamId = "cutoff",
            targetLabel = "Nexus • Cutoff",
            rateBeats = 4f,
            depth = 0.65f,
            enabled = true,
            points = listOf(0.28f, 0.34f, 0.46f, 0.62f, 0.78f, 0.88f, 0.94f, 0.86f, 0.70f, 0.55f, 0.48f, 0.62f, 0.80f, 0.92f, 0.58f, 0.30f),
        )

        return StudioUiState(
            nodes = listOf(n1, n2, n3, n4, n5),
            cables = cables,
            selectedNodeId = n1.id,
            automationClips = listOf(autoClip),
            selectedClipId = autoClip.id,
        )
    }

    private fun syncEngine() {
        val st = _uiState.value
        audioEngine.isPlaying = st.isPlaying
        audioEngine.bpm = st.bpm
        audioEngine.masterGain = st.masterGain
        audioEngine.updateGraph(st.nodes, st.cables, st.automationClips, st.sidechain)
    }

    fun selectTab(tab: AppTab) {
        _uiState.update { it.copy(activeTab = tab, connectingFromNodeId = null) }
    }

    fun togglePlay() {
        val nextPlaying = !_uiState.value.isPlaying
        if (nextPlaying) audioEngine.ensureStarted()
        _uiState.update { it.copy(isPlaying = nextPlaying) }
        syncEngine()
    }

    fun stopPlayback() {
        _uiState.update { it.copy(isPlaying = false) }
        syncEngine()
    }

    fun changeBpm(delta: Float) {
        _uiState.update { it.copy(bpm = (it.bpm + delta).coerceIn(60f, 200f)) }
        syncEngine()
    }

    fun setMasterGain(gain: Float) {
        _uiState.update { it.copy(masterGain = gain.coerceIn(0f, 1f)) }
        syncEngine()
    }

    fun shiftOctave(delta: Int) {
        _uiState.update { it.copy(octave = (it.octave + delta).coerceIn(2, 6)) }
    }

    fun selectNode(nodeId: String) {
        _uiState.update { it.copy(selectedNodeId = nodeId) }
    }

    fun updateParam(nodeId: String, paramId: String, value: Float) {
        val clamped = value.coerceIn(0f, 1f)
        _uiState.update { state ->
            state.copy(
                nodes = state.nodes.map { node ->
                    if (node.id == nodeId) {
                        node.copy(params = node.params + (paramId to clamped))
                    } else {
                        node
                    }
                },
            )
        }
        syncEngine()
    }

    fun toggleBypass(nodeId: String) {
        _uiState.update { state ->
            state.copy(
                nodes = state.nodes.map {
                    if (it.id == nodeId) it.copy(bypassed = !it.bypassed) else it
                },
            )
        }
        syncEngine()
    }

    fun addModuleToRack(moduleId: String) {
        val mod = ModuleCatalog.get(moduleId)
        val firstPreset = PresetFactory.forModule(moduleId).firstOrNull()
        val newNode = RackNode(
            id = "node_${UUID.randomUUID().toString().take(8)}",
            moduleId = mod.id,
            label = mod.shortName,
            posX = (0.22f + (_uiState.value.nodes.size % 4) * 0.18f).coerceIn(0.14f, 0.86f),
            posY = (0.28f + ((_uiState.value.nodes.size / 4) % 3) * 0.24f).coerceIn(0.18f, 0.82f),
            activePresetName = firstPreset?.name ?: "Init",
            params = firstPreset?.params ?: ModuleCatalog.defaultParamsFor(mod.id),
        )
        _uiState.update { state ->
            val newCables = state.cables.toMutableList()
            if (mod.category == ModuleCategory.INSTRUMENT) {
                val target = state.nodes.firstOrNull { ModuleCatalog.get(it.moduleId).category != ModuleCategory.INSTRUMENT }?.id ?: MASTER_NODE_ID
                newCables.add(PatchCable("c_${UUID.randomUUID().toString().take(6)}", newNode.id, target))
            } else {
                // Splice right before MASTER for instant audible processing
                val toMaster = newCables.firstOrNull { it.toNodeId == MASTER_NODE_ID }
                if (toMaster != null) {
                    newCables.remove(toMaster)
                    newCables.add(PatchCable("c_${UUID.randomUUID().toString().take(6)}", toMaster.fromNodeId, newNode.id))
                }
                newCables.add(PatchCable("c_${UUID.randomUUID().toString().take(6)}", newNode.id, MASTER_NODE_ID))
            }
            state.copy(
                nodes = state.nodes + newNode,
                cables = newCables,
                selectedNodeId = newNode.id,
            )
        }
        syncEngine()
        emitMessage("Added ${mod.name} to rack")
    }

    fun removeNode(nodeId: String) {
        _uiState.update { state ->
            if (state.nodes.size <= 1) return@update state
            val incoming = state.cables.filter { it.toNodeId == nodeId }
            val outgoing = state.cables.filter { it.fromNodeId == nodeId }
            val remainingCables = state.cables.filter { it.fromNodeId != nodeId && it.toNodeId != nodeId }.toMutableList()
            // Heal chain so audio still reaches next node
            if (incoming.isNotEmpty() && outgoing.isNotEmpty()) {
                remainingCables.add(
                    PatchCable("c_${UUID.randomUUID().toString().take(6)}", incoming.first().fromNodeId, outgoing.first().toNodeId),
                )
            }
            val remainingNodes = state.nodes.filter { it.id != nodeId }
            state.copy(
                nodes = remainingNodes,
                cables = remainingCables,
                selectedNodeId = if (state.selectedNodeId == nodeId) remainingNodes.first().id else state.selectedNodeId,
                automationClips = state.automationClips.filter { it.targetNodeId != nodeId },
            )
        }
        syncEngine()
    }

    fun moveNode(nodeId: String, posX: Float, posY: Float) {
        _uiState.update { state ->
            state.copy(
                nodes = state.nodes.map {
                    if (it.id == nodeId) it.copy(posX = posX.coerceIn(0.08f, 0.92f), posY = posY.coerceIn(0.10f, 0.88f)) else it
                },
            )
        }
    }

    fun startOrFinishConnect(nodeId: String) {
        val currentFrom = _uiState.value.connectingFromNodeId
        if (currentFrom == null) {
            if (nodeId == MASTER_NODE_ID) return
            _uiState.update { it.copy(connectingFromNodeId = nodeId) }
        } else if (currentFrom == nodeId) {
            _uiState.update { it.copy(connectingFromNodeId = null) }
        } else {
            _uiState.update { state ->
                val exists = state.cables.any { it.fromNodeId == currentFrom && it.toNodeId == nodeId }
                val updated = if (exists) {
                    state.cables.filterNot { it.fromNodeId == currentFrom && it.toNodeId == nodeId }
                } else {
                    state.cables + PatchCable("c_${UUID.randomUUID().toString().take(6)}", currentFrom, nodeId)
                }
                state.copy(cables = updated, connectingFromNodeId = null)
            }
            syncEngine()
        }
    }

    fun removeCable(cableId: String) {
        _uiState.update { it.copy(cables = it.cables.filterNot { c -> c.id == cableId }) }
        syncEngine()
        emitMessage("Cable disconnected")
    }

    fun applyChainTemplate(templateName: String) {
        _uiState.update { state ->
            when (templateName) {
                "Parallel FX" -> {
                    val inst = state.nodes.firstOrNull { ModuleCatalog.get(it.moduleId).category == ModuleCategory.INSTRUMENT } ?: return@update state
                    val fxs = state.nodes.filter { it.id != inst.id }
                    val newCables = mutableListOf<PatchCable>()
                    fxs.forEach { fx ->
                        newCables.add(PatchCable("c_${UUID.randomUUID().toString().take(6)}", inst.id, fx.id))
                        newCables.add(PatchCable("c_${UUID.randomUUID().toString().take(6)}", fx.id, MASTER_NODE_ID))
                    }
                    state.copy(cables = newCables)
                }
                "Serial Chain" -> {
                    val ordered = state.nodes.sortedBy { ModuleCatalog.get(it.moduleId).category.ordinal }
                    val newCables = mutableListOf<PatchCable>()
                    for (i in 0 until ordered.lastIndex) {
                        newCables.add(PatchCable("c_${UUID.randomUUID().toString().take(6)}", ordered[i].id, ordered[i + 1].id))
                    }
                    if (ordered.isNotEmpty()) {
                        newCables.add(PatchCable("c_${UUID.randomUUID().toString().take(6)}", ordered.last().id, MASTER_NODE_ID))
                    }
                    state.copy(cables = newCables)
                }
                else -> state
            }
        }
        syncEngine()
        emitMessage("Applied $templateName routing")
    }

    // ==================== PRESET BROWSER ====================
    fun setPresetModuleFilter(moduleId: String?) {
        _uiState.update { it.copy(presetModuleFilter = moduleId, presetCategoryFilter = "All") }
    }

    fun setPresetFolderFilter(folder: PresetFolder?) {
        _uiState.update { it.copy(presetFolderFilter = folder, presetCategoryFilter = "All") }
    }

    fun setPresetCategoryFilter(category: String) {
        _uiState.update { it.copy(presetCategoryFilter = category) }
    }

    fun setPresetSearchQuery(query: String) {
        _uiState.update { it.copy(presetSearchQuery = query) }
    }

    fun toggleFavoritesOnly() {
        _uiState.update { it.copy(showFavoritesOnly = !it.showFavoritesOnly) }
    }

    fun loadPreset(preset: Preset, switchToRack: Boolean = true) {
        _uiState.update { state ->
            val existingNode = state.nodes.firstOrNull { it.moduleId == preset.moduleId }
            if (existingNode != null) {
                state.copy(
                    nodes = state.nodes.map {
                        if (it.id == existingNode.id) {
                            it.copy(
                                activePresetName = preset.name,
                                params = ModuleCatalog.defaultParamsFor(preset.moduleId) + preset.params,
                            )
                        } else it
                    },
                    selectedNodeId = existingNode.id,
                    activeTab = if (switchToRack) AppTab.RACK else state.activeTab,
                )
            } else {
                val mod = ModuleCatalog.get(preset.moduleId)
                val newNode = RackNode(
                    id = "node_${UUID.randomUUID().toString().take(8)}",
                    moduleId = mod.id,
                    label = mod.shortName,
                    posX = 0.5f,
                    posY = 0.4f,
                    activePresetName = preset.name,
                    params = ModuleCatalog.defaultParamsFor(mod.id) + preset.params,
                )
                val newCables = state.cables.toMutableList()
                val toMaster = newCables.firstOrNull { it.toNodeId == MASTER_NODE_ID }
                if (mod.category != ModuleCategory.INSTRUMENT && toMaster != null) {
                    newCables.remove(toMaster)
                    newCables.add(PatchCable("c_${UUID.randomUUID().toString().take(6)}", toMaster.fromNodeId, newNode.id))
                }
                newCables.add(PatchCable("c_${UUID.randomUUID().toString().take(6)}", newNode.id, MASTER_NODE_ID))
                state.copy(
                    nodes = state.nodes + newNode,
                    cables = newCables,
                    selectedNodeId = newNode.id,
                    activeTab = if (switchToRack) AppTab.RACK else state.activeTab,
                )
            }
        }
        syncEngine()
        emitMessage("Loaded '${preset.name}' (${ModuleCatalog.get(preset.moduleId).shortName})")
    }

    fun saveCurrentPreset(name: String, category: String, folder: PresetFolder) {
        val node = _uiState.value.nodes.firstOrNull { it.id == _uiState.value.selectedNodeId } ?: return
        val preset = Preset(
            id = "usr_${System.currentTimeMillis()}",
            name = name.trim().ifBlank { "${node.label} Custom" },
            moduleId = node.moduleId,
            category = category,
            folder = folder,
            author = "User",
            isFactory = false,
            sourceFormat = "flmpst",
            params = node.params,
        )
        viewModelScope.launch {
            repository.saveUserPreset(preset)
            _uiState.update { state ->
                state.copy(
                    nodes = state.nodes.map {
                        if (it.id == node.id) it.copy(activePresetName = preset.name) else it
                    },
                )
            }
            refreshFolderFiles()
            emitMessage("Saved ${preset.name}.flmpst in ${folder.displayName}")
        }
    }

    fun deleteUserPreset(preset: Preset) {
        viewModelScope.launch {
            repository.deleteUserPreset(preset)
            refreshFolderFiles()
            emitMessage("Deleted ${preset.name}")
        }
    }

    fun toggleFavorite(preset: Preset) {
        viewModelScope.launch {
            repository.toggleFavorite(preset)
        }
    }

    fun buildExportJson(preset: Preset): String = fileManager.serializePreset(preset)

    fun setPendingExportPreset(preset: Preset?) {
        _uiState.update { it.copy(pendingExportPreset = preset) }
    }

    fun exportPresetToUri(resolver: ContentResolver, uri: Uri, preset: Preset) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val json = fileManager.serializePreset(preset)
                resolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                }
                emitMessage("Exported ${preset.name}.flmpst")
            } catch (e: Exception) {
                emitMessage("Export failed: ${e.message}")
            }
        }
    }

    fun importFlmpstFromUri(resolver: ContentResolver, uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val content = resolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: return@launch
                val displayName = queryFileName(resolver, uri).substringBeforeLast(".")
                val parsed = fileManager.parseFlmpstJson(content, displayName)
                if (parsed != null) {
                    repository.saveUserPreset(parsed)
                    refreshFolderFiles()
                    withContext(Dispatchers.Main) {
                        loadPreset(parsed, switchToRack = true)
                    }
                    emitMessage("Imported ${parsed.name}.flmpst")
                } else {
                    emitMessage("Invalid .flmpst file format")
                }
            } catch (e: Exception) {
                emitMessage("Import failed: ${e.message}")
            }
        }
    }

    fun convertFstFromUri(resolver: ContentResolver, uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val bytes = resolver.openInputStream(uri)?.use { it.readBytes() } ?: return@launch
                val fileName = queryFileName(resolver, uri)
                val result = FstConverter.convert(bytes, fileName)
                _uiState.update { it.copy(lastFstResult = result) }
                emitMessage("Converted $fileName -> ${result.mappedModuleName}")
            } catch (e: Exception) {
                emitMessage("FST parse error: ${e.message}")
            }
        }
    }

    fun runBuiltInFstSample(sampleName: String, pluginName: String, knobs: List<Float>) {
        val bytes = FstConverter.buildSampleFstBytes(pluginName, knobs)
        val result = FstConverter.convert(bytes, "$sampleName.fst")
        _uiState.update { it.copy(lastFstResult = result) }
        emitMessage("Parsed $sampleName.fst -> ${result.mappedModuleName}")
    }

    fun saveConvertedFstAsFlmpst(result: FstConversionResult, customName: String = result.suggestedPresetName) {
        val mod = ModuleCatalog.get(result.mappedModuleId)
        val preset = Preset(
            id = "usr_fst_${System.currentTimeMillis()}",
            name = customName.ifBlank { result.suggestedPresetName },
            moduleId = result.mappedModuleId,
            category = mod.presetCategories.first(),
            folder = result.targetFolder,
            author = "FST Converter",
            isFactory = false,
            sourceFormat = "fst->flmpst",
            params = result.convertedParams,
        )
        viewModelScope.launch {
            repository.saveUserPreset(preset)
            refreshFolderFiles()
            loadPreset(preset, switchToRack = true)
            emitMessage("Saved converted preset '${preset.name}.flmpst'")
        }
    }

    fun loadFileFromPackFolder(file: File) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val json = file.readText()
                val parsed = fileManager.parseFlmpstJson(json, file.nameWithoutExtension)
                if (parsed != null) {
                    withContext(Dispatchers.Main) {
                        loadPreset(parsed, switchToRack = true)
                    }
                }
            } catch (_: Exception) {
                emitMessage("Could not read ${file.name}")
            }
        }
    }

    private fun refreshFolderFiles() {
        val map = PresetFolder.entries.associateWith { fileManager.listFolderFiles(it) }
        _uiState.update { it.copy(folderFileCounts = map) }
    }

    // ==================== AUTOMATION & SIDECHAIN ====================
    fun createOrSelectAutomation(nodeId: String, paramId: String) {
        val state = _uiState.value
        val existing = state.automationClips.firstOrNull { it.targetNodeId == nodeId && it.targetParamId == paramId }
        if (existing != null) {
            _uiState.update { it.copy(selectedClipId = existing.id, activeTab = AppTab.AUTO) }
            return
        }
        val node = state.nodes.firstOrNull { it.id == nodeId } ?: return
        val paramDef = ModuleCatalog.get(node.moduleId).params.firstOrNull { it.id == paramId } ?: return
        val clip = AutomationClip(
            id = "auto_${UUID.randomUUID().toString().take(8)}",
            name = "${paramDef.shortLabel} Auto",
            targetNodeId = nodeId,
            targetParamId = paramId,
            targetLabel = "${node.label} • ${paramDef.name}",
            rateBeats = 4f,
            depth = 0.8f,
            enabled = true,
            points = List(16) { idx -> (0.25f + 0.6f * kotlin.math.sin(idx / 15f * Math.PI).toFloat()).coerceIn(0f, 1f) },
        )
        _uiState.update {
            it.copy(
                automationClips = it.automationClips + clip,
                selectedClipId = clip.id,
                activeTab = AppTab.AUTO,
            )
        }
        syncEngine()
        viewModelScope.launch { repository.saveAutomationClip(clip) }
        emitMessage("Created automation clip for ${paramDef.name}")
    }

    fun selectAutomationClip(id: String) {
        _uiState.update { it.copy(selectedClipId = id) }
    }

    fun updateAutomationPoint(clipId: String, pointIndex: Int, value: Float) {
        _uiState.update { state ->
            state.copy(
                automationClips = state.automationClips.map { clip ->
                    if (clip.id == clipId && pointIndex in clip.points.indices) {
                        val pts = clip.points.toMutableList()
                        pts[pointIndex] = value.coerceIn(0f, 1f)
                        clip.copy(points = pts)
                    } else clip
                },
            )
        }
        syncEngine()
    }

    fun applyAutomationShape(clipId: String, shape: String) {
        val pts = when (shape) {
            "Ramp Up" -> List(16) { it / 15f }
            "Ramp Down" -> List(16) { 1f - it / 15f }
            "Sidechain" -> listOf(0.05f, 0.25f, 0.62f, 0.92f, 0.05f, 0.25f, 0.62f, 0.92f, 0.05f, 0.25f, 0.62f, 0.92f, 0.05f, 0.25f, 0.62f, 0.92f)
            "Sine" -> List(16) { 0.5f + 0.45f * kotlin.math.sin(it / 16f * 2.0 * Math.PI).toFloat() }
            "Gate" -> listOf(1f, 1f, 0f, 0f, 1f, 1f, 0f, 0f, 1f, 1f, 0f, 0f, 1f, 0f, 1f, 0f)
            "Stutter" -> listOf(1f, 0f, 1f, 0f, 1f, 1f, 0f, 1f, 0f, 1f, 0f, 1f, 1f, 0f, 0f, 1f)
            else -> List(16) { 0.5f }
        }
        _uiState.update { state ->
            state.copy(
                automationClips = state.automationClips.map {
                    if (it.id == clipId) it.copy(points = pts) else it
                },
            )
        }
        syncEngine()
        _uiState.value.automationClips.firstOrNull { it.id == clipId }?.let { clip ->
            viewModelScope.launch { repository.saveAutomationClip(clip) }
        }
    }

    fun updateAutomationMeta(clipId: String, rateBeats: Float? = null, depth: Float? = null, enabled: Boolean? = null) {
        var updatedClip: AutomationClip? = null
        _uiState.update { state ->
            state.copy(
                automationClips = state.automationClips.map { clip ->
                    if (clip.id == clipId) {
                        val c = clip.copy(
                            rateBeats = rateBeats ?: clip.rateBeats,
                            depth = depth ?: clip.depth,
                            enabled = enabled ?: clip.enabled,
                        )
                        updatedClip = c
                        c
                    } else clip
                },
            )
        }
        syncEngine()
        updatedClip?.let { clip ->
            viewModelScope.launch { repository.saveAutomationClip(clip) }
        }
    }

    fun deleteAutomationClip(clipId: String) {
        _uiState.update { state ->
            val left = state.automationClips.filterNot { it.id == clipId }
            state.copy(
                automationClips = left,
                selectedClipId = left.firstOrNull()?.id.orEmpty(),
            )
        }
        syncEngine()
        viewModelScope.launch { repository.deleteAutomationClip(clipId) }
    }

    fun updateSidechain(update: (SidechainState) -> SidechainState) {
        _uiState.update { it.copy(sidechain = update(it.sidechain)) }
        syncEngine()
    }

    private fun emitMessage(msg: String) {
        _snackbar.tryEmit(msg)
    }

    private fun queryFileName(resolver: ContentResolver, uri: Uri): String {
        resolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) {
                return cursor.getString(idx) ?: "preset"
            }
        }
        return uri.lastPathSegment ?: "preset"
    }

    override fun onCleared() {
        super.onCleared()
        audioEngine.stop()
    }
}
