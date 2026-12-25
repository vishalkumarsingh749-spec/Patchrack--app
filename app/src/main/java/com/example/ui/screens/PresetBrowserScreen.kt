package com.example.ui.screens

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
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.ModuleCatalog
import com.example.model.Preset
import com.example.model.PresetFolder
import com.example.ui.components.StatusPill
import com.example.ui.components.categoryColor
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
import com.example.viewmodel.StudioUiState

@Composable
fun PresetBrowserScreen(
    uiState: StudioUiState,
    allPresets: List<Preset>,
    onSearchChange: (String) -> Unit,
    onModuleFilterChange: (String?) -> Unit,
    onFolderFilterChange: (PresetFolder?) -> Unit,
    onCategoryFilterChange: (String) -> Unit,
    onToggleFavoritesOnly: () -> Unit,
    onLoadPreset: (Preset) -> Unit,
    onToggleFavorite: (Preset) -> Unit,
    onExportPreset: (Preset) -> Unit,
    onDeletePreset: (Preset) -> Unit,
    onImportFlmpst: () -> Unit,
    onSaveCurrent: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val availableCategories by remember(uiState.presetModuleFilter, uiState.presetFolderFilter, allPresets) {
        derivedStateOf {
            val base = allPresets.filter { p ->
                (uiState.presetModuleFilter == null || p.moduleId == uiState.presetModuleFilter) &&
                    (uiState.presetFolderFilter == null || p.folder == uiState.presetFolderFilter)
            }
            listOf("All") + base.map { it.category }.distinct().sorted()
        }
    }

    val filteredPresets by remember(
        allPresets,
        uiState.presetSearchQuery,
        uiState.presetModuleFilter,
        uiState.presetFolderFilter,
        uiState.presetCategoryFilter,
        uiState.showFavoritesOnly,
    ) {
        derivedStateOf {
            val q = uiState.presetSearchQuery.trim().lowercase()
            allPresets.filter { p ->
                (!uiState.showFavoritesOnly || p.isFavorite) &&
                    (uiState.presetModuleFilter == null || p.moduleId == uiState.presetModuleFilter) &&
                    (uiState.presetFolderFilter == null || p.folder == uiState.presetFolderFilter) &&
                    (uiState.presetCategoryFilter == "All" || p.category.equals(uiState.presetCategoryFilter, ignoreCase = true)) &&
                    (q.isEmpty() || p.name.lowercase().contains(q) ||
                        p.category.lowercase().contains(q) ||
                        ModuleCatalog.get(p.moduleId).name.lowercase().contains(q) ||
                        p.folder.displayName.lowercase().contains(q))
            }.sortedWith(compareByDescending<Preset> { !it.isFactory }.thenByDescending { it.isFavorite })
        }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        // Header & Actions
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Preset Library", style = MaterialTheme.typography.headlineSmall, color = TextPrimary)
                Text(
                    text = "${filteredPresets.size} shown • ${allPresets.size} total (.flmpst)",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary,
                )
            }
            OutlinedButton(
                onClick = onImportFlmpst,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier.testTag("import_flmpst_button"),
            ) {
                Icon(Icons.Rounded.UploadFile, contentDescription = stringResource(R.string.cd_import_preset), modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Import", style = MaterialTheme.typography.labelLarge)
            }
            Spacer(Modifier.width(6.dp))
            Button(
                onClick = onSaveCurrent,
                colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary, contentColor = ObsidianBg),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier.testTag("preset_save_current_button"),
            ) {
                Icon(Icons.Rounded.Save, contentDescription = stringResource(R.string.cd_save_preset), modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Save", style = MaterialTheme.typography.labelLarge)
            }
        }

        // Search input
        OutlinedTextField(
            value = uiState.presetSearchQuery,
            onValueChange = onSearchChange,
            placeholder = {
                Text(
                    "Search Choongtai, Trance Lead, Hard Bass, Nexus...",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = TextSecondary) },
            trailingIcon = {
                if (uiState.presetSearchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchChange("") }) {
                        Icon(Icons.Rounded.Clear, contentDescription = stringResource(R.string.cd_clear_search), tint = TextSecondary)
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = ModuleWell,
                unfocusedContainerColor = ModuleWell,
                focusedBorderColor = AmberPrimary,
                unfocusedBorderColor = ConsoleBorder,
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("preset_search_input"),
        )

        // My Presets Folder Pack Filter Row
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                FilterChip(
                    selected = uiState.presetFolderFilter == null && !uiState.showFavoritesOnly,
                    onClick = {
                        onFolderFilterChange(null)
                        if (uiState.showFavoritesOnly) onToggleFavoritesOnly()
                    },
                    label = { Text("All Packs") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AmberPrimary.copy(alpha = 0.2f),
                        selectedLabelColor = AmberPrimary,
                    ),
                )
            }
            item {
                FilterChip(
                    selected = uiState.showFavoritesOnly,
                    onClick = onToggleFavoritesOnly,
                    leadingIcon = {
                        Icon(Icons.Rounded.Favorite, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    label = { Text("Favorites") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = GoldAccent.copy(alpha = 0.2f),
                        selectedLabelColor = GoldAccent,
                        selectedLeadingIconColor = GoldAccent,
                    ),
                )
            }
            items(PresetFolder.entries) { folder ->
                val fileCount = uiState.folderFileCounts[folder]?.size ?: 0
                FilterChip(
                    selected = uiState.presetFolderFilter == folder,
                    onClick = { onFolderFilterChange(if (uiState.presetFolderFilter == folder) null else folder) },
                    leadingIcon = {
                        Icon(Icons.Rounded.Folder, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    label = { Text("${folder.diskPath.substringAfter("/")} ($fileCount)") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = TealEffect.copy(alpha = 0.2f),
                        selectedLabelColor = TealEffect,
                        selectedLeadingIconColor = TealEffect,
                    ),
                )
            }
        }

        // Module filter row
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            item {
                FilterChip(
                    selected = uiState.presetModuleFilter == null,
                    onClick = { onModuleFilterChange(null) },
                    label = { Text("All 36 Modules") },
                )
            }
            items(ModuleCatalog.allModules, key = { it.id }) { mod ->
                val c = categoryColor(mod.category)
                FilterChip(
                    selected = uiState.presetModuleFilter == mod.id,
                    onClick = { onModuleFilterChange(if (uiState.presetModuleFilter == mod.id) null else mod.id) },
                    label = { Text(mod.shortName) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = c.copy(alpha = 0.22f),
                        selectedLabelColor = c,
                    ),
                )
            }
        }

        // Category pills (Leads, Pads, Plucks, Basses, Strings, Choir, etc.)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(availableCategories) { cat ->
                val selected = uiState.presetCategoryFilter == cat
                Surface(
                    color = if (selected) RackSurfaceHigh else ModuleWell,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .border(1.dp, if (selected) AmberPrimary else ConsoleBorder, RoundedCornerShape(10.dp))
                        .clickable { onCategoryFilterChange(cat) }
                        .testTag("preset_cat_$cat"),
                ) {
                    Text(
                        text = cat,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) AmberPrimary else TextSecondary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    )
                }
            }
        }

        // Preset results list
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f),
        ) {
            if (filteredPresets.isEmpty()) {
                item {
                    Surface(
                        color = RackSurface,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, ConsoleBorder, RoundedCornerShape(16.dp)),
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(24.dp),
                        ) {
                            Icon(Icons.Rounded.Search, contentDescription = null, tint = TextMuted, modifier = Modifier.size(32.dp))
                            Text("No presets match filters", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text("Try clearing search or choosing All 36 Modules.", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                        }
                    }
                }
            } else {
                items(filteredPresets.take(250), key = { it.id }) { preset ->
                    val mod = ModuleCatalog.get(preset.moduleId)
                    val accent = categoryColor(mod.category)
                    Surface(
                        color = RackSurface,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, ConsoleBorder, RoundedCornerShape(14.dp))
                            .clickable { onLoadPreset(preset) }
                            .testTag("preset_item_${preset.id}"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = preset.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                    StatusPill(
                                        text = if (preset.isFactory) "FAC" else preset.sourceFormat.uppercase(),
                                        color = if (preset.isFactory) accent else EmeraldOk,
                                    )
                                }
                                Text(
                                    text = "${mod.name} • ${preset.category} • ${preset.folder.diskPath.substringAfter("/")}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(
                                onClick = { onToggleFavorite(preset) },
                                modifier = Modifier.testTag("fav_${preset.id}"),
                            ) {
                                Icon(
                                    imageVector = if (preset.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                    contentDescription = stringResource(R.string.cd_favorite_preset),
                                    tint = if (preset.isFavorite) GoldAccent else TextMuted,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            IconButton(onClick = { onExportPreset(preset) }) {
                                Icon(
                                    imageVector = Icons.Rounded.Download,
                                    contentDescription = stringResource(R.string.cd_export_preset),
                                    tint = TealEffect,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            if (!preset.isFactory) {
                                IconButton(onClick = { onDeletePreset(preset) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = stringResource(R.string.cd_delete_preset),
                                        tint = CrimsonPeak,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            } else {
                                IconButton(onClick = { onLoadPreset(preset) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = "Load preset",
                                        tint = AmberPrimary,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(10.dp)) }
        }
    }
}
