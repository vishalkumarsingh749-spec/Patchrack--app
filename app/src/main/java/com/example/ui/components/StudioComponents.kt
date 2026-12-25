package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.ModuleCategory
import com.example.model.ParamDef
import com.example.ui.theme.AmberDim
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.ConsoleBorder
import com.example.ui.theme.CrimsonPeak
import com.example.ui.theme.EmeraldOk
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.ModuleWell
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.RackSurface
import com.example.ui.theme.RackSurfaceHigh
import com.example.ui.theme.TealEffect
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VioletThirdParty
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

fun categoryColor(category: ModuleCategory): Color = when (category) {
    ModuleCategory.INSTRUMENT -> AmberPrimary
    ModuleCategory.EFFECT -> TealEffect
    ModuleCategory.THIRD_PARTY -> VioletThirdParty
}

@Composable
fun RotaryKnobControl(
    param: ParamDef,
    value: Float,
    modulatedValue: Float?,
    accentColor: Color,
    isAutomated: Boolean,
    onValueChange: (Float) -> Unit,
    onAutomationClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var dragAccumulator by remember(param.id) { mutableFloatStateOf(value) }
    val displayVal = (modulatedValue ?: value).coerceIn(0f, 1f)

    Surface(
        color = ModuleWell,
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
            .border(1.dp, if (isAutomated) accentColor.copy(alpha = 0.55f) else ConsoleBorder, RoundedCornerShape(14.dp)),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = param.shortLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 4.dp),
                )
                IconButton(
                    onClick = onAutomationClick,
                    modifier = Modifier.testTag("auto_btn_${param.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoGraph,
                        contentDescription = stringResource(R.string.cd_knob_automation),
                        tint = if (isAutomated) TealEffect else TextMuted,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(64.dp)
                    .pointerInput(param.id) {
                        detectDragGestures(
                            onDragStart = { dragAccumulator = value },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                dragAccumulator = (dragAccumulator - dragAmount.y / 190f).coerceIn(0f, 1f)
                                onValueChange(dragAccumulator)
                            },
                        )
                    }
                    .pointerInput(param.id) {
                        detectTapGestures(
                            onDoubleTap = { onValueChange(param.defaultValue) },
                        )
                    }
                    .testTag("knob_${param.id}"),
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val stroke = 5.dp.toPx()
                    val diameter = size.minDimension - stroke * 2
                    val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
                    val arcSize = Size(diameter, diameter)

                    // Background track
                    drawArc(
                        color = ConsoleBorder,
                        startAngle = 135f,
                        sweepAngle = 270f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = stroke, cap = StrokeCap.Round),
                    )

                    // Active value arc
                    drawArc(
                        color = accentColor,
                        startAngle = 135f,
                        sweepAngle = 270f * value.coerceIn(0f, 1f),
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = stroke, cap = StrokeCap.Round),
                    )

                    // Modulated automation ring overlay
                    if (isAutomated && modulatedValue != null) {
                        drawArc(
                            color = TealEffect.copy(alpha = 0.85f),
                            startAngle = 135f,
                            sweepAngle = 270f * displayVal,
                            useCenter = false,
                            topLeft = Offset(topLeft.x + stroke * 1.4f, topLeft.y + stroke * 1.4f),
                            size = Size(diameter - stroke * 2.8f, diameter - stroke * 2.8f),
                            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
                        )
                    }

                    // Inner rotary dial cap
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val capRadius = diameter * 0.34f
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFF2B3548), Color(0xFF141922)),
                            center = Offset(center.x - 4f, center.y - 4f),
                            radius = capRadius * 1.6f,
                        ),
                        radius = capRadius,
                        center = center,
                    )

                    // Indicator needle
                    val angleDeg = 135f + 270f * displayVal
                    val angleRad = (angleDeg * PI / 180.0).toFloat()
                    val needleStart = Offset(
                        center.x + cos(angleRad) * capRadius * 0.25f,
                        center.y + sin(angleRad) * capRadius * 0.25f,
                    )
                    val needleEnd = Offset(
                        center.x + cos(angleRad) * capRadius * 0.92f,
                        center.y + sin(angleRad) * capRadius * 0.92f,
                    )
                    drawLine(
                        color = if (isAutomated) TealEffect else accentColor,
                        start = needleStart,
                        end = needleEnd,
                        strokeWidth = 2.5.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }
            }

            Spacer(Modifier.height(2.dp))
            Text(
                text = param.formatValue(displayVal),
                style = MaterialTheme.typography.labelMedium,
                color = if (isAutomated) TealEffect else TextPrimary,
                maxLines = 1,
            )
            Text(
                text = param.name,
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun WaveformOscilloscope(
    samples: FloatArray,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(ObsidianBg)
            .border(1.dp, ConsoleBorder, RoundedCornerShape(8.dp)),
    ) {
        val midY = size.height / 2f
        drawLine(
            color = ConsoleBorder.copy(alpha = 0.6f),
            start = Offset(0f, midY),
            end = Offset(size.width, midY),
            strokeWidth = 1.dp.toPx(),
        )
        if (samples.size < 2) return@Canvas
        val path = Path()
        val dx = size.width / (samples.size - 1)
        samples.forEachIndexed { idx, s ->
            val x = idx * dx
            val y = midY - s.coerceIn(-1f, 1f) * (size.height * 0.42f)
            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path = path,
            color = accent,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
        )
    }
}

@Composable
fun StereoVuMeter(
    leftPeak: Float,
    rightPeak: Float,
    modifier: Modifier = Modifier,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        modifier = modifier,
    ) {
        listOf(leftPeak, rightPeak).forEach { level ->
            Canvas(
                modifier = Modifier
                    .width(6.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(3.dp))
                    .background(ObsidianBg),
            ) {
                val fillH = size.height * level.coerceIn(0f, 1f)
                val top = size.height - fillH
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(CrimsonPeak, GoldAccent, EmeraldOk),
                        startY = 0f,
                        endY = size.height,
                    ),
                    topLeft = Offset(0f, top),
                    size = Size(size.width, fillH),
                    cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                )
            }
        }
    }
}

@Composable
fun MiniPianoKeyboard(
    octave: Int,
    accent: Color,
    onNoteOn: (Int) -> Unit,
    onNoteOff: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val notes = listOf(
        0 to "C", 1 to "C#", 2 to "D", 3 to "D#", 4 to "E",
        5 to "F", 6 to "F#", 7 to "G", 8 to "G#", 9 to "A", 10 to "A#", 11 to "B", 12 to "C",
    )
    val baseMidi = (octave + 1) * 12
    val whiteNotes = notes.filter { !it.second.contains("#") }

    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier
            .fillMaxWidth()
            .height(68.dp),
    ) {
        whiteNotes.forEach { (semi, label) ->
            val midi = baseMidi + semi
            Box(
                contentAlignment = Alignment.BottomCenter,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(8.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(RackSurfaceHigh, Color(0xFFD5DCE8)),
                        ),
                    )
                    .border(1.dp, ConsoleBorder, RoundedCornerShape(8.dp))
                    .pointerInput(midi) {
                        detectTapGestures(
                            onPress = {
                                onNoteOn(midi)
                                tryAwaitRelease()
                                onNoteOff(midi)
                            },
                        )
                    }
                    .testTag("piano_key_$label$octave"),
            ) {
                Text(
                    text = label,
                    color = ObsidianBg,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
            }
        }
    }
}

@Composable
fun FpcDrumPadGrid(
    onTriggerPad: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val labels = listOf(
        "KICK", "SNARE", "HAT C", "CLAP",
        "SUB K", "RIM", "HAT O", "PERC",
        "TOM L", "TOM M", "TOM H", "CRASH",
        "SHKR", "RIDE", "BELL", "FX",
    )
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        for (row in 0 until 4) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                for (col in 0 until 4) {
                    val idx = row * 4 + col
                    val padColor = when (col) {
                        0 -> AmberPrimary
                        1 -> TealEffect
                        2 -> GoldAccent
                        else -> VioletThirdParty
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(ModuleWell)
                            .border(1.5.dp, padColor.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                            .clickable { onTriggerPad(idx) }
                            .testTag("fpc_pad_$idx"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(padColor),
                            )
                            Text(
                                text = labels[idx],
                                style = MaterialTheme.typography.labelMedium,
                                color = TextPrimary,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EffectorXyPad(
    x: Float,
    y: Float,
    onXyChange: (Float, Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(140.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(ObsidianBg)
            .border(1.dp, TealEffect.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
            .pointerInput(Unit) {
                detectDragGestures { change, _ ->
                    change.consume()
                    val nx = (change.position.x / size.width).coerceIn(0f, 1f)
                    val ny = (1f - change.position.y / size.height).coerceIn(0f, 1f)
                    onXyChange(nx, ny)
                }
            }
            .testTag("effector_xy_pad"),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            for (i in 1..3) {
                drawLine(ConsoleBorder, Offset(size.width * i / 4f, 0f), Offset(size.width * i / 4f, size.height), 1.dp.toPx())
                drawLine(ConsoleBorder, Offset(0f, size.height * i / 4f), Offset(size.width, size.height * i / 4f), 1.dp.toPx())
            }
            val cx = x.coerceIn(0f, 1f) * size.width
            val cy = (1f - y.coerceIn(0f, 1f)) * size.height
            drawCircle(TealEffect.copy(alpha = 0.25f), radius = 26.dp.toPx(), center = Offset(cx, cy))
            drawCircle(TealEffect, radius = 9.dp.toPx(), center = Offset(cx, cy))
        }
        Text(
            text = "XY FX PAD  X:${(x * 100).toInt()}%  Y:${(y * 100).toInt()}%",
            style = MaterialTheme.typography.labelMedium,
            color = TealEffect,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp),
        )
    }
}

@Composable
fun StatusPill(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = color.copy(alpha = 0.16f),
        shape = RoundedCornerShape(8.dp),
        modifier = modifier.border(1.dp, color.copy(alpha = 0.4f), RoundedCornerShape(8.dp)),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

@Composable
fun AmberLedIndicator(active: Boolean, color: Color = AmberPrimary) {
    Box(
        modifier = Modifier
            .size(9.dp)
            .clip(CircleShape)
            .background(if (active) color else AmberDim.copy(alpha = 0.4f)),
    )
}
