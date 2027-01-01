package com.oppzippy.openscq30.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.core.content.edit
import com.oppzippy.openscq30.ui.deviceselection.AndroidAliasButton

internal val deviceIcons = listOf("phone", "laptop", "tablet", "pc", "tv", "music", "speaker")
private val iconLabels get() = listOf(
    tr("Handy", "Phone"),
    "Laptop",
    "Tablet",
    "PC",
    "TV",
    tr("Musik", "Music"),
    tr("Box", "Speaker"),
)

/** Android aliases apply to our paired device only. Remote multipoint sources stay local. */
@Composable
internal fun DisplayNameDialog(
    address: String,
    peer: String?,
    initialName: String,
    initialIcon: String,
    demo: Boolean,
    dismiss: () -> Unit,
    changed: () -> Unit,
) {
    val prefs = pilotPreferences()
    val book = SourceBook(prefs, demo)
    val key = if (peer == null) "name-$address" else "name-${book.scope}-$peer"
    var name by remember(key) { mutableStateOf(initialName) }
    var icon by remember(key) { mutableStateOf(initialIcon) }

    fun save(useOriginal: Boolean) {
        prefs.edit {
            if (peer != null) remove("hidden-aliases-${book.scope}-$peer")
            if (useOriginal) {
                remove(key)
            } else {
                putString(key, name.trim())
                if (peer != null) putString("icon-${book.scope}-$peer", icon)
            }
        }
        changed()
        dismiss()
    }

    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text(tr("Anzeigename", "Display name")) },
        text = {
            Column {
                OutlinedTextField(name, { name = it.take(36) }, singleLine = true)
                TextButton(onClick = { save(true) }) {
                    Text(tr("Originalnamen verwenden", "Use original name"))
                }
                if (peer == null && !demo) AndroidAliasButton(address, name) { save(true) }
                if (peer != null) {
                    book.alternatives(peer).forEach { alias ->
                        TextButton(onClick = { name = alias }) { Text(alias) }
                    }
                    deviceIcons.zip(iconLabels).chunked(4).forEach { icons ->
                        Row {
                            icons.forEach { (item, label) ->
                                IconButton(
                                    onClick = { icon = item },
                                    modifier = Modifier.semantics {
                                        contentDescription = label
                                        selected = icon == item
                                    },
                                ) { Glyph(item, if (icon == item) blue else dim) }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank(), onClick = { save(false) }) { Text(tr("Speichern", "Save")) }
        },
        dismissButton = { TextButton(onClick = dismiss) { Text(tr("Abbrechen", "Cancel")) } },
    )
}
