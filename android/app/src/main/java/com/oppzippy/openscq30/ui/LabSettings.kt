package com.oppzippy.openscq30.ui

import android.content.SharedPreferences
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

internal const val LAB = "lab"
internal const val LAB_PEERS = "lab-multipoint"
internal const val LAB_CODEC = "lab-codec"
internal const val LAB_LEARN = "lab-learning"
internal const val LAB_PRESETS = "lab-presets"
internal val labFlags = setOf(LAB, LAB_PEERS, LAB_CODEC, LAB_LEARN, LAB_PRESETS)

internal fun SharedPreferences.experiment(key: String) = getBoolean(LAB, false) && getBoolean(key, false)

@Composable
internal fun LabSettings() {
    val prefs = pilotPreferences()
    var open by remember { mutableStateOf(false) }
    var enabled by remember { mutableStateOf(prefs.getBoolean(LAB, false)) }
    Block {
        ActionRow("tune", "OwlSwitch Lab", if (enabled) tr("Ein", "On") else tr("Aus", "Off")) { open = true }
    }
    if (!open) return
    AlertDialog(
        onDismissRequest = { open = false },
        title = { Text("OwlSwitch Lab") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                PilotToggle(tr("Experimentelle Funktionen", "Experimental features"), enabled) {
                    enabled = it
                    prefs.edit().putBoolean(LAB, it).apply()
                }
                if (enabled) {
                    listOf(
                        LAB_PEERS to "Multipoint Beta",
                        LAB_CODEC to tr("A2DP-Codec wechseln", "Change A2DP codec"),
                        LAB_PRESETS to tr("Schnellprofile", "Quick presets"),
                        LAB_LEARN to tr("Gerät untersuchen", "Investigate device"),
                    ).forEach { (key, title) ->
                        var checked by remember(key) { mutableStateOf(prefs.getBoolean(key, false)) }
                        PilotToggle(title, checked) {
                            checked = it
                            prefs.edit().putBoolean(key, it).apply()
                        }
                    }
                    Text(
                        tr(
                            "Codec-Wechsel unter Steuerung und Akku & Details. Analyse in der Geräteinfo unbekannter Geräte.",
                            "Change codecs under Controls or Battery & details. Inspect unknown devices in Device info.",
                        ),
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = { open = false }) { Text(tr("Fertig", "Done")) } },
    )
}
