package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Transform
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.FstConversionResult
import com.example.model.ModuleCatalog
import com.example.model.PresetFolder
import com.example.ui.components.StatusPill
import com.example.ui.components.categoryColor
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.ConsoleBorder
import com.example.ui.theme.EmeraldOk
import com.example.ui.theme.ModuleWell
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.RackSurface
import com.example.ui.theme.TealEffect
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VioletThirdParty
import com.example.viewmodel.StudioUiState
import java.io.File

@Composable
fun ToolsScreen(
    uiState: StudioUiState,
    onPickFstFile: () -> Unit,
    onRunSampleFst: (String, String, List<Float>) -> Unit,
    onSaveConvertedFst: (FstConversionResult) -> Unit,
    onLoadPackFile: (File) -> Unit,
    onImportFlmpst: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val fst = uiState.lastFstResult

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxSize(),
    ) {
        item {
            Column {
                Text("FST Converter & Packs", style = MaterialTheme.typography.headlineSmall, color = TextPrimary)
                Text(
                    "Convert PC FL Studio .fst presets into Android DSP .flmpst format and browse pack folders.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
            }
        }

        // .fst Converter Card
        item {
            Surface(
                color = RackSurface,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, AmberPrimary.copy(alpha = 0.5f), RoundedCornerShape(20.dp)),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(14.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Rounded.Transform, contentDescription = null, tint = AmberPrimary)
                        Text("PC .FST → .FLMPST Converter", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    }
                    Text(
                        "Parses FLhd/FLdt binary headers, detects plugin/VST names, converts knob bytes, and maps unsupported PC VSTs directly to native DSP engines.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onPickFstFile,
                            colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary, contentColor = ObsidianBg),
                            modifier = Modifier.weight(1f).testTag("pick_fst_button"),
                        ) {
                            Icon(Icons.Rounded.UploadFile, contentDescription = stringResource(R.string.cd_convert_fst), modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Import .fst")
                        }
                        OutlinedButton(
                            onClick = onImportFlmpst,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("Import .flmpst")
                        }
                    }

                    Text("TEST WITH SAMPLE PC .FST BINARIES", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        val samples = listOf(
                            Triple("Serum_Trance", "Serum", listOf(0.84f, 0.78f, 0.34f, 0.25f, 0.65f, 0.8f, 0.45f)),
                            Triple("Valhalla_Hall", "ValhallaVintageVerb", listOf(0.46f, 0.76f, 0.58f, 0.42f, 0.32f, 0.4f, 0.55f)),
                            Triple("RC20_Cassette", "RC-20 Retro Color", listOf(0.44f, 0.68f, 0.3f, 0.22f, 0.38f, 0.52f, 0.6f)),
                            Triple("Nexus_Choir", "reFX Nexus", listOf(0.95f, 0.48f, 0.62f, 0.25f, 0.88f, 0.3f, 0.68f)),
                            Triple("Ott_Glue", "OTT", listOf(0.58f, 0.62f, 0.68f, 0.32f, 0.66f, 0.76f, 0.54f)),
                        )
                        items(samples) { (file, plugin, knobs) ->
                            Surface(
                                color = ModuleWell,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .border(1.dp, ConsoleBorder, RoundedCornerShape(10.dp))
                                    .clickable { onRunSampleFst(file, plugin, knobs) }
                                    .testTag("sample_fst_$file"),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                ) {
                                    Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, tint = TealEffect, modifier = Modifier.size(16.dp))
                                    Text("$file.fst", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                                }
                            }
                        }
                    }

                    if (fst != null) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(ObsidianBg)
                                .border(1.dp, EmeraldOk.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                                .padding(12.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                StatusPill(text = fst.headerMagic, color = EmeraldOk)
                                StatusPill(
                                    text = if (fst.isVstReplacedByDsp) "VST→DSP" else "NATIVE",
                                    color = if (fst.isVstReplacedByDsp) VioletThirdParty else TealEffect,
                                )
                                Text(fst.fileName, style = MaterialTheme.typography.labelMedium, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Text(
                                text = "Detected: ${fst.detectedPluginName}  →  ${fst.mappedModuleName}",
                                style = MaterialTheme.typography.titleSmall,
                                color = AmberPrimary,
                            )
                            Text(fst.explanation, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            Text(
                                text = "PPQ: ${fst.ppq} • Channels: ${fst.channelCount} • Events: ${fst.extractedEvents.size} • Knobs: ${fst.convertedParams.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted,
                            )
                            fst.extractedEvents.take(5).forEach { ev ->
                                Text("• $ev", style = MaterialTheme.typography.labelSmall, color = TealEffect)
                            }
                            Button(
                                onClick = { onSaveConvertedFst(fst) },
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldOk, contentColor = ObsidianBg),
                                modifier = Modifier.fillMaxWidth().testTag("save_converted_fst_button"),
                            ) {
                                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Save & Load as ${fst.suggestedPresetName}.flmpst")
                            }
                        }
                    }
                }
            }
        }

        // Real My Presets Pack Folder Tree
        item {
            Text("MY PRESETS PACK FOLDERS", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
        }

        items(PresetFolder.entries) { folder ->
            val files = uiState.folderFileCounts[folder].orEmpty()
            Surface(
                color = RackSurface,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, ConsoleBorder, RoundedCornerShape(16.dp)),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(12.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Rounded.Folder, contentDescription = null, tint = AmberPrimary)
                            Text(folder.displayName, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        }
                        StatusPill(text = "${files.size} FILES", color = TealEffect)
                    }
                    if (files.isEmpty()) {
                        Text(
                            "No saved .flmpst files yet. Save a preset to populate this folder.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted,
                        )
                    } else {
                        files.take(6).forEach { file ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(ModuleWell)
                                    .clickable { onLoadPackFile(file) }
                                    .padding(horizontal = 10.dp, vertical = 10.dp),
                            ) {
                                Icon(Icons.Rounded.InsertDriveFile, contentDescription = null, tint = EmeraldOk, modifier = Modifier.size(16.dp))
                                Text(file.name, style = MaterialTheme.typography.labelMedium, color = TextPrimary, modifier = Modifier.weight(1f))
                                Text("LOAD", style = MaterialTheme.typography.labelSmall, color = AmberPrimary)
                            }
                        }
                    }
                }
            }
        }

        // VST -> DSP Compatibility Guide
        item {
            Text("VST → ANDROID DSP RECREATION MAP", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
        }
        items(ModuleCatalog.allModules.filter { it.vstEquivalents.isNotEmpty() }, key = { "vst_${it.id}" }) { mod ->
            val accent = categoryColor(mod.category)
            Surface(
                color = RackSurface,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, ConsoleBorder, RoundedCornerShape(12.dp)),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(mod.name, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        Text(
                            "Replaces: ${mod.vstEquivalents.joinToString(", ")}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted,
                        )
                    }
                    StatusPill(text = mod.badge, color = accent)
                }
            }
        }

        item { Spacer(Modifier.height(10.dp)) }
    }
}
