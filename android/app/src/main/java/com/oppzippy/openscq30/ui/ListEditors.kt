package com.oppzippy.openscq30.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit

@Composable
internal fun DashboardEditor(address: String, title: String, available: Set<CardId>) {
    val prefs = pilotPreferences()
    var layout by remember(address) { mutableStateOf(DashboardLayout.read(prefs, address)) }
    fun update(next: DashboardLayout) {
        layout = next
        next.save(prefs, address)
    }
    EditorList(
        title = title,
        hint = tr(
            "Am Griff ziehen, mit dem Auge ausblenden. Die Funktion bleibt aktiv.",
            "Drag the handle to reorder. Hiding a card keeps its function active.",
        ),
        ids = layout.order.filter { it in available }.map { it.name },
        hidden = layout.hidden.map { it.name }.toSet(),
        label = { CardId.valueOf(it).title },
        move = { from, to -> update(layout.reorder(CardId.valueOf(from), CardId.valueOf(to), available)) },
        toggle = { update(layout.toggle(CardId.valueOf(it))) },
        reset = { update(DashboardLayout.parse(null, emptySet())) },
    )
}

@Composable
internal fun SourceEditor(prefs: android.content.SharedPreferences = pilotPreferences()) {
    val book = remember(prefs) { SourceBook(prefs, false) }
    var revision by remember { mutableIntStateOf(0) }
    DisposableEffect(prefs) {
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, changed ->
            if (changed == null || changed.contains(book.scope)) revision++
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    val order = remember(revision) { book.order - book.removed }
    var edit by remember { mutableStateOf<String?>(null) }
    var remove by remember { mutableStateOf<String?>(null) }
    fun name(id: String) = book.label(id, "")
    EditorList(
        title = tr("Für alle Geräte auf diesem Telefon oder Tablet", "Shared on this phone or tablet"),
        hint = tr(
            "Namen, Symbole und Reihenfolge gelten für alle Multipoint-Geräte. Die Kopplungen bleiben unverändert.",
            "Names, icons and order apply to all multipoint devices. Pairings stay unchanged.",
        ),
        ids = order,
        hidden = book.hidden,
        label = ::name,
        icon = { sourceIcon(name(it), book.icon(it)) },
        move = { from, to ->
            val all = book.order
            val next = reorderSubset(all, all - book.hidden - book.removed, from, to)
            prefs.edit { putString(book.orderKey, next.joinToString(",")) }
        },
        toggle = { id ->
            val hidden = book.hidden
            prefs.edit { putStringSet(book.hiddenKey, if (id in hidden) hidden - id else hidden + id) }
        },
        editName = { edit = it },
        delete = { remove = it },
        removed = book.removed.sorted(),
        restore = { book.include(it, true) },
    )
    edit?.let { id ->
        DisplayNameDialog(id, id, name(id), sourceIcon(name(id), book.icon(id)), false, { edit = null }) { revision++ }
    }
    remove?.let { id ->
        AlertDialog(
            onDismissRequest = { remove = null },
            title = { Text(name(id)) },
            text = {
                Text(
                    tr(
                        "Aus der gemeinsamen Liste entfernen? Die Bluetooth-Kopplung bleibt erhalten.",
                        "Remove from the shared list? The Bluetooth pairing will be kept.",
                    ),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    book.include(id, false)
                    remove = null
                }) { Text(tr("Entfernen", "Remove")) }
            },
            dismissButton = { TextButton(onClick = { remove = null }) { Text(tr("Abbrechen", "Cancel")) } },
        )
    }
}

@Composable
private fun EditorList(
    title: String,
    hint: String,
    ids: List<String>,
    hidden: Set<String>,
    label: (String) -> String,
    move: (String, String) -> Unit,
    toggle: (String) -> Unit,
    icon: ((String) -> String)? = null,
    reset: (() -> Unit)? = null,
    editName: ((String) -> Unit)? = null,
    delete: ((String) -> Unit)? = null,
    removed: List<String> = emptyList(),
    restore: ((String) -> Unit)? = null,
) {
    val scroll = rememberScrollState()
    val drag = remember { PeerDrag() }
    val visible = ids - hidden
    Column(
        Modifier.then(drag.edge(scroll)).verticalScroll(scroll).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(title, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        Text(hint, fontSize = 13.sp, color = dim, modifier = Modifier.padding(bottom = 8.dp))
        if (ids.isEmpty() && removed.isEmpty()) {
            Block {
                Text(
                    tr(
                        "Sobald ein verbundenes Gerät Quellen meldet, erscheinen sie hier.",
                        "Sources appear here when reported by a connected device.",
                    ),
                    color = dim,
                )
            }
        }
        val groups = listOf(visible, ids.filter { it in hidden }, removed)
        for ((section, group) in groups.withIndex()) {
            if (group.isEmpty()) continue
            val shown = section == 0
            val excluded = section == 2
            val caption = when {
                excluded -> tr("Entfernt", "Removed")
                shown -> tr("Sichtbar", "Visible")
                else -> tr("Ausgeblendet", "Hidden")
            }
            Text(caption, color = blue, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 5.dp))
            group.forEachIndexed { index, id ->
                key(id) {
                    val name = label(id)
                    val moveRow = if (shown) drag.item(id, scroll, false, order = visible) else Modifier
                    Row(
                        Modifier.fillMaxWidth().then(moveRow).background(
                            if (drag.held ==
                                id
                            ) {
                                tint
                            } else {
                                paper
                            },
                            RoundedCornerShape(17.dp),
                        )
                            .padding(vertical = 5.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (shown) {
                            Box(
                                Modifier.size(48.dp).testTag("reorder-$id").then(
                                    drag.handle(id, scroll, true, {
                                    }) { move(id, it) },
                                )
                                    .semantics {
                                        contentDescription = name
                                        customActions = listOfNotNull(
                                            visible.getOrNull(index - 1)?.let { target ->
                                                CustomAccessibilityAction(tr("Nach oben", "Move up")) {
                                                    move(id, target)
                                                    true
                                                }
                                            },
                                            visible.getOrNull(index + 1)?.let { target ->
                                                CustomAccessibilityAction(tr("Nach unten", "Move down")) {
                                                    move(id, target)
                                                    true
                                                }
                                            },
                                        )
                                    },
                                contentAlignment = Alignment.Center,
                            ) { Glyph("grip", dim, 23) }
                        }
                        if (icon != null) Glyph(icon(id), blue, 19)
                        Text(
                            name,
                            Modifier.weight(1f).padding(horizontal = 8.dp),
                            color = if (shown) ink else dim,
                            fontSize = 15.sp,
                        )
                        if (excluded) {
                            EditorAction("reset", tr("Wiederherstellen", "Restore"), name) { restore?.invoke(id) }
                        } else {
                            if (editName != null) EditorAction("edit", tr("Bearbeiten", "Edit"), name) { editName(id) }
                            EditorAction(
                                if (shown) "eye" else "hidden",
                                if (shown) tr("Ausblenden", "Hide") else tr("Einblenden", "Show"),
                                name,
                            ) {
                                toggle(id)
                            }
                            if (!shown &&
                                delete != null
                            ) {
                                EditorAction("trash", tr("Entfernen", "Remove"), name) { delete(id) }
                            }
                        }
                    }
                }
            }
        }
        if (reset != null) {
            TextButton(onClick = reset) { Text(tr("Standard wiederherstellen", "Restore defaults")) }
        }
    }
}

@Composable
private fun EditorAction(icon: String, action: String, name: String, click: () -> Unit) {
    IconButton(onClick = click, modifier = Modifier.semantics { contentDescription = "$action · $name" }) {
        Glyph(icon, if (icon == "eye") blue else dim, 21)
    }
}
