package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.audio.AudioTelemetry
import com.example.model.AutomationClip
import com.example.model.ModuleCatalog
import com.example.model.SidechainState
import com.example.ui.components.StatusPill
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

@Composable
fun AutomationScreen(
    uiState: StudioUiState,
    telemetry: AudioTelemetry,
    onSelectClip: (String) -> Unit,
    onUpdatePoint: (String, Int, Float) -> Unit,
    onApplyShape: (String, String) -> Unit,
    onUpdateMeta: (String, Float?, Float?, Boolean?) -> Unit,
    onDeleteClip: (String) -> Unit,
    onQuickCreateClip: (String, String) -> Unit,
    onUpdateSidechain: ((SidechainState) -> SidechainState) -> Unit,
    onTriggerSidechain: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val selectedClip = uiState.automationClips.firstOrNull { it.id == uiState.selectedClipId }
        ?: uiState.automationClips.firstOrNull()
    val sc = uiState.sidechain

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxSize(),
    ) {
        item {
            Column {
                Text("Automation & Sidechain", style = MaterialTheme.typography.headlineSmall, color = TextPrimary)
                Text(
                    "Draw 16-node modulation clips for any knob & tune live ducking bus.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
            }
        }

        // Clip strip
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(uiState.automationClips, key = { it.id }) { clip ->
                    val isSelected = clip.id == selectedClip?.id
                    Surface(
                        color = if (isSelected) TealEffect.copy(alpha = 0.16f) else RackSurface,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .border(1.dp, if (isSelected) TealEffect else ConsoleBorder, RoundedCornerShape(12.dp))
                            .clickable { onSelectClip(clip.id) }
                            .testTag("auto_clip_${clip.id}"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            Icon(
                                Icons.Rounded.AutoGraph,
                                contentDescription = null,
                                tint = if (clip.enabled) TealEffect else TextMuted,
                                modifier = Modifier.size(16.dp),
                            )
                            Column {
                                Text(clip.name, style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                                Text(clip.targetLabel, style = MaterialTheme.typography.labelSmall, color = TextMuted)
                            }
                        }
                    }
                }
                item {
                    val activeNode = uiState.nodes.firstOrNull { it.id == uiState.selectedNodeId } ?: uiState.nodes.firstOrNull()
                    if (activeNode != null) {
                        val firstParam = ModuleCatalog.get(activeNode.moduleId).params.first()
                        Surface(
                            color = RackSurfaceHigh,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .border(1.dp, ConsoleBorder, RoundedCornerShape(12.dp))
                                .clickable { onQuickCreateClip(activeNode.id, firstParam.id) }
                                .testTag("create_auto_clip_chip"),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 15.dp),
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = "Add automation clip", tint = TealEffect, modifier = Modifier.size(18.dp))
                                Text("New Clip", style = MaterialTheme.typography.labelLarge, color = TealEffect)
                            }
                        }
                    }
                }
            }
        }

        // Interactive Curve Editor Card
        if (selectedClip != null) {
            item {
                Surface(
                    color = RackSurface,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, TealEffect.copy(alpha = 0.45f), RoundedCornerShape(20.dp)),
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(14.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                StatusPill(text = selectedClip.targetLabel, color = TealEffect)
                                Spacer(Modifier.height(4.dp))
                                Text(selectedClip.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            }
                            Switch(
                                checked = selectedClip.enabled,
                                onCheckedChange = { onUpdateMeta(selectedClip.id, null, null, it) },
                            )
                            IconButton(onClick = { onDeleteClip(selectedClip.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete clip", tint = CrimsonPeak)
                            }
                        }

                        // Drawable 16-node Curve Canvas
                        AutomationCurveCanvas(
                            clip = selectedClip,
                            playheadPhase = telemetry.beatPhase,
                            onUpdatePoint = { idx, v -> onUpdatePoint(selectedClip.id, idx, v) },
                        )

                        // Curve shape generators
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(listOf("Ramp Up", "Ramp Down", "Sidechain", "Sine", "Gate", "Stutter")) { shape ->
                                Surface(
                                    color = ModuleWell,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .border(1.dp, ConsoleBorder, RoundedCornerShape(8.dp))
                                        .clickable { onApplyShape(selectedClip.id, shape) }
                                        .testTag("auto_shape_$shape"),
                                ) {
                                    Text(
                                        text = shape,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = TextSecondary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    )
                                }
                            }
                        }

                        // Rate & Depth controls
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Loop:", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                            listOf(1f to "1 Beat", 2f to "2 Beats", 4f to "4 Beats", 8f to "8 Beats").forEach { (beats, label) ->
                                FilterChip(
                                    selected = selectedClip.rateBeats == beats,
                                    onClick = { onUpdateMeta(selectedClip.id, beats, null, null) },
                                    label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                )
                            }
                        }

                        Column {
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text("Modulation Depth", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                                Text("${(selectedClip.depth * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = TealEffect)
                            }
                            Slider(
                                value = selectedClip.depth,
                                onValueChange = { onUpdateMeta(selectedClip.id, null, it, null) },
                                colors = SliderDefaults.colors(thumbColor = TealEffect, activeTrackColor = TealEffect),
                            )
                        }
                    }
                }
            }
        }

        // Dedicated Sidechain Compression Bus
        item {
            Surface(
                color = RackSurface,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, VioletThirdParty.copy(alpha = 0.5f), RoundedCornerShape(20.dp)),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(14.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            StatusPill(text = "SIDECHAIN BUS", color = VioletThirdParty)
                            Spacer(Modifier.height(4.dp))
                            Text("Compressor Ducking", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text("Source: ${sc.source}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                        Switch(
                            checked = sc.enabled,
                            onCheckedChange = { enabled -> onUpdateSidechain { it.copy(enabled = enabled) } },
                        )
                    }

                    // Live Gain Reduction Meter
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("GAIN REDUCTION", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                            Text(
                                String.format("-%.1f dB", telemetry.sidechainGr * 18f),
                                style = MaterialTheme.typography.labelMedium,
                                color = VioletThirdParty,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(14.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .background(ObsidianBg)
                                .border(1.dp, ConsoleBorder, RoundedCornerShape(7.dp)),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(telemetry.sidechainGr.coerceIn(0f, 1f))
                                    .height(14.dp)
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(VioletThirdParty, AmberPrimary),
                                        ),
                                    ),
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onTriggerSidechain,
                            colors = ButtonDefaults.buttonColors(containerColor = VioletThirdParty, contentColor = ObsidianBg),
                            modifier = Modifier.testTag("trigger_sidechain_button"),
                        ) {
                            Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Pump Trigger")
                        }
                        FilterChip(
                            selected = sc.tempoSync,
                            onClick = { onUpdateSidechain { it.copy(tempoSync = !it.tempoSync) } },
                            label = { Text("4x4 Tempo Sync") },
                        )
                    }

                    SidechainSlider("Duck Depth", sc.depth, VioletThirdParty) { v ->
                        onUpdateSidechain { it.copy(depth = v) }
                    }
                    SidechainSlider("Ratio", sc.ratio, AmberPrimary) { v ->
                        onUpdateSidechain { it.copy(ratio = v) }
                    }
                    SidechainSlider("Release Tail", sc.releaseMs, EmeraldOk) { v ->
                        onUpdateSidechain { it.copy(releaseMs = v) }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(10.dp)) }
    }
}

@Composable
private fun AutomationCurveCanvas(
    clip: AutomationClip,
    playheadPhase: Float,
    onUpdatePoint: (Int, Float) -> Unit,
) {
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(156.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(ObsidianBg)
            .border(1.dp, ConsoleBorder, RoundedCornerShape(14.dp))
            .pointerInput(clip.id) {
                detectTapGestures { pos ->
                    val idx = ((pos.x / size.width) * clip.points.size).toInt().coerceIn(0, clip.points.lastIndex)
                    val v = (1f - pos.y / size.height).coerceIn(0f, 1f)
                    onUpdatePoint(idx, v)
                }
            }
            .pointerInput(clip.id) {
                detectDragGestures { change, _ ->
                    change.consume()
                    val idx = ((change.position.x / size.width) * clip.points.size).toInt().coerceIn(0, clip.points.lastIndex)
                    val v = (1f - change.position.y / size.height).coerceIn(0f, 1f)
                    onUpdatePoint(idx, v)
                }
            }
            .testTag("automation_curve_canvas"),
    ) {
        // Grid lines
        for (i in 1..3) {
            val y = size.height * i / 4f
            drawLine(ConsoleBorder.copy(alpha = 0.4f), Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
        }
        for (i in 1..7) {
            val x = size.width * i / 8f
            drawLine(ConsoleBorder.copy(alpha = 0.35f), Offset(x, 0f), Offset(x, size.height), 1.dp.toPx())
        }

        val pts = clip.points
        if (pts.size >= 2) {
            val dx = size.width / (pts.size - 1)
            val linePath = Path()
            val fillPath = Path()
            pts.forEachIndexed { idx, v ->
                val x = idx * dx
                val y = (1f - v.coerceIn(0f, 1f)) * (size.height - 16.dp.toPx()) + 8.dp.toPx()
                if (idx == 0) {
                    linePath.moveTo(x, y)
                    fillPath.moveTo(x, size.height)
                    fillPath.lineTo(x, y)
                } else {
                    linePath.lineTo(x, y)
                    fillPath.lineTo(x, y)
                }
            }
            fillPath.lineTo(size.width, size.height)
            fillPath.close()

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(TealEffect.copy(alpha = 0.35f), Color.Transparent),
                ),
            )
            drawPath(
                path = linePath,
                color = TealEffect,
                style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round),
            )

            // Nodes
            pts.forEachIndexed { idx, v ->
                val x = idx * dx
                val y = (1f - v.coerceIn(0f, 1f)) * (size.height - 16.dp.toPx()) + 8.dp.toPx()
                drawCircle(ObsidianBg, radius = 6.dp.toPx(), center = Offset(x, y))
                drawCircle(TealEffect, radius = 4.dp.toPx(), center = Offset(x, y))
            }
        }

        // Playhead
        val px = playheadPhase.coerceIn(0f, 1f) * size.width
        drawLine(AmberPrimary, Offset(px, 0f), Offset(px, size.height), strokeWidth = 2.dp.toPx())
    }
}

@Composable
private fun SidechainSlider(
    label: String,
    value: Float,
    color: Color,
    onValueChange: (Float) -> Unit,
) {
    Column {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = TextSecondary)
            Text("${(value * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = color)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            colors = SliderDefaults.colors(thumbColor = color, activeTrackColor = color),
        )
    }
}
