package com.oppzippy.openscq30.ui.devicesettings.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.mapSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.oppzippy.openscq30.lib.bindings.translateSettingId
import com.oppzippy.openscq30.lib.wrapper.QuickPreset
import com.oppzippy.openscq30.lib.wrapper.Setting
import com.oppzippy.openscq30.lib.wrapper.Value
import com.oppzippy.openscq30.ui.Bands
import com.oppzippy.openscq30.ui.Block
import com.oppzippy.openscq30.ui.asPreset
import com.oppzippy.openscq30.ui.choice
import com.oppzippy.openscq30.ui.dim
import com.oppzippy.openscq30.ui.editablePresets
import com.oppzippy.openscq30.ui.fieldAvailable
import com.oppzippy.openscq30.ui.noiseChoices
import com.oppzippy.openscq30.ui.noiseLabel
import com.oppzippy.openscq30.ui.options
import com.oppzippy.openscq30.ui.presetValues
import com.oppzippy.openscq30.ui.selection
import com.oppzippy.openscq30.ui.soundFields
import com.oppzippy.openscq30.ui.tr
import kotlinx.coroutines.launch

private data class Choice(val id: String, val label: String, val value: Value)
private val unchanged get() = tr("Keine Änderung", "No change")

private fun title(id: String) = when (id) {
    "ambientSoundMode" -> tr("Hörmodus", "Listening mode")
    "windNoiseSuppression" -> tr("Windgeräuschdämpfung", "Wind noise reduction")
    "voicePrompt", "touchTone" -> com.oppzippy.openscq30.ui.toneName(id)
    "surroundSound" -> tr("3D-Sound", "3D sound")
    in soundFields -> tr("Klang", "Sound")
    else -> translateSettingId(id)
}

private fun choices(id: String, setting: Setting): List<Choice> {
    if (setting is Setting.ToggleSetting) {
        return listOf(
            Choice(id, tr("Ein", "On"), Value.BoolValue(true)),
            Choice(id, tr("Aus", "Off"), Value.BoolValue(false)),
        )
    }
    if (setting is Setting.EqualizerSetting) {
        return listOf(
            Choice(id, tr("Eigene EQ-Kurve", "Custom EQ curve"), setting.toValue()),
        )
    }
    if (setting is Setting.I32RangeSetting) {
        val range = setting.setting
        return (range.start..range.end step range.step).take(100).map {
            Choice(id, it.toString(), Value.I32Value(it))
        }
    }
    val select = setting.options() ?: return emptyList()
    return select.options.mapIndexedNotNull { index, option ->
        if (id == "boomPreset" && option == "Custom") return@mapIndexedNotNull null
        val label = when {
            id == "ambientSoundMode" && option in noiseChoices -> noiseLabel(option)
            id == "boomPreset" && option == "Signature" -> "Neutral"
            else -> select.localizedOptions.getOrNull(index) ?: option
        }
        Choice(
            id,
            label,
            if (setting is Setting.SelectSetting) {
                Value.StringValue(option)
            } else {
                Value.OptionalStringValue(option)
            },
        )
    }
}

private fun summary(id: String, value: Value, setting: Setting): String {
    if (value is Value.I16VecValue) {
        return tr("Eigene EQ-Kurve", "Custom EQ curve") +
            " · ${value.value.size} " + tr("Bänder", "bands")
    }
    return choices(id, setting).find { it.value == value }?.label ?: value.choice().orEmpty()
}

@Composable
private fun ValuePicker(title: String, label: String, options: List<Choice>, select: (Choice?) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Text(title, fontWeight = FontWeight.SemiBold)
    OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth()) { Text(label) }
    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(title) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    (listOf(null) + options).forEach { option ->
                        val text = option?.label ?: unchanged
                        TextButton(onClick = {
                            select(option)
                            open = false
                        }, modifier = Modifier.fillMaxWidth()) {
                            Text(text, fontWeight = if (text == label) FontWeight.Bold else FontWeight.Normal)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { open = false }) { Text(tr("Abbrechen", "Cancel")) }
            },
        )
    }
}

private val draftSaver = mapSaver<Map<String, Value>>(save = { it }, restore = { map ->
    map.mapValues { it.value as Value }
})

@Composable
fun EditQuickPresetPage(
    settings: Map<String, Setting>,
    quickPreset: QuickPreset,
    onSave: suspend (QuickPreset) -> Boolean,
    close: () -> Unit,
    applyDraft: (List<Pair<String, Value>>) -> Unit = {},
) {
    if (settings.isEmpty()) return
    val available = settings.editablePresets()
    val original = quickPreset.selection()
    var draft by rememberSaveable(quickPreset.name, original, stateSaver = draftSaver) {
        mutableStateOf(available.presetValues(original))
    }
    var undo by remember(quickPreset.name, original) { mutableStateOf<Map<String, Value>?>(null) }
    var saveFailed by remember(quickPreset.name) { mutableStateOf(false) }
    var feedback by remember(quickPreset.name) { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val valid = available.presetValues(draft)

    val initial = remember(quickPreset.name, original) { available.presetValues(original) }
    val ready = valid.isNotEmpty() && valid == draft && !saving
    var exit by remember { mutableStateOf<(() -> Unit)?>(null) }
    fun save(done: () -> Unit) {
        if (!ready) return
        exit = null
        saving = true
        saveFailed = false
        val preset = valid.asPreset(quickPreset.name)
        scope.launch {
            try {
                if (onSave(preset)) done() else saveFailed = true
            } finally {
                saving = false
            }
        }
    }
    val guard = com.oppzippy.openscq30.ui.LocalExitGuard.current
    val dirty = draft != initial
    androidx.activity.compose.BackHandler(dirty || saving) { if (!saving) exit = close }
    DisposableEffect(guard, dirty, saving) {
        guard?.intercept = if (dirty || saving) ({ leave -> if (!saving) exit = leave }) else null
        onDispose { guard?.intercept = null }
    }
    exit?.let { leave ->
        AlertDialog(
            onDismissRequest = { exit = null },
            title = { Text(tr("Änderungen speichern?", "Save changes?")) },
            text = { Text(tr("Ungespeicherte Änderungen gehen verloren.", "Unsaved changes will be lost.")) },
            confirmButton = {
                Button(enabled = ready, onClick = { save(leave) }) { Text(tr("Speichern", "Save")) }
            },
            dismissButton = {
                TextButton(onClick = {
                    exit = null
                    leave()
                }) { Text(tr("Verwerfen", "Discard")) }
                TextButton(onClick = { exit = null }) { Text(tr("Weiter bearbeiten", "Keep editing")) }
            },
        )
    }

    fun replace(next: Map<String, Value>, message: String?) {
        undo = draft
        saveFailed = false
        draft = next
        feedback = message
    }

    fun edit(next: Map<String, Value>) {
        // Undo is for the preceding bulk replacement only. Do not lose later manual edits.
        undo = null
        feedback = null
        saveFailed = false
        draft = next
    }

    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            tr(
                "Nur ausgewählte Werte werden beim Anwenden geändert.",
                "Only selected values change when you apply this preset.",
            ),
        )
        Button(onClick = {
            val current = available.presetValues(available.mapValues { it.value.toValue() })
            val count = current.size
            val skipped = available.size - count
            replace(current, tr("$count übernommen · $skipped ausgelassen", "$count loaded · $skipped skipped"))
        }) { Text(tr("Aktuelle Werte übernehmen", "Load current values")) }
        TextButton(onClick = { replace(emptyMap(), null) }) { Text(tr("Auswahl zurücksetzen", "Clear selection")) }
        if (original != available.presetValues(original)) {
            Text(
                tr(
                    "Nicht unterstützte oder widersprüchliche Altwerte wurden ausgelassen.",
                    "Unsupported or conflicting legacy values were omitted.",
                ),
            )
        }
        feedback?.let { Text(it) }
        undo?.let { previous ->
            TextButton(onClick = {
                edit(previous)
            }) { Text(tr("Rückgängig", "Undo")) }
        }
        val sound = available.keys.filter { it in soundFields }
        for ((id, setting) in available) {
            if (!fieldAvailable(id, valid)) continue
            if (id in sound && id != sound.first()) continue
            val ids = if (id in sound) sound else listOf(id)
            val chosen = ids.firstOrNull { it in valid }
            val label = if (chosen == null) {
                unchanged
            } else {
                summary(
                    chosen,
                    valid.getValue(chosen),
                    available.getValue(chosen),
                )
            }
            Block {
                ValuePicker(
                    title(id),
                    label,
                    ids.sortedBy {
                        it != "volumeAdjustments"
                    }.flatMap { choices(it, available.getValue(it)) },
                ) { selection ->
                    val next = (valid - ids.toSet()).toMutableMap()
                    if (selection != null) {
                        next[selection.id] = if (selection.id == "volumeAdjustments" && chosen == selection.id) {
                            valid.getValue(selection.id)
                        } else {
                            selection.value
                        }
                    }
                    edit(available.presetValues(next))
                }
                val curve = valid["volumeAdjustments"] as? Value.I16VecValue
                val eq = available["volumeAdjustments"] as? Setting.EqualizerSetting
                if (id in sound && curve != null && eq != null) {
                    Bands(eq.copy(value = curve.value)) { gains ->
                        edit(valid + ("volumeAdjustments" to Value.I16VecValue(gains)))
                    }
                }
            }
        }
        Block {
            Text(tr("Vorschau", "Preview"), fontWeight = FontWeight.Bold)
            if (valid.isEmpty()) Text(unchanged, color = dim)
            valid.forEach { (id, value) ->
                Text(title(id) + " · " + summary(id, value, available.getValue(id)))
            }
            if (valid != draft) {
                Text(
                    tr(
                        "Gerätewerte geändert. Auswahl erneut prüfen.",
                        "Device settings changed. Review your selection.",
                    ),
                )
            }
            androidx.compose.foundation.layout.FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(enabled = !saving, onClick = close) { Text(tr("Abbrechen", "Cancel")) }
                androidx.compose.material3.OutlinedButton(enabled = ready, onClick = {
                    applyDraft(valid.toList())
                    feedback = tr("An Gerät gesendet · Profil unverändert", "Sent to device · Preset unchanged")
                }) { Text(tr("Anwenden", "Apply")) }
                Button(enabled = ready, onClick = { save(close) }) { Text(tr("Profil speichern", "Save preset")) }
            }
            if (saveFailed) Text(tr("Speichern fehlgeschlagen", "Could not save"))
        }
    }
}
