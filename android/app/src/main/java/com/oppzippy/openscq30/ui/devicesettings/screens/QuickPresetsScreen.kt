@file:OptIn(ExperimentalMaterial3Api::class)

package com.oppzippy.openscq30.ui.devicesettings.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.oppzippy.openscq30.R
import com.oppzippy.openscq30.lib.bindings.translateSettingId
import com.oppzippy.openscq30.lib.bindings.translateValue
import com.oppzippy.openscq30.lib.wrapper.QuickPreset
import com.oppzippy.openscq30.lib.wrapper.QuickPresetField
import com.oppzippy.openscq30.lib.wrapper.Select
import com.oppzippy.openscq30.lib.wrapper.Setting
import com.oppzippy.openscq30.lib.wrapper.Value
import com.oppzippy.openscq30.lib.wrapper.toValue
import com.oppzippy.openscq30.ui.Block
import com.oppzippy.openscq30.ui.canActivate
import com.oppzippy.openscq30.ui.dim
import com.oppzippy.openscq30.ui.eligibleFields
import com.oppzippy.openscq30.ui.theme.OpenSCQ30Theme
import com.oppzippy.openscq30.ui.tr

@Composable
fun QuickPresetsScreen(
    quickPresets: List<QuickPreset>,
    onActivate: (String) -> Unit,
    onCreate: (String) -> Unit,
    onEdit: (String) -> Unit,
    onDelete: (String) -> Unit,
) {
    Scaffold(
        floatingActionButton = { CreateQuickPresetFloatingButton(onCreate = onCreate) },
    ) { innerPadding ->
        Box(Modifier.padding(innerPadding)) {
            QuickPresetsList(
                quickPresets = quickPresets,
                onActivate = onActivate,
                onEdit = onEdit,
                onDelete = onDelete,
            )
        }
    }
}

@Composable
private fun QuickPresetsList(
    quickPresets: List<QuickPreset>,
    onActivate: (String) -> Unit,
    onEdit: (String) -> Unit,
    onDelete: (String) -> Unit,
) {
    var deleteDialog by remember { mutableStateOf<String?>(null) }
    deleteDialog?.let { currentDeleteDialog ->
        AlertDialog(
            onDismissRequest = { deleteDialog = null },
            confirmButton = {
                Button(
                    onClick = {
                        onDelete(currentDeleteDialog)
                        deleteDialog = null
                    },
                ) {
                    Text(stringResource(R.string.delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteDialog = null }) {
                    Text(stringResource(R.string.cancel))
                }
            },
            title = { Text(stringResource(R.string.delete_quick_preset)) },
            text = { Text(stringResource(R.string.delete_confirm, currentDeleteDialog)) },
        )
    }

    if (quickPresets.isNotEmpty()) {
        LazyColumn(Modifier.fillMaxSize()) {
            items(quickPresets) { preset ->
                Block {
                    Text(preset.name, fontWeight = FontWeight.Bold)
                    Text(tr("Ausgewählt: ", "Selected: ") + preset.fields.count { it.isEnabled }, color = dim)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Button(enabled = canActivate(preset), onClick = { onActivate(preset.name) }) {
                            Text(stringResource(R.string.activate))
                        }
                        TextButton(onClick = { onEdit(preset.name) }) { Text(stringResource(R.string.edit)) }
                        TextButton(onClick = { deleteDialog = preset.name }) { Text(stringResource(R.string.delete)) }
                    }
                }
            }
        }
    } else {
        Block {
            Text(stringResource(R.string.no_quick_presets))
            Text(
                tr(
                    "Tippe auf +, um deine aktuellen Einstellungen als Profil zu speichern.",
                    "Tap + to save your current settings as a preset.",
                ),
                color = dim,
            )
        }
    }
}

@Composable
private fun CreateQuickPresetFloatingButton(onCreate: (String) -> Unit) {
    var isDialogShown by remember { mutableStateOf(false) }
    if (isDialogShown) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { isDialogShown = false },
            confirmButton = {
                Button(
                    enabled = name.isNotBlank(),
                    onClick = {
                        isDialogShown = false
                        onCreate(name.trim())
                    },
                ) {
                    Text(stringResource(R.string.create))
                }
            },
            dismissButton = {
                TextButton(onClick = { isDialogShown = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
            title = { Text(stringResource(R.string.create_quick_preset)) },
            text = {
                TextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.name)) },
                )
            },
        )
    }

    FloatingActionButton(onClick = { isDialogShown = true }) {
        Icon(
            painter = painterResource(R.drawable.add_24px),
            contentDescription = stringResource(R.string.create),
        )
    }
}

@Composable
fun EditQuickPresetPage(
    settings: Map<String, Setting>,
    quickPreset: QuickPreset,
    onToggleSetting: (name: String, setting: String, isEnabled: Boolean) -> Unit,
    onLoadCurrentSettings: () -> Unit,
) {
    var isInfoDialogOpen by remember { mutableStateOf(false) }
    if (isInfoDialogOpen) {
        AlertDialog(
            onDismissRequest = { isInfoDialogOpen = false },
            confirmButton = {},
            dismissButton = { Button(onClick = { isInfoDialogOpen = false }) { Text(stringResource(R.string.close)) } },
            title = { Text(stringResource(R.string.load_current_settings)) },
            text = { Text(stringResource(R.string.load_current_settings_help)) },
        )
    }

    val allowed = eligibleFields(quickPreset)
    val groups = quickPreset.fields.filter { it.isEnabled || it.settingId in allowed }.groupBy {
        val id = it.settingId
        when {
            id !in allowed -> tr("Auswahl prüfen", "Review selection")

            id == "ambientSoundMode" || id == "transparencyMode" || id.contains(
                "Noise",
                true,
            ) -> tr("Geräuschsteuerung", "Noise control")

            id.startsWith(
                "left",
            ) || id.startsWith("right") || id == "touchTone" -> tr("Tastenbelegung", "Button controls")

            id.contains("Equalizer") || id == "surroundSound" || id == "volumeAdjustments" -> tr("Klang", "Sound")

            else -> tr("Weitere Optionen", "Other options")
        }
    }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Block {
                Text(
                    tr("Ausgewählt: ", "Selected: ") + quickPreset.fields.count {
                        it.isEnabled
                    },
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    tr(
                        "Markiere die gespeicherten Werte, die das Profil anwenden soll. Alles andere bleibt unverändert.",
                        "Select the saved values to apply. All other settings stay unchanged.",
                    ),
                    color = dim,
                )
                Text(
                    tr(
                        "Für andere Werte zuerst das Gerät einstellen und dann die aktuellen Werte übernehmen.",
                        "To change values, adjust your device first and then load the current settings.",
                    ),
                    color = dim,
                )
            }
        }
        item {
            Row {
                Button(
                    modifier = Modifier.weight(1f),
                    onClick = onLoadCurrentSettings,
                ) { Text(stringResource(R.string.load_current_settings)) }
                IconButton(onClick = { isInfoDialogOpen = true }) {
                    Icon(
                        painter = painterResource(R.drawable.info_24px),
                        contentDescription = stringResource(R.string.information),
                    )
                }
            }
        }
        groups.forEach { (group, fields) ->
            item {
                Block {
                    Text(group, fontWeight = FontWeight.Bold)
                    if (group ==
                        tr("Auswahl prüfen", "Review selection")
                    ) {
                        Text(
                            tr(
                                "Entferne unpassende Werte, bevor du das Profil aktivierst.",
                                "Remove incompatible values before activating this preset.",
                            ),
                            color = dim,
                        )
                    }
                    fields.sortedBy {
                        when (it.settingId) {
                            "ambientSoundMode" -> 0
                            "noiseCancelingMode" -> 1
                            else -> 2
                        }
                    }.forEach { field ->
                        Row(
                            Modifier.toggleable(field.isEnabled, role = Role.Checkbox) {
                                onToggleSetting(quickPreset.name, field.settingId, it)
                            },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
                                val label = when (field.settingId) {
                                    "volumeAdjustments" -> tr("Eigene EQ-Kurve", "Custom EQ curve")
                                    "presetEqualizerProfile" -> tr("Klangprofil", "Sound preset")
                                    else -> translateSettingId(field.settingId)
                                }
                                Text(label, fontWeight = FontWeight.Medium)
                                val eq = settings[field.settingId] as? Setting.PresetEqualizerProfileSelect
                                val value = when (val v = field.value) {
                                    is Value.I16VecValue -> v.value.size.toString() + tr(" Frequenzbänder", " bands")

                                    is Value.BoolValue -> if (v.value) tr("Ein", "On") else tr("Aus", "Off")

                                    is Value.OptionalStringValue -> if (v.value ==
                                        null
                                    ) {
                                        tr("Keine Aktion", "No action")
                                    } else {
                                        eq?.select?.let { it.localizedOptions.getOrNull(it.options.indexOf(v.value)) }
                                            ?: translateValue(settings[field.settingId], v)
                                    }

                                    else -> translateValue(settings[field.settingId], v)
                                }
                                if (field.settingId in allowed) Text(value, color = dim)
                            }
                            Checkbox(checked = field.isEnabled, onCheckedChange = null)
                        }
                    }
                }
            }
        }
    }
}

@Preview
@Composable
private fun PreviewQuickPresetsList() {
    OpenSCQ30Theme {
        QuickPresetsList(
            quickPresets = listOf(
                QuickPreset(name = "Preset 1", fields = emptyList()),
                QuickPreset(name = "Preset 2", fields = emptyList()),
                QuickPreset(name = "Preset 3", fields = emptyList()),
            ),
            onEdit = {},
            onActivate = {},
            onDelete = {},
        )
    }
}

@Preview
@Composable
private fun PreviewEditQuickPresetPage() {
    OpenSCQ30Theme {
        EditQuickPresetPage(
            settings = mapOf(
                Pair(
                    "test",
                    Setting.SelectSetting(
                        setting = Select(
                            options = listOf("a", "b", "c"),
                            localizedOptions = listOf("A", "B", "C"),
                        ),
                        value = "b",
                    ),
                ),
            ),
            quickPreset = QuickPreset(
                name = "Preset 1",
                fields = listOf(QuickPresetField("test", "b".toValue(), true)),
            ),
            onToggleSetting = { _, _, _ -> },
            onLoadCurrentSettings = {},
        )
    }
}
