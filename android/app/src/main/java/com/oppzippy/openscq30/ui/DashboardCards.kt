package com.oppzippy.openscq30.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oppzippy.openscq30.lib.wrapper.Setting
import com.oppzippy.openscq30.lib.wrapper.toValue

@Composable
internal fun PowerOffCard(manager: DeviceSettingsManager, categories: List<String>, demo: Boolean, open: () -> Unit) {
    val timer = manager.group("miscellaneous", categories)["autoPowerOff"] as? Setting.SelectSetting
    if (timer != null && timer.setting.options.isNotEmpty()) {
        Block(Modifier.padding(horizontal = 15.dp)) {
            Heading(tr("Automatisch ausschalten", "Power off timer")) { open() }
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val columns = if (maxWidth >= 450.dp) {
                    5
                } else if (timer.setting.options.size == 4) {
                    2
                } else {
                    3
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    timer.setting.options.indices.chunked(columns).forEach { group ->
                        Strip(
                            group.map {
                                timerLabel(timer.setting.localizedOptions[it])
                            },
                            group.indexOf(timer.setting.options.indexOf(timer.value)),
                        ) {
                            manager.setSettingValues(
                                listOf("autoPowerOff" to timer.setting.options[group[it]].toValue()),
                            )
                        }
                    }
                }
            }
            if (!demo && manager.model == "SoundcoreA3118") {
                ConfirmSpeakerOff { manager.setSettingValues(listOf("powerOff" to true.toValue())) }
            }
        }
    }
}

internal fun timerLabel(raw: String): String {
    if (raw == "Off" || raw.equals("Disabled", true)) return tr("Aus", "Off")
    val digits = raw.filter { it.isDigit() }
    return if (digits.isNotEmpty() && raw.contains("min", ignoreCase = true)) {
        "$digits " + tr("Min.", "min")
    } else {
        raw
    }
}

@Composable
internal fun QuickProfiles(manager: DeviceSettingsManager, demo: Boolean, edit: () -> Unit) {
    val profiles by manager.quickPresetsFlow.collectAsState()
    val settings = if (profiles.isEmpty()) {
        emptyMap()
    } else {
        manager.allSettingsFlow.collectSettings().value.toMap()
    }
    val order = profileOrder(manager.address, profiles.map { it.name })
    val scroll = rememberScrollState()
    val drag = remember(manager.address) { PeerDrag() }
    Block(Modifier.padding(horizontal = 15.dp)) {
        Heading(tr("Schnellprofile", "Quick presets"), go = edit)
        Row(
            Modifier.then(drag.edge(scroll, true)).horizontalScroll(scroll),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val visible = order.visible
            visible.forEach { name ->
                val preset = profiles.first { it.name == name }
                val ready = canActivate(preset, settings)
                androidx.compose.runtime.key(name) {
                    androidx.compose.foundation.layout.Box(
                        Modifier.then(drag.item(name, scroll, true, ghost = false, order = visible))
                            .then(drag.handle(name, scroll, false, {}) { order.place(name, it, visible) }),
                    ) {
                        Chip(name, if (ready) "play" else "edit") {
                            if (ready) manager.activateQuickPreset(name) else edit()
                        }
                    }
                }
            }
            if (profiles.isEmpty() && demo && manager.model == "SoundcoreA3968") {
                listOf(tr("Fokus", "Focus"), "Sport", tr("Abends", "Evening")).forEachIndexed { i, name ->
                    Chip(name, listOf("focus", "run", "moon")[i]) { manager.demoPreset(i) }
                }
            }
            Chip(
                if (profiles.isEmpty() && !demo) tr("Profil erstellen", "Create preset") else "",
                "plus",
                edit,
            )
        }
    }
}

@Composable
private fun Chip(name: String, icon: String, action: () -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(17.dp)).background(tint).clickable(onClick = action).padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Glyph(icon, blue, 20)
        if (name.isNotEmpty()) Text(name, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
    }
}

private fun DeviceSettingsManager.demoPreset(index: Int) {
    setSettingValues(
        listOf(
            "ambientSoundMode" to listOf("NoiseCanceling", "Transparency", "Normal")[index].toValue(),
            "presetEqualizerProfile" to listOf("SoundcoreSignature", "BassBooster", "Classical")[index].toValue(),
        ),
    )
}
