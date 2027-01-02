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
    SPEAKER("Lautsprecher", "Speaker"),
    SOUND_PROFILE("Klangprofil", "Sound profile"),
    ALARM("Wecker", "Alarm"),
    ;

    val title get() = tr(de, en)
}

internal data class DashboardLayout(val order: List<CardId>, val hidden: Set<CardId>) {
    fun visible(available: Set<CardId>) = order.filter { it in available && it !in hidden }

    fun reorder(id: CardId, target: CardId, available: Set<CardId>): DashboardLayout {
        val ids = order.map { it.name }
        val visible = visible(available).map { it.name }
        return copy(order = reorderSubset(ids, visible, id.name, target.name).map(CardId::valueOf))
    }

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
        if (pilotPreferences().experiment(LAB_PRESETS)) add(CardId.PRESETS)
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

internal val boomCards = setOf(CardId.SPEAKER, CardId.SOUND_PROFILE, CardId.ALARM)

internal fun basicCards(name: String): Set<CardId> = if (isBoomTwo(name)) boomCards else emptySet()
