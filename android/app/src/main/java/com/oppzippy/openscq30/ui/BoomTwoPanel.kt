package com.oppzippy.openscq30.ui

import android.app.TimePickerDialog
import android.text.format.DateFormat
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
import java.time.ZonedDateTime
import java.util.Date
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
    var alarm by remember(address) { mutableStateOf<Long?>(null) }
    var change by remember(address) { mutableStateOf<Pair<Long, Long>?>(null) }
    var warning by remember(address) { mutableStateOf<String?>(null) }
    var picking by remember(address, live) { mutableStateOf(false) }
    LaunchedEffect(address, live, refresh) {
        busy = true
        val power = powerRequest
        val eq = eqRequest
        powerRequest = null
        eqRequest = null
        val edit = change
        change = null
        warning = null
        if (edit != null && live) {
            alarm = speaker.alarm(edit.second, edit.first)
            if (alarm == null) {
                warning = tr(
                    "Änderung nicht bestätigt. Wecker vor dem nächsten Versuch prüfen. Tägliche Wecker in der UE-App ändern.",
                    "Change unconfirmed. Check the alarm before retrying. Edit daily alarms in the UE app.",
                )
                alarm = speaker.alarm()
            }
            busy = false
            return@LaunchedEffect
        }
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
        alarm = if (preset != null) speaker.alarm() else null
        busy = false
    }
    LaunchedEffect(address, alarm, live) {
        val at = alarm ?: return@LaunchedEffect
        if (at > 0 && live) {
            delay((at - System.currentTimeMillis()).coerceAtLeast(0) + 1000)
            if (!busy) refresh++
        }
    }
    val current = alarm
    if (picking && current != null) {
        androidx.compose.runtime.DisposableEffect(address, current) {
            val now = ZonedDateTime.now()
            val initial = if (current == 0L) {
                now.withHour(7).withMinute(0)
            } else {
                java.time.Instant.ofEpochMilli(current).atZone(now.zone)
            }
            val dialog = TimePickerDialog(
                context,
                { _, hour, minute ->
                    val moment = ZonedDateTime.now()
                    val at = runCatching { BoomAlarm.next(moment, hour, minute) }.getOrNull()
                    if (at == null || at - System.currentTimeMillis() !in 65000L..BoomAlarm.DAY) {
                        warning =
                            tr(
                                "Bitte eine Zeit in 2 Minuten bis 24 Stunden wählen.",
                                "Choose a time 2 minutes to 24 hours ahead.",
                            )
                    } else if (!busy) {
                        change = current to at
                        refresh++
                    }
                },
                initial.hour,
                initial.minute,
                DateFormat.is24HourFormat(context),
            )
            dialog.setOnDismissListener { picking = false }
            dialog.show()
            onDispose {
                dialog.setOnDismissListener(null)
                dialog.dismiss()
            }
        }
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

    if (live && (current != null || warning != null || preset != null)) {
        Block {
            Text(tr("Wecker", "Alarm"), fontWeight = FontWeight.Bold)
            if (current != null) {
                val active = current > 0L
                val date = Date(current)
                Text(
                    if (active) {
                        DateFormat.getDateFormat(context).format(date) + " · " +
                            DateFormat.getTimeFormat(context).format(date)
                    } else {
                        tr("Aus", "Off")
                    },
                    color = if (active) mint else dim,
                )
                Text(
                    tr(
                        "Einmaliger Wecker direkt auf der Box. Der Weckton kann laut sein.",
                        "One-time alarm on the speaker. The alarm may be loud.",
                    ),
                    color = dim,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(enabled = !busy, onClick = { picking = true }) {
                        Text(if (active) tr("Ändern", "Edit") else tr("Wecker stellen", "Set alarm"))
                    }
                    if (active) {
                        TextButton(enabled = !busy, onClick = {
                            change = current to 0L
                            refresh++
                        }) { Text(tr("Deaktivieren", "Disable")) }
                    }
                }
            } else if (!busy && warning == null) {
                Text(tr("Wecker nicht verfügbar.", "Alarm unavailable."), color = dim)
            }
            warning?.let { Text(it, color = androidx.compose.material3.MaterialTheme.colorScheme.error) }
        }
    }
}
