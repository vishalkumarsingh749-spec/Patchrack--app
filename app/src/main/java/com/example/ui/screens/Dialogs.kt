package com.example.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.ModuleCatalog
import com.example.model.ModuleCategory
import com.example.model.PresetFolder
import com.example.ui.components.StatusPill
import com.example.ui.components.categoryColor
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.ConsoleBorder
import com.example.ui.theme.ModuleWell
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.RackSurface
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun ModulePickerDialog(
    onDismiss: () -> Unit,
    onSelectModule: (String) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var selectedCat by remember { mutableStateOf<ModuleCategory?>(null) }

    val filtered = ModuleCatalog.allModules.filter { mod ->
        (selectedCat == null || mod.category == selectedCat) &&
            (query.isBlank() || mod.name.contains(query, ignoreCase = true) ||
                mod.description.contains(query, ignoreCase = true))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = RackSurface,
        title = { Text("Add Studio Module (${ModuleCatalog.allModules.size})", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search Harmor, Delay, Gross Beat, RC-20...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("module_picker_search"),
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterChip(
                            selected = selectedCat == null,
                            onClick = { selectedCat = null },
                            label = { Text("All") },
                        )
                    }
                    items(ModuleCategory.entries) { cat ->
                        FilterChip(
                            selected = selectedCat == cat,
                            onClick = { selectedCat = if (selectedCat == cat) null else cat },
                            label = { Text(cat.label) },
                        )
                    }
                }
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                ) {
                    items(filtered, key = { it.id }) { mod ->
                        val accent = categoryColor(mod.category)
                        Surface(
                            color = ModuleWell,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, ConsoleBorder, RoundedCornerShape(12.dp))
                                .clickable {
                                    onSelectModule(mod.id)
                                    onDismiss()
                                }
                                .testTag("pick_module_${mod.id}"),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.padding(12.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(mod.name, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                    Text(
                                        mod.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Spacer(Modifier.padding(horizontal = 4.dp))
                                StatusPill(text = mod.badge, color = accent)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = TextSecondary) }
        },
    )
}

@Composable
fun SavePresetDialog(
    moduleId: String,
    initialName: String,
    onDismiss: () -> Unit,
    onSave: (name: String, category: String, folder: PresetFolder) -> Unit,
) {
    val mod = ModuleCatalog.get(moduleId)
    var name by remember { mutableStateOf(initialName) }
    var category by remember { mutableStateOf(mod.presetCategories.first()) }
    var folder by remember { mutableStateOf(mod.defaultFolder) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = RackSurface,
        title = { Text("Save .flmpst Preset", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Module: ${mod.name}", style = MaterialTheme.typography.labelMedium, color = AmberPrimary)
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Preset Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("save_preset_name_input"),
                )
                Text("Category", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(mod.presetCategories) { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat) },
                        )
                    }
                }
                Text("Pack Folder", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(PresetFolder.entries) { f ->
                        FilterChip(
                            selected = folder == f,
                            onClick = { folder = f },
                            label = { Text(f.diskPath.substringAfter("/")) },
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    "Saves to ${folder.displayName}/${name.ifBlank { "Untitled" }}.flmpst",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(name, category, folder)
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary, contentColor = ObsidianBg),
                modifier = Modifier.testTag("confirm_save_preset_button"),
            ) {
                Text("Save Preset")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) }
        },
    )
}
