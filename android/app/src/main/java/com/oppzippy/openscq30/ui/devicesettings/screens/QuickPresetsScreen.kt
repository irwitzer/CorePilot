@file:OptIn(ExperimentalMaterial3Api::class)

package com.oppzippy.openscq30.ui.devicesettings.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.oppzippy.openscq30.ui.Glyph
import com.oppzippy.openscq30.ui.PeerDrag
import com.oppzippy.openscq30.ui.blue
import com.oppzippy.openscq30.ui.canActivate
import com.oppzippy.openscq30.ui.dim
import com.oppzippy.openscq30.ui.profileOrder
import com.oppzippy.openscq30.ui.theme.OpenSCQ30Theme
import com.oppzippy.openscq30.ui.tr

@Composable
fun QuickPresetsScreen(
    address: String,
    quickPresets: List<QuickPreset>,
    settings: Map<String, Setting>,
    onActivate: (String) -> Unit,
    onCreate: (String) -> Unit,
    onEdit: (String) -> Unit,
    onDelete: (String) -> Unit,
) {
    Scaffold(
        floatingActionButton = { CreateQuickPresetFloatingButton(quickPresets.map { it.name }, onCreate) },
    ) { innerPadding ->
        Box(Modifier.padding(innerPadding)) {
            QuickPresetsList(
                address = address,
                quickPresets = quickPresets,
                settings = settings,
                onActivate = onActivate,
                onEdit = onEdit,
                onDelete = onDelete,
            )
        }
    }
}

@Composable
private fun QuickPresetsList(
    address: String,
    quickPresets: List<QuickPreset>,
    settings: Map<String, Setting>,
    onActivate: (String) -> Unit,
    onEdit: (String) -> Unit,
    onDelete: (String) -> Unit,
) {
    val order = profileOrder(address, quickPresets.map { it.name })
    var deleteDialog by remember { mutableStateOf<String?>(null) }
    deleteDialog?.let { currentDeleteDialog ->
        AlertDialog(
            onDismissRequest = { deleteDialog = null },
            confirmButton = {
                Button(
                    onClick = {
                        order.forget(currentDeleteDialog)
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
        var sorting by remember { mutableStateOf(false) }
        val drag = remember(address) { PeerDrag() }
        val scroll = rememberScrollState()
        Column(Modifier.fillMaxSize().then(drag.edge(scroll)).verticalScroll(scroll).padding(bottom = 84.dp)) {
            TextButton(onClick = { sorting = !sorting }, modifier = Modifier.align(Alignment.End)) {
                Text(if (sorting) tr("Fertig", "Done") else tr("Reihenfolge", "Reorder"))
            }
            order.all.forEachIndexed { index, name ->
                androidx.compose.runtime.key(name) {
                    val preset = quickPresets.first { it.name == name }
                    Block(
                        Modifier.then(drag.item(name, scroll, false, order = order.all))
                            .then(
                                drag.handle(name, scroll, false, {
                                }) { order.place(name, it) },
                            ).padding(bottom = 8.dp),
                    ) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(name, fontWeight = FontWeight.Bold, fontSize = 19.sp)
                                Text(
                                    tr("Ausgewählt · ", "Selected · ") + preset.fields.count {
                                        it.isEnabled
                                    },
                                    color = dim,
                                )
                            }
                            if (sorting) {
                                ProfileAction("up", tr("Nach oben", "Move up"), index > 0) {
                                    order.place(
                                        name,
                                        order.all[
                                            index -
                                                1,
                                        ],
                                    )
                                }
                                ProfileAction("down", tr("Nach unten", "Move down"), index < order.all.lastIndex) {
                                    order.place(name, order.all[index + 1])
                                }
                            } else {
                                val hidden = name in order.hidden
                                ProfileAction("edit", tr("Bearbeiten", "Edit")) { onEdit(name) }
                                ProfileAction(
                                    if (hidden) "hidden" else "eye",
                                    if (hidden) tr("Einblenden", "Show") else tr("Ausblenden", "Hide"),
                                ) {
                                    order.toggle(name)
                                }
                                ProfileAction("trash", tr("Löschen", "Delete")) { deleteDialog = name }
                            }
                        }
                    }
                }
            }
        }
    } else {
        Block {
            Text(stringResource(R.string.no_quick_presets))
            Text(
                tr(
                    "Mit + wählst du aus, was das Profil ändern soll.",
                    "Tap + to choose what your preset changes.",
                ),
                color = dim,
            )
        }
    }
}

@Composable
private fun CreateQuickPresetFloatingButton(names: List<String>, onCreate: (String) -> Unit) {
    var isDialogShown by remember { mutableStateOf(false) }
    if (isDialogShown) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { isDialogShown = false },
            confirmButton = {
                Button(
                    enabled = name.isNotBlank() && name.trim() !in names && name.length <= 120,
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
                    isError = name.trim() in names || name.length > 120,
                    singleLine = true,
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
private fun ProfileAction(icon: String, label: String, enabled: Boolean = true, action: () -> Unit) {
    IconButton(onClick = action, enabled = enabled, modifier = Modifier.semantics { contentDescription = label }) {
        Glyph(icon, if (enabled && icon != "hidden") blue else dim)
    }
}
