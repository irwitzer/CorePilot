package com.oppzippy.openscq30.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

@Composable
internal fun BoomTwoPanel(address: String, live: Boolean) {
    val context = LocalContext.current
    val speaker = remember(address) { BoomTwo(context, address) }
    var reading by remember(address) { mutableStateOf<BoomReading?>(null) }
    var preset by remember(address) { mutableStateOf<Int?>(null) }
    var busy by remember(address) { mutableStateOf(true) }
    var refresh by remember(address) { mutableStateOf(0) }
    var powerRequest by remember(address) { mutableStateOf<Boolean?>(null) }
    var eqRequest by remember(address) { mutableStateOf<Int?>(null) }
    LaunchedEffect(address, live, refresh) {
        busy = true
        val power = powerRequest
        val eq = eqRequest
        powerRequest = null
        eqRequest = null
        if (eq == null) {
            if (power != null) reading = null
            reading = speaker.power(power)
            if (reading == null || (power != null && reading?.awake != power)) {
                // The speaker drops GATT while its audio profiles switch. Retry reads only.
                delay(2400)
                reading = speaker.power()
            }
        }
        preset = if (live && reading?.awake != false) speaker.preset(eq) else null
        busy = false
    }
    Block {
        val state = reading
        Text(tr("Lautsprecher", "Speaker"), fontWeight = FontWeight.Bold)
        if (state != null) {
            Text(
                listOfNotNull(
                    when (state.awake) {
                        true -> tr("Eingeschaltet", "On")
                        false -> "Standby"
                    },
                    state.battery?.let { "$it %" },
                    state.firmware?.let { "Firmware $it" },
                ).joinToString(" · "),
                color = dim,
            )
        }
        if (busy) {
            Text(tr("Status wird geprüft …", "Checking status …"), color = mint)
        } else if (state == null) {
            Text(
                tr(
                    "Fernstart nicht erreichbar. Box einschalten und Bluetooth-Bereitschaft prüfen.",
                    "Remote power unavailable. Turn on the speaker and check Bluetooth standby.",
                ),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (state != null) {
                Button(enabled = !busy, onClick = {
                    powerRequest = !state.awake
                    refresh++
                }) {
                    Text(if (state.awake) tr("Ausschalten", "Power off") else tr("Einschalten", "Power on"))
                }
            }
            TextButton(enabled = !busy, onClick = { refresh++ }) { Text(tr("Aktualisieren", "Refresh")) }
        }
        if (live && state?.awake != false) {
            if (preset != null) {
                Text(tr("Klangprofil", "Sound profile"), fontWeight = FontWeight.Bold)
                val names =
                    listOf(
                        "Signature",
                        tr("Podcast / Gesang", "Podcast / Vocals"),
                        tr("Intim", "Intimate"),
                        tr("Bassverstärkung", "Bass boost"),
                    )
                for (start in listOf(0, 2)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (index in start..start + 1) {
                            FilterChip(selected = index == preset, enabled = !busy, onClick = {
                                eqRequest = index
                                refresh++
                            }, label = { Text(names[index]) }, modifier = Modifier.weight(1f))
                        }
                    }
                }
            } else if (!busy) {
                Text(
                    tr(
                        "Klangprofil nicht bestätigt. Andere Steuer-App schließen und aktualisieren.",
                        "Sound profile unconfirmed. Close other control apps and refresh.",
                    ),
                    color = dim,
                )
            }
        }
    }
}
