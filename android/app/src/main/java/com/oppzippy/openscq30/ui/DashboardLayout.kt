package com.oppzippy.openscq30.ui

import android.content.SharedPreferences
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.oppzippy.openscq30.lib.wrapper.Setting
import kotlin.math.abs

internal enum class CardId(val de: String, val en: String) {
    PEERS("Multipoint", "Multipoint"),
    NOISE("Geräuschsteuerung", "Noise control"),
    BASS("BassUp", "BassUp"),
    EXPERIMENT("Multipoint · Beta", "Multipoint · Beta"),
    TIMER("Automatisch ausschalten", "Power off timer"),
    PRESETS("Schnellprofile", "Quick presets"),
    BUTTONS("Tastenbelegung", "Button controls"),
    PROMPT("Gerätetöne", "Device sounds"),
    ;

    val title get() = tr(de, en)
}

internal data class DashboardLayout(val order: List<CardId>, val hidden: Set<CardId>) {
    fun visible(available: Set<CardId>) = order.filter { it in available && it !in hidden }

    fun toggle(id: CardId) = copy(hidden = if (id in hidden) hidden - id else hidden + id)

    // Exchange only visible editor slots. Turning Lab off must never erase the beta card's position.
    fun move(id: CardId, direction: Int, available: Set<CardId>): DashboardLayout {
        val editable = order.filter { it in available }
        val index = editable.indexOf(id)
        if (index < 0) return this
        val other = editable.getOrNull(index + direction) ?: return this
        return copy(
            order = order.map {
                when (it) {
                    id -> other
                    other -> id
                    else -> it
                }
            },
        )
    }

    fun save(prefs: SharedPreferences, address: String) {
        prefs.edit()
            .putString("cards-$address", order.joinToString(",") { it.name })
            .putStringSet("hidden-cards-$address", hidden.map { it.name }.toSet())
            .apply()
    }

    companion object {
        fun parse(order: String?, hidden: Set<String>): DashboardLayout {
            val ids = CardId.entries.associateBy { it.name }
            return DashboardLayout(
                (order.orEmpty().split(",").mapNotNull(ids::get) + CardId.entries).distinct(),
                hidden.mapNotNull(ids::get).toSet(),
            )
        }

        fun read(prefs: SharedPreferences, address: String) = parse(
            prefs.getString("cards-$address", null),
            prefs.getStringSet("hidden-cards-$address", emptySet()).orEmpty(),
        )
    }
}

@Composable
internal fun DeviceSettingsManager.cards(categories: List<String>): Set<CardId> {
    val misc = group("miscellaneous", categories)
    val sound = group("equalizer", categories)
    val beta = pilotPreferences().experiment(LAB_PEERS)
    return buildSet {
        if ("dualConnections" in categories) add(CardId.PEERS)
        if ("soundModes" in categories) add(CardId.NOISE)
        if (sound["bassUp"] is Setting.ToggleSetting ||
            (model == "SoundcoreA3118" && sound.isNotEmpty())
        ) {
            add(CardId.BASS)
        }
        if (isSpeakerWithPlayback(model, misc) && beta) add(CardId.EXPERIMENT)
        if (misc["autoPowerOff"] is Setting.SelectSetting) add(CardId.TIMER)
        add(CardId.PRESETS)
        if ("buttonConfiguration" in categories) add(CardId.BUTTONS)
        if (misc["voicePrompt"] is Setting.ToggleSetting ||
            misc["touchTone"] is Setting.ToggleSetting
        ) {
            add(CardId.PROMPT)
        }
    }
}

private fun isSpeakerWithPlayback(model: String, misc: Map<String, Setting>) =
    model.isPilotSpeaker() && misc["boomPlayback"] is Setting.ToggleSetting

@Composable
internal fun DashboardEditor(manager: DeviceSettingsManager, categories: List<String>) {
    val prefs = pilotPreferences()
    val address = manager.address
    var open by remember(address) { mutableStateOf(false) }
    val title = tr("Übersicht anpassen", "Customize overview")
    Block { ActionRow("tune", title) { open = true } }
    if (!open) return
    val available = manager.cards(categories)
    var layout by remember(address) { mutableStateOf(DashboardLayout.read(prefs, address)) }
    val rows = layout.order.filter { it in available }
    AlertDialog(
        onDismissRequest = { open = false },
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(tr("Gedrückt halten und ziehen oder die Pfeile nutzen.", "Hold and drag or use the arrows."))
                rows.forEachIndexed { index, id ->
                    key(id) {
                        var dragged by remember { mutableStateOf(false) }
                        var offset by remember { mutableFloatStateOf(0f) }
                        val shown = id !in layout.hidden
                        fun move(delta: Int) {
                            layout = layout.move(id, delta, available)
                        }
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 60.dp).zIndex(if (dragged) 1f else 0f)
                                .graphicsLayer { translationY = offset }
                                .background(if (dragged) tint else Color.Transparent)
                                .pointerInput(id, available) {
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = { dragged = true },
                                        onDragCancel = {
                                            dragged = false
                                            offset = 0f
                                        },
                                        onDragEnd = {
                                            dragged = false
                                            offset = 0f
                                        },
                                    ) { change, amount ->
                                        change.consume()
                                        offset += amount.y
                                        val step = size.height.toFloat().coerceAtLeast(1f)
                                        if (abs(offset) >= step / 2) {
                                            val delta = if (offset > 0) 1 else -1
                                            val before = layout
                                            move(delta)
                                            offset = if (before == layout) 0f else offset - step * delta
                                        }
                                    }
                                },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(id.title, Modifier.weight(1f), fontSize = 14.sp, color = if (shown) ink else dim)
                            val up = tr("Nach oben", "Move up")
                            val down = tr("Nach unten", "Move down")
                            val toggle = if (shown) tr("Ausblenden", "Hide") else tr("Einblenden", "Show")
                            IconButton(
                                { move(-1) },
                                Modifier.semantics {
                                    contentDescription = "$up · ${id.title}"
                                },
                                enabled = index > 0,
                            ) { Glyph("up", if (index > 0) blue else dim.copy(.3f)) }
                            IconButton(
                                { move(1) },
                                Modifier.semantics {
                                    contentDescription = "$down · ${id.title}"
                                },
                                enabled = index < rows.lastIndex,
                            ) {
                                Glyph("down", if (index < rows.lastIndex) blue else dim.copy(.3f))
                            }
                            IconButton(
                                { layout = layout.toggle(id) },
                                Modifier.semantics {
                                    contentDescription = "$toggle · ${id.title}"
                                },
                            ) { Glyph(if (shown) "eye" else "hidden", if (shown) blue else dim) }
                        }
                    }
                }
            }
        },
        dismissButton = {
            TextButton({ layout = DashboardLayout.parse(null, emptySet()) }) {
                Text(tr("Standard", "Defaults"))
            }
        },
        confirmButton = {
            TextButton({
                layout.save(prefs, address)
                open = false
            }) { Text(tr("Speichern", "Save")) }
        },
    )
}
