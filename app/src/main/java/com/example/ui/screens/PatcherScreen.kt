package com.example.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Cable
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Tune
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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.MASTER_NODE_ID
import com.example.model.ModuleCatalog
import com.example.ui.components.AmberLedIndicator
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
import com.example.viewmodel.StudioUiState
import kotlin.math.roundToInt

@Composable
fun PatcherScreen(
    uiState: StudioUiState,
    onSelectNode: (String) -> Unit,
    onMoveNode: (String, Float, Float) -> Unit,
    onConnectPort: (String) -> Unit,
    onRemoveCable: (String) -> Unit,
    onToggleBypass: (String) -> Unit,
    onRemoveNode: (String) -> Unit,
    onOpenInRack: (String) -> Unit,
    onOpenModulePicker: () -> Unit,
    onApplyTemplate: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val pulseTransition = rememberInfiniteTransition(label = "cable_pulse")
    val pulse by pulseTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1500, easing = LinearEasing), RepeatMode.Restart),
        label = "pulse",
    )

    val selectedNode = uiState.nodes.firstOrNull { it.id == uiState.selectedNodeId }
    val connectingFrom = uiState.connectingFromNodeId

    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        // Header + actions
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Patcher Matrix", style = MaterialTheme.typography.headlineSmall, color = TextPrimary)
                Text(
                    text = if (connectingFrom != null) {
                        "Tap another node or MASTER to link cable"
                    } else {
                        "Drag nodes • Wire modules in any order"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (connectingFrom != null) AmberPrimary else TextSecondary,
                )
            }
            Button(
                onClick = onOpenModulePicker,
                colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary, contentColor = ObsidianBg),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier.testTag("patcher_add_module_button"),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.cd_add_module), modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Node", style = MaterialTheme.typography.labelLarge)
            }
        }

        // Template chips
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = { onApplyTemplate("Serial Chain") },
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.testTag("template_serial_button"),
            ) {
                Text("Serial Chain", style = MaterialTheme.typography.labelLarge)
            }
            OutlinedButton(
                onClick = { onApplyTemplate("Parallel FX") },
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.testTag("template_parallel_button"),
            ) {
                Text("Parallel FX", style = MaterialTheme.typography.labelLarge)
            }
        }

        // Interactive Node Graph Canvas
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(20.dp))
                .background(ObsidianBg)
                .border(1.dp, ConsoleBorder, RoundedCornerShape(20.dp)),
        ) {
            val density = LocalDensity.current
            val widthPx = with(density) { maxWidth.toPx() }
            val heightPx = with(density) { maxHeight.toPx() }
            val nodeW = with(density) { 104.dp.toPx() }
            val nodeH = with(density) { 54.dp.toPx() }

            val masterPos = Offset(widthPx * 0.86f, heightPx * 0.88f)

            // Grid & glowing Bezier cables
            Canvas(modifier = Modifier.fillMaxSize()) {
                val gridStep = 28.dp.toPx()
                var gx = gridStep
                while (gx < size.width) {
                    drawLine(ConsoleBorder.copy(alpha = 0.25f), Offset(gx, 0f), Offset(gx, size.height), 1.dp.toPx())
                    gx += gridStep
                }
                var gy = gridStep
                while (gy < size.height) {
                    drawLine(ConsoleBorder.copy(alpha = 0.25f), Offset(0f, gy), Offset(size.width, gy), 1.dp.toPx())
                    gy += gridStep
                }

                uiState.cables.forEach { cable ->
                    val fromNode = uiState.nodes.firstOrNull { it.id == cable.fromNodeId } ?: return@forEach
                    val fromColor = categoryColor(ModuleCatalog.get(fromNode.moduleId).category)
                    val p0 = Offset(fromNode.posX * widthPx, fromNode.posY * heightPx)
                    val p3 = if (cable.toNodeId == MASTER_NODE_ID) {
                        masterPos
                    } else {
                        val toNode = uiState.nodes.firstOrNull { it.id == cable.toNodeId } ?: return@forEach
                        Offset(toNode.posX * widthPx, toNode.posY * heightPx)
                    }
                    val cx = (p0.x + p3.x) * 0.5f
                    val path = Path().apply {
                        moveTo(p0.x, p0.y)
                        cubicTo(cx, p0.y, cx, p3.y, p3.x, p3.y)
                    }
                    val lineColor = if (cable.toNodeId == MASTER_NODE_ID) EmeraldOk else fromColor
                    drawPath(
                        path = path,
                        color = lineColor.copy(alpha = if (fromNode.bypassed) 0.22f else 0.72f),
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
                    )
                    // Animated traveling signal dot
                    if (!fromNode.bypassed) {
                        val t = pulse
                        val inv = 1f - t
                        val dotX = inv * inv * inv * p0.x + 3 * inv * inv * t * cx + 3 * inv * t * t * cx + t * t * t * p3.x
                        val dotY = inv * inv * inv * p0.y + 3 * inv * inv * t * p0.y + 3 * inv * t * t * p3.y + t * t * t * p3.y
                        drawCircle(color = lineColor, radius = 4.5.dp.toPx(), center = Offset(dotX, dotY))
                    }
                }
            }

            // Draggable Module Nodes
            uiState.nodes.forEach { node ->
                val def = ModuleCatalog.get(node.moduleId)
                val accent = categoryColor(def.category)
                val isSelected = node.id == uiState.selectedNodeId
                val isSource = node.id == connectingFrom

                val xPx = (node.posX * widthPx - nodeW / 2f).roundToInt()
                val yPx = (node.posY * heightPx - nodeH / 2f).roundToInt()

                Surface(
                    color = RackSurfaceHigh,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .offset { IntOffset(xPx, yPx) }
                        .size(width = 104.dp, height = 54.dp)
                        .border(
                            width = if (isSource || isSelected) 2.dp else 1.dp,
                            color = when {
                                isSource -> AmberPrimary
                                isSelected -> accent
                                else -> accent.copy(alpha = 0.5f)
                            },
                            shape = RoundedCornerShape(12.dp),
                        )
                        .pointerInput(node.id, widthPx, heightPx) {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                val nx = node.posX + dragAmount.x / widthPx.coerceAtLeast(1f)
                                val ny = node.posY + dragAmount.y / heightPx.coerceAtLeast(1f)
                                onMoveNode(node.id, nx, ny)
                            }
                        }
                        .clickable {
                            if (connectingFrom != null) {
                                onConnectPort(node.id)
                            } else {
                                onSelectNode(node.id)
                            }
                        }
                        .testTag("patcher_node_${node.moduleId}"),
                ) {
                    Column(
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            AmberLedIndicator(active = !node.bypassed, color = accent)
                            Text(
                                text = def.shortName,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (node.bypassed) TextMuted else TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            text = node.activePresetName,
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            // MASTER Output Node
            val mX = (masterPos.x - with(density) { 46.dp.toPx() }).roundToInt()
            val mY = (masterPos.y - with(density) { 24.dp.toPx() }).roundToInt()
            Surface(
                color = EmeraldOk.copy(alpha = 0.16f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .offset { IntOffset(mX, mY) }
                    .size(width = 92.dp, height = 44.dp)
                    .border(
                        width = if (connectingFrom != null) 2.dp else 1.5.dp,
                        color = EmeraldOk,
                        shape = RoundedCornerShape(14.dp),
                    )
                    .clickable {
                        if (connectingFrom != null) onConnectPort(MASTER_NODE_ID)
                    }
                    .testTag("patcher_master_node"),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(EmeraldOk))
                    Spacer(Modifier.width(5.dp))
                    Text("MASTER", style = MaterialTheme.typography.labelLarge, color = EmeraldOk, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Active Cables quick-unlink chips
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(uiState.cables, key = { it.id }) { cable ->
                val fromName = uiState.nodes.firstOrNull { it.id == cable.fromNodeId }?.let { ModuleCatalog.get(it.moduleId).shortName } ?: "?"
                val toName = if (cable.toNodeId == MASTER_NODE_ID) "MASTER" else {
                    uiState.nodes.firstOrNull { it.id == cable.toNodeId }?.let { ModuleCatalog.get(it.moduleId).shortName } ?: "?"
                }
                Surface(
                    color = ModuleWell,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .border(1.dp, ConsoleBorder, RoundedCornerShape(8.dp))
                        .clickable { onRemoveCable(cable.id) },
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                    ) {
                        Text("$fromName → $toName", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        Icon(Icons.Rounded.Close, contentDescription = "Disconnect cable", tint = CrimsonPeak, modifier = Modifier.size(14.dp))
                    }
                }
            }
        }

        // Selected node inspector bar
        if (selectedNode != null) {
            val def = ModuleCatalog.get(selectedNode.moduleId)
            val accent = categoryColor(def.category)
            Surface(
                color = RackSurface,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(16.dp)),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        StatusPill(text = def.badge, color = accent)
                        Spacer(Modifier.height(2.dp))
                        Text(def.name, style = MaterialTheme.typography.titleSmall, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    FilledTonalButton(
                        onClick = { onConnectPort(selectedNode.id) },
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = if (connectingFrom == selectedNode.id) AmberPrimary else RackSurfaceHigh,
                            contentColor = if (connectingFrom == selectedNode.id) ObsidianBg else TextPrimary,
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("patcher_wire_button"),
                    ) {
                        Icon(Icons.Rounded.Cable, contentDescription = stringResource(R.string.cd_connect_port), modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (connectingFrom == selectedNode.id) "Cancel" else "Wire", style = MaterialTheme.typography.labelLarge)
                    }
                    IconButton(onClick = { onOpenInRack(selectedNode.id) }) {
                        Icon(Icons.Rounded.Tune, contentDescription = "Open in rack", tint = TealEffect)
                    }
                    IconButton(onClick = { onToggleBypass(selectedNode.id) }) {
                        Icon(Icons.Rounded.PowerSettingsNew, contentDescription = stringResource(R.string.cd_module_bypass), tint = if (selectedNode.bypassed) TextMuted else EmeraldOk)
                    }
                    if (uiState.nodes.size > 1) {
                        IconButton(onClick = { onRemoveNode(selectedNode.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = stringResource(R.string.cd_remove_node), tint = CrimsonPeak)
                        }
                    }
                }
            }
        }
    }
}
