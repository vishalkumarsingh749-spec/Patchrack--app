package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.audio.AudioTelemetry
import com.example.model.AppTab
import com.example.model.Preset
import com.example.ui.components.StereoVuMeter
import com.example.ui.components.WaveformOscilloscope
import com.example.ui.screens.AutomationScreen
import com.example.ui.screens.ModulePickerDialog
import com.example.ui.screens.PatcherScreen
import com.example.ui.screens.PresetBrowserScreen
import com.example.ui.screens.RackScreen
import com.example.ui.screens.SavePresetDialog
import com.example.ui.screens.ToolsScreen
import com.example.ui.theme.AmberDim
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.ConsoleBorder
import com.example.ui.theme.ModuleWell
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.PatchRackTheme
import com.example.ui.theme.RackSurface
import com.example.ui.theme.TealEffect
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.StudioViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PatchRackTheme {
                PatchRackApp()
            }
        }
    }
}

@Composable
private fun PatchRackApp(viewModel: StudioViewModel = viewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val allPresets by viewModel.allPresets.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val snackbarHostState = remember { SnackbarHostState() }
    var showModulePicker by remember { mutableStateOf(false) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var presetToExport by remember { mutableStateOf<Preset?>(null) }

    LaunchedEffect(Unit) {
        viewModel.snackbar.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // SAF Document Launchers (zero storage permissions needed!)
    val importFlmpstLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) viewModel.importFlmpstFromUri(context.contentResolver, uri)
    }

    val importFstLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) viewModel.convertFstFromUri(context.contentResolver, uri)
    }

    val exportFlmpstLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        val p = presetToExport
        if (uri != null && p != null) {
            viewModel.exportPresetToUri(context.contentResolver, uri, p)
        }
        presetToExport = null
    }

    val requestExport: (Preset) -> Unit = { preset ->
        presetToExport = preset
        val safeName = preset.name.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        exportFlmpstLauncher.launch("$safeName.flmpst")
    }

    if (uiState.activeTab != AppTab.RACK) {
        BackHandler { viewModel.selectTab(AppTab.RACK) }
    }

    Scaffold(
        containerColor = ObsidianBg,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TransportTopBar(
                isPlaying = uiState.isPlaying,
                bpm = uiState.bpm,
                telemetry = telemetry,
                onTogglePlay = viewModel::togglePlay,
                onStop = viewModel::stopPlayback,
                onChangeBpm = viewModel::changeBpm,
            )
        },
        bottomBar = {
            NavigationBar(
                containerColor = RackSurface,
                tonalElevation = 0.dp,
                modifier = Modifier.border(width = 1.dp, color = ConsoleBorder),
            ) {
                AppTab.entries.forEach { tab ->
                    val icon = when (tab) {
                        AppTab.RACK -> Icons.Rounded.GraphicEq
                        AppTab.PRESETS -> Icons.Rounded.FolderOpen
                        AppTab.PATCHER -> Icons.Rounded.Hub
                        AppTab.AUTO -> Icons.Rounded.AutoGraph
                        AppTab.TOOLS -> Icons.Rounded.Build
                    }
                    NavigationBarItem(
                        selected = uiState.activeTab == tab,
                        onClick = { viewModel.selectTab(tab) },
                        icon = { Icon(icon, contentDescription = tab.label) },
                        label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = AmberPrimary,
                            selectedTextColor = AmberPrimary,
                            indicatorColor = AmberDim.copy(alpha = 0.6f),
                            unselectedIconColor = TextMuted,
                            unselectedTextColor = TextMuted,
                        ),
                        modifier = Modifier.testTag("nav_${tab.name.lowercase()}"),
                    )
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(ObsidianBg),
        ) {
            Crossfade(targetState = uiState.activeTab, label = "tab_fade") { tab ->
                when (tab) {
                    AppTab.RACK -> RackScreen(
                        uiState = uiState,
                        telemetry = telemetry,
                        totalPresetCount = allPresets.size,
                        onSelectNode = viewModel::selectNode,
                        onParamChange = viewModel::updateParam,
                        onToggleBypass = viewModel::toggleBypass,
                        onRemoveNode = viewModel::removeNode,
                        onOpenModulePicker = { showModulePicker = true },
                        onOpenPresetBrowserForModule = { moduleId ->
                            viewModel.setPresetModuleFilter(moduleId)
                            viewModel.selectTab(AppTab.PRESETS)
                        },
                        onOpenSaveDialog = { showSaveDialog = true },
                        onExportActive = requestExport,
                        onLoadQuickPreset = { viewModel.loadPreset(it, switchToRack = false) },
                        onCreateAutomation = viewModel::createOrSelectAutomation,
                        onNoteOn = { midi -> viewModel.audioEngine.noteOn(midi) },
                        onNoteOff = { midi -> viewModel.audioEngine.noteOff(midi) },
                        onTriggerPad = { pad -> viewModel.audioEngine.triggerDrumPad(pad) },
                        onShiftOctave = viewModel::shiftOctave,
                        onAuditionChord = { viewModel.audioEngine.triggerChordAudition((uiState.octave + 1) * 12) },
                    )
                    AppTab.PRESETS -> PresetBrowserScreen(
                        uiState = uiState,
                        allPresets = allPresets,
                        onSearchChange = viewModel::setPresetSearchQuery,
                        onModuleFilterChange = viewModel::setPresetModuleFilter,
                        onFolderFilterChange = viewModel::setPresetFolderFilter,
                        onCategoryFilterChange = viewModel::setPresetCategoryFilter,
                        onToggleFavoritesOnly = viewModel::toggleFavoritesOnly,
                        onLoadPreset = { viewModel.loadPreset(it, switchToRack = true) },
                        onToggleFavorite = viewModel::toggleFavorite,
                        onExportPreset = requestExport,
                        onDeletePreset = viewModel::deleteUserPreset,
                        onImportFlmpst = { importFlmpstLauncher.launch(arrayOf("*/*")) },
                        onSaveCurrent = { showSaveDialog = true },
                    )
                    AppTab.PATCHER -> PatcherScreen(
                        uiState = uiState,
                        onSelectNode = viewModel::selectNode,
                        onMoveNode = viewModel::moveNode,
                        onConnectPort = viewModel::startOrFinishConnect,
                        onRemoveCable = viewModel::removeCable,
                        onToggleBypass = viewModel::toggleBypass,
                        onRemoveNode = viewModel::removeNode,
                        onOpenInRack = { nodeId ->
                            viewModel.selectNode(nodeId)
                            viewModel.selectTab(AppTab.RACK)
                        },
                        onOpenModulePicker = { showModulePicker = true },
                        onApplyTemplate = viewModel::applyChainTemplate,
                    )
                    AppTab.AUTO -> AutomationScreen(
                        uiState = uiState,
                        telemetry = telemetry,
                        onSelectClip = viewModel::selectAutomationClip,
                        onUpdatePoint = viewModel::updateAutomationPoint,
                        onApplyShape = viewModel::applyAutomationShape,
                        onUpdateMeta = viewModel::updateAutomationMeta,
                        onDeleteClip = viewModel::deleteAutomationClip,
                        onQuickCreateClip = viewModel::createOrSelectAutomation,
                        onUpdateSidechain = viewModel::updateSidechain,
                        onTriggerSidechain = { viewModel.audioEngine.triggerSidechainPulse() },
                    )
                    AppTab.TOOLS -> ToolsScreen(
                        uiState = uiState,
                        onPickFstFile = { importFstLauncher.launch(arrayOf("*/*")) },
                        onRunSampleFst = viewModel::runBuiltInFstSample,
                        onSaveConvertedFst = { viewModel.saveConvertedFstAsFlmpst(it) },
                        onLoadPackFile = viewModel::loadFileFromPackFolder,
                        onImportFlmpst = { importFlmpstLauncher.launch(arrayOf("*/*")) },
                    )
                }
            }
        }
    }

    if (showModulePicker) {
        ModulePickerDialog(
            onDismiss = { showModulePicker = false },
            onSelectModule = { viewModel.addModuleToRack(it) },
        )
    }

    if (showSaveDialog) {
        val activeNode = uiState.nodes.firstOrNull { it.id == uiState.selectedNodeId }
        if (activeNode != null) {
            SavePresetDialog(
                moduleId = activeNode.moduleId,
                initialName = activeNode.activePresetName,
                onDismiss = { showSaveDialog = false },
                onSave = { name, cat, folder -> viewModel.saveCurrentPreset(name, cat, folder) },
            )
        }
    }
}

@Composable
private fun TransportTopBar(
    isPlaying: Boolean,
    bpm: Float,
    telemetry: AudioTelemetry,
    onTogglePlay: () -> Unit,
    onStop: () -> Unit,
    onChangeBpm: (Float) -> Unit,
) {
    Surface(
        color = RackSurface,
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .border(width = 1.dp, color = ConsoleBorder),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
            // Play / Stop controls
            Surface(
                color = if (isPlaying) AmberPrimary else ModuleWell,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.border(1.dp, if (isPlaying) AmberPrimary else ConsoleBorder, RoundedCornerShape(10.dp)),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onTogglePlay,
                        modifier = Modifier.testTag("transport_play_button"),
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = stringResource(R.string.cd_play_transport),
                            tint = if (isPlaying) ObsidianBg else AmberPrimary,
                        )
                    }
                    IconButton(
                        onClick = onStop,
                        modifier = Modifier.testTag("transport_stop_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Stop,
                            contentDescription = stringResource(R.string.cd_stop_transport),
                            tint = if (isPlaying) ObsidianBg else TextSecondary,
                        )
                    }
                }
            }

            // BPM readout & steppers
            Surface(
                color = ModuleWell,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.border(1.dp, ConsoleBorder, RoundedCornerShape(10.dp)),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { onChangeBpm(-2f) }) {
                        Icon(
                            Icons.Rounded.Remove,
                            contentDescription = stringResource(R.string.cd_bpm_decrease),
                            tint = TextSecondary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "${bpm.toInt()}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = AmberPrimary,
                        )
                        Text("BPM", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    }
                    IconButton(onClick = { onChangeBpm(2f) }) {
                        Icon(
                            Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.cd_bpm_increase),
                            tint = TextSecondary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }

            // Live Oscilloscope
            WaveformOscilloscope(
                samples = telemetry.scopeSamples,
                accent = if (isPlaying) TealEffect else AmberPrimary.copy(alpha = 0.7f),
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp),
            )

            // Stereo Peak VU Meter
            StereoVuMeter(
                leftPeak = telemetry.leftPeak,
                rightPeak = telemetry.rightPeak,
                modifier = Modifier.height(38.dp),
            )
        }
    }
}
