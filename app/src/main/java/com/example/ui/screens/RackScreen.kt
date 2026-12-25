package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.audio.AudioTelemetry
import com.example.model.ModuleCatalog
import com.example.model.ModuleCategory
import com.example.model.Preset
import com.example.model.PresetFactory
import com.example.ui.components.AmberLedIndicator
import com.example.ui.components.EffectorXyPad
import com.example.ui.components.FpcDrumPadGrid
import com.example.ui.components.MiniPianoKeyboard
import com.example.ui.components.RotaryKnobControl
import com.example.ui.components.StatusPill
import com.example.ui.components.categoryColor
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.ConsoleBorder
import com.example.ui.theme.CrimsonPeak
import com.example.ui.theme.EmeraldOk
import com.example.ui.theme.ModuleWell
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.RackSurface
import com.example.ui.theme.RackSurfaceHigh
import com.example.ui.theme.TealEffect
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VioletThirdParty
import com.example.viewmodel.StudioUiState
import kotlin.math.exp
import kotlin.math.pow

@Composable
fun RackScreen(
    uiState: StudioUiState,
    telemetry: AudioTelemetry,
    totalPresetCount: Int,
    onSelectNode: (String) -> Unit,
    onParamChange: (String, String, Float) -> Unit,
    onToggleBypass: (String) -> Unit,
    onRemoveNode: (String) -> Unit,
    onOpenModulePicker: () -> Unit,
    onOpenPresetBrowserForModule: (String) -> Unit,
    onOpenSaveDialog: () -> Unit,
    onExportActive: (Preset) -> Unit,
    onLoadQuickPreset: (Preset) -> Unit,
    onCreateAutomation: (String, String) -> Unit,
    onNoteOn: (Int) -> Unit,
    onNoteOff: (Int) -> Unit,
    onTriggerPad: (Int) -> Unit,
    onShiftOctave: (Int) -> Unit,
    onAuditionChord: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val selectedNode = uiState.nodes.firstOrNull { it.id == uiState.selectedNodeId } ?: uiState.nodes.firstOrNull()
    val moduleDef = selectedNode?.let { ModuleCatalog.get(it.moduleId) }
    val accent = moduleDef?.let { categoryColor(it.category) } ?: AmberPrimary

    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_studio_hero_1798184868650)
    } else null

    Column(modifier = modifier.fillMaxSize()) {
    LazyColumn(
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .weight(1f)
            .fillMaxWidth(),
    ) {
        // Hero Studio Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(112.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .border(1.dp, ConsoleBorder, RoundedCornerShape(18.dp)),
            ) {
                AsyncImage(
                    model = R.drawable.img_studio_hero_1798184868650,
                    contentDescription = stringResource(R.string.cd_hero_studio),
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    ObsidianBg.copy(alpha = 0.92f),
                                    ObsidianBg.copy(alpha = 0.56f),
                                    ObsidianBg.copy(alpha = 0.85f),
                                ),
                            ),
                        ),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        StatusPill(
                            text = "${ModuleCatalog.allModules.size} MODULES • $totalPresetCount PRESETS",
                            color = AmberPrimary,
                        )
                        Text(
                            text = "PatchRack Studio",
                            style = MaterialTheme.typography.headlineSmall,
                            color = TextPrimary,
                        )
                        Text(
                            text = "Modular DSP Chain • .flmpst & .fst Ready",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }
                    FilledTonalButton(
                        onClick = onAuditionChord,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = AmberPrimary.copy(alpha = 0.22f),
                            contentColor = AmberPrimary,
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("audition_chord_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = stringResource(R.string.cd_audition_note),
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Chord", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        // Active Channel Chain Strip
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "ACTIVE RACK CHAIN",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary,
                    )
                    Text(
                        text = "${uiState.nodes.size} modules loaded",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted,
                    )
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(uiState.nodes, key = { it.id }) { node ->
                        val def = ModuleCatalog.get(node.moduleId)
                        val nodeColor = categoryColor(def.category)
                        val isSelected = node.id == uiState.selectedNodeId
                        Surface(
                            color = if (isSelected) nodeColor.copy(alpha = 0.16f) else RackSurface,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .border(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) nodeColor else ConsoleBorder,
                                    shape = RoundedCornerShape(12.dp),
                                )
                                .clickable { onSelectNode(node.id) }
                                .testTag("rack_node_chip_${node.moduleId}"),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            ) {
                                AmberLedIndicator(active = !node.bypassed, color = nodeColor)
                                Column {
                                    Text(
                                        text = def.shortName,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (node.bypassed) TextMuted else TextPrimary,
                                        maxLines = 1,
                                    )
                                    Text(
                                        text = node.activePresetName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }

                    item {
                        Surface(
                            color = RackSurfaceHigh,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .border(1.dp, ConsoleBorder, RoundedCornerShape(12.dp))
                                .clickable { onOpenModulePicker() }
                                .testTag("add_module_chip"),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 15.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = stringResource(R.string.cd_add_module),
                                    tint = AmberPrimary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = "Add",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = AmberPrimary,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Active Module Editor Card
        if (selectedNode != null && moduleDef != null) {
            item {
                Surface(
                    color = RackSurface,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(20.dp)),
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(14.dp),
                    ) {
                        // Header row
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = moduleDef.name,
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    StatusPill(text = moduleDef.badge, color = accent)
                                }
                                Text(
                                    text = moduleDef.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                )
                            }
                            Row {
                                IconButton(
                                    onClick = { onToggleBypass(selectedNode.id) },
                                    modifier = Modifier.testTag("module_bypass_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PowerSettingsNew,
                                        contentDescription = stringResource(R.string.cd_module_bypass),
                                        tint = if (selectedNode.bypassed) TextMuted else EmeraldOk,
                                    )
                                }
                                if (uiState.nodes.size > 1) {
                                    IconButton(
                                        onClick = { onRemoveNode(selectedNode.id) },
                                        modifier = Modifier.testTag("module_remove_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = stringResource(R.string.cd_remove_node),
                                            tint = CrimsonPeak.copy(alpha = 0.8f),
                                        )
                                    }
                                }
                            }
                        }

                        // Preset bar
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(ModuleWell)
                                .border(1.dp, ConsoleBorder, RoundedCornerShape(12.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "PRESET • ${moduleDef.defaultFolder.displayName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = selectedNode.activePresetName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = accent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(
                                onClick = { onOpenPresetBrowserForModule(moduleDef.id) },
                                modifier = Modifier.testTag("browse_module_presets_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FolderOpen,
                                    contentDescription = "Browse module presets",
                                    tint = TextPrimary,
                                )
                            }
                            IconButton(
                                onClick = onOpenSaveDialog,
                                modifier = Modifier.testTag("save_preset_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Save,
                                    contentDescription = stringResource(R.string.cd_save_preset),
                                    tint = AmberPrimary,
                                )
                            }
                            IconButton(
                                onClick = {
                                    val p = Preset(
                                        id = "exp_${System.currentTimeMillis()}",
                                        name = selectedNode.activePresetName,
                                        moduleId = moduleDef.id,
                                        category = moduleDef.presetCategories.first(),
                                        folder = moduleDef.defaultFolder,
                                        author = "User",
                                        isFactory = false,
                                        sourceFormat = "flmpst",
                                        params = selectedNode.params,
                                    )
                                    onExportActive(p)
                                },
                                modifier = Modifier.testTag("export_active_preset_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Download,
                                    contentDescription = stringResource(R.string.cd_export_preset),
                                    tint = TealEffect,
                                )
                            }
                        }

                        // Special visual display for selected module types
                        when (moduleDef.id) {
                            "effector" -> {
                                EffectorXyPad(
                                    x = selectedNode.params["param_x"] ?: 0.5f,
                                    y = selectedNode.params["param_y"] ?: 0.5f,
                                    onXyChange = { nx, ny ->
                                        onParamChange(selectedNode.id, "param_x", nx)
                                        onParamChange(selectedNode.id, "param_y", ny)
                                    },
                                )
                            }
                            "fruity_peq2" -> {
                                EqCurveDisplay(
                                    low = selectedNode.params["low_gain"] ?: 0.5f,
                                    mid = selectedNode.params["mid_gain"] ?: 0.5f,
                                    high = selectedNode.params["high_gain"] ?: 0.5f,
                                    midPos = selectedNode.params["mid_freq"] ?: 0.5f,
                                )
                            }
                            "gross_beat", "gross_beat_gate" -> {
                                GrossBeatVisualizer(
                                    beatPhase = telemetry.beatPhase,
                                    depth = selectedNode.params["depth"] ?: selectedNode.params["vol_mix"] ?: 0.75f,
                                    pattern = ((selectedNode.params["pattern"] ?: selectedNode.params["vol_slot"] ?: 0.25f) * 7f).toInt(),
                                    accent = accent,
                                )
                            }
                        }

                        // Rotary Knob Matrix (3 columns)
                        val rows = moduleDef.params.chunked(3)
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            rows.forEach { rowParams ->
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    rowParams.forEach { paramDef ->
                                        val autoKey = "${selectedNode.id}:${paramDef.id}"
                                        val isAutomated = uiState.automationClips.any {
                                            it.enabled && it.targetNodeId == selectedNode.id && it.targetParamId == paramDef.id
                                        }
                                        RotaryKnobControl(
                                            param = paramDef,
                                            value = selectedNode.params[paramDef.id] ?: paramDef.defaultValue,
                                            modulatedValue = if (isAutomated) telemetry.modulatedValues[autoKey] else null,
                                            accentColor = accent,
                                            isAutomated = isAutomated,
                                            onValueChange = { nv -> onParamChange(selectedNode.id, paramDef.id, nv) },
                                            onAutomationClick = { onCreateAutomation(selectedNode.id, paramDef.id) },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    repeat(3 - rowParams.size) {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Quick signature preset switcher pills for active module
            item {
                val quickPresets = PresetFactory.quickPreviewFor(moduleDef.id).ifEmpty {
                    listOf(
                        Preset(
                            id = "init_${moduleDef.id}",
                            name = "Init ${moduleDef.shortName}",
                            moduleId = moduleDef.id,
                            category = moduleDef.presetCategories.first(),
                            folder = moduleDef.defaultFolder,
                            author = "PatchRack",
                            isFactory = true,
                            params = ModuleCatalog.defaultParamsFor(moduleDef.id),
                        ),
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "QUICK ${moduleDef.shortName} PRESETS",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary,
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(quickPresets, key = { it.id }) { p ->
                            val isActive = p.name == selectedNode.activePresetName
                            Surface(
                                color = if (isActive) accent.copy(alpha = 0.2f) else RackSurface,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .border(
                                        1.dp,
                                        if (isActive) accent else ConsoleBorder,
                                        RoundedCornerShape(10.dp),
                                    )
                                    .clickable {
                                        onLoadQuickPreset(p)
                                    }
                                    .testTag("quick_preset_${p.id}"),
                            ) {
                                Text(
                                    text = p.name,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (isActive) accent else TextPrimary,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(6.dp)) }
    }

    // Pinned Playable Controller: always visible immediately on launch without scrolling!
    Surface(
        color = RackSurface,
        shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            if (moduleDef?.id == "fpc") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "TAP PADS TO PLAY • FPC 16-PAD",
                        style = MaterialTheme.typography.labelMedium,
                        color = AmberPrimary,
                    )
                    StatusPill(text = "AUDIO READY", color = EmeraldOk)
                }
                FpcDrumPadGrid(onTriggerPad = onTriggerPad)
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column {
                        Text(
                            text = "TAP KEYS TO PLAY • C${uiState.octave}–C${uiState.octave + 1}",
                            style = MaterialTheme.typography.labelMedium,
                            color = AmberPrimary,
                        )
                        Text(
                            text = "Audio unlocks on first key tap",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted,
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { onShiftOctave(-1) },
                            modifier = Modifier.testTag("octave_down_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                contentDescription = stringResource(R.string.cd_octave_down),
                                tint = TextPrimary,
                            )
                        }
                        Text(
                            text = "OCT ${uiState.octave}",
                            style = MaterialTheme.typography.labelMedium,
                            color = AmberPrimary,
                        )
                        IconButton(
                            onClick = { onShiftOctave(1) },
                            modifier = Modifier.testTag("octave_up_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = stringResource(R.string.cd_octave_up),
                                tint = TextPrimary,
                            )
                        }
                    }
                }
                MiniPianoKeyboard(
                    octave = uiState.octave,
                    accent = accent,
                    onNoteOn = onNoteOn,
                    onNoteOff = onNoteOff,
                )
            }
        }
    }
    }
}

@Composable
private fun EqCurveDisplay(low: Float, mid: Float, high: Float, midPos: Float) {
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(92.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(ObsidianBg)
            .border(1.dp, ConsoleBorder, RoundedCornerShape(12.dp)),
    ) {
        val midY = size.height / 2f
        drawLine(ConsoleBorder, Offset(0f, midY), Offset(size.width, midY), 1.dp.toPx())
        for (i in 1..5) {
            val x = size.width * i / 6f
            drawLine(ConsoleBorder.copy(alpha = 0.45f), Offset(x, 0f), Offset(x, size.height), 1.dp.toPx())
        }
        val path = Path()
        val steps = 64
        for (i in 0..steps) {
            val t = i.toFloat() / steps
            val lBell = (low - 0.5f) * 2f * exp(-((t - 0.12f) / 0.18f).pow(2))
            val mBell = (mid - 0.5f) * 2f * exp(-((t - (0.25f + midPos * 0.5f)) / 0.16f).pow(2))
            val hBell = (high - 0.5f) * 2f * exp(-((t - 0.88f) / 0.2f).pow(2))
            val y = midY - (lBell + mBell + hBell).coerceIn(-0.9f, 0.9f) * size.height * 0.42f
            val x = t * size.width
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, color = TealEffect, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round))
    }
}

@Composable
private fun GrossBeatVisualizer(
    beatPhase: Float,
    depth: Float,
    pattern: Int,
    accent: Color,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(ObsidianBg)
            .border(1.dp, ConsoleBorder, RoundedCornerShape(10.dp))
            .padding(6.dp),
    ) {
        val activeStep = (beatPhase * 16f).toInt() % 16
        for (s in 0 until 16) {
            val on = when (pattern % 4) {
                0 -> s % 2 == 0
                1 -> s % 4 != 3
                2 -> s in intArrayOf(0, 2, 3, 5, 6, 8, 10, 11, 13, 14)
                else -> s % 4 == 0 || s % 4 == 2
            }
            val barColor = when {
                s == activeStep -> AmberPrimary
                on -> accent
                else -> ConsoleBorder.copy(alpha = 0.4f)
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(if (on) 40.dp else (40f * (1f - depth)).coerceAtLeast(6f).dp)
                    .align(Alignment.Bottom)
                    .clip(RoundedCornerShape(4.dp))
                    .background(barColor),
            )
        }
    }
}
