package com.oppzippy.openscq30.ui.settings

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
import com.oppzippy.openscq30.features.soundcoredevice.service.CONTROL_TIMEOUT
import com.oppzippy.openscq30.ui.ActionRow
import com.oppzippy.openscq30.ui.Block
import com.oppzippy.openscq30.ui.dim
import com.oppzippy.openscq30.ui.pilotPreferences
import com.oppzippy.openscq30.ui.tr

@Composable
internal fun ControlReleaseSetting() {
    val prefs = pilotPreferences()
    val title = tr("Steuerung automatisch freigeben", "Release controls automatically")
    val options = linkedMapOf(
        0 to tr("Nie", "Never"),
        -1 to tr("Beim Verlassen der App", "On leaving the app"),
        2 to "2 min",
        5 to "5 min",
        15 to "15 min",
        30 to "30 min",
        60 to "1 h",
    )
    var selected by remember { mutableStateOf(prefs.getInt(CONTROL_TIMEOUT, 0)) }
    var open by remember { mutableStateOf(false) }
    Block {
        ActionRow("control", title, options[selected].orEmpty()) { open = true }
        Text(
            tr(
                "Gilt auf diesem Telefon oder Tablet für jedes Gerät einzeln. Bluetooth und Musik bleiben verbunden.",
                "Applies to each device separately on this phone or tablet. Bluetooth and music stay connected.",
            ),
            color = dim,
        )
    }
    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(title) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    options.forEach { (value, label) ->
                        ActionRow("control", label, if (value == selected) "✓" else "") {
                            prefs.edit().putInt(CONTROL_TIMEOUT, value).apply()
                            selected = value
                            open = false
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
