package com.oppzippy.openscq30.ui.deviceselection

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.oppzippy.openscq30.ui.tr
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.isActive

private fun ScanPhase.label() = when (this) {
    ScanPhase.IDLE -> tr("Noch nicht geprüft", "Not checked yet")
    ScanPhase.CACHED -> tr("Gespeicherte Dienste", "Cached services")
    ScanPhase.SDP -> tr("Bluetooth-Dienste abfragen …", "Querying Bluetooth services …")
    ScanPhase.GATT -> tr("LE-Dienste suchen …", "Discovering LE services …")
    ScanPhase.READING -> tr("Gerätewerte lesen …", "Reading device information …")
    ScanPhase.DONE -> tr("Prüfung abgeschlossen", "Check complete")
    ScanPhase.PARTIAL -> tr("Teilergebnis · Antwort unvollständig", "Partial result · incomplete response")
    ScanPhase.TIMEOUT -> tr("Zeitlimit erreicht", "Time limit reached")
    ScanPhase.CANCELLED -> tr("Prüfung abgebrochen", "Check cancelled")
    ScanPhase.NO_ACCESS -> tr("Bluetooth-Zugriff oder Kopplung fehlt", "Bluetooth access or pairing missing")
    ScanPhase.OFFLINE -> tr("Kein aktiver Audiolink", "No active audio link")
}

@Composable
internal fun CapabilityPanel(
    address: String,
    live: Boolean,
    label: String = "",
    inspect: suspend (Context, String, Boolean, (CapabilityReport) -> Unit) -> CapabilityReport = ::inspectAudio,
) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val cache = remember(address) { AudioCache(context, address) }
    var report by remember(address) { mutableStateOf(cache.load()) }
    var requested by remember(address) { mutableStateOf(cache.scheduled()) }
    var details by remember(address) { mutableStateOf(false) }
    val running = requested && live
    // A previous connection cannot supply live identity, even after a quick reconnect.
    LaunchedEffect(address, live) {
        if (!live && report.phase !in listOf(ScanPhase.IDLE, ScanPhase.CACHED)) report = cache.load()
    }

    // One effect owns both pending and active checks. A second effect changing
    // its own key during initial composition can cancel the first SDP request.
    if (requested) {
        LaunchedEffect(address, live, owner) {
            if (!live) {
                if (report.all.isEmpty()) {
                    report = inspect(context, address, false) {}.copy(timestamp = 0)
                }
                return@LaunchedEffect
            }
            owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                if (!requested) return@repeatOnLifecycle
                val previous = cache.load()
                cache.consume()
                try {
                    val result = inspect(context, address, true) {
                        if (isActive && requested) report = it
                    }
                    if (isActive && requested) {
                        cache.save(result)
                        report = if (result.all.isEmpty() && previous.all.isNotEmpty()) {
                            previous.copy(phase = result.phase)
                        } else {
                            result
                        }
                    }
                } catch (cancelled: kotlinx.coroutines.CancellationException) {
                    if (requested) report = report.copy(phase = ScanPhase.CANCELLED)
                    throw cancelled
                } finally {
                    requested = false
                }
            }
        }
    }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(tr("Funktionscheck", "Capability check"), fontWeight = FontWeight.Bold)
        if (requested && !live) {
            Text(tr("Start beim Öffnen mit aktiver Audioverbindung.", "Starts when opened with an active audio link."))
        } else {
            Text(
                if (running && report.phase == ScanPhase.IDLE) {
                    tr("Prüfung startet …", "Starting check …")
                } else {
                    report.phase.label()
                },
            )
        }
        if (running) {
            var seconds by remember { mutableStateOf(0) }
            LaunchedEffect(address) {
                while (seconds < 70) {
                    kotlinx.coroutines.delay(1000)
                    seconds++
                }
            }
            var waiting by remember(report) { mutableStateOf(false) }
            LaunchedEffect(report) {
                kotlinx.coroutines.delay(5000)
                waiting = true
            }
            LinearProgressIndicator(Modifier.fillMaxWidth())
            Text(tr("Bisher $seconds s · maximal 70 s", "Elapsed $seconds s · up to 70 s"))
            if (waiting) {
                Text(
                    tr(
                        "Noch keine weitere Antwort. Du kannst warten oder mit dem Teilergebnis fortfahren.",
                        "No new reply yet. You can wait or continue with the partial result.",
                    ),
                )
                TextButton(onClick = {
                    requested = false
                    cache.consume()
                    cache.save(report)
                    report = report.copy(phase = ScanPhase.PARTIAL)
                }) { Text(tr("Mit Teilergebnis fortfahren", "Continue with partial result")) }
            }
        }
        if (report.all.isNotEmpty()) {
            val sources = buildList {
                if (report.services.isNotEmpty()) add(if (report.sdp) "SDP" else tr("Cache", "Cache"))
                if (report.gatt.isNotEmpty()) add("GATT")
            }
            val time = if (report.timestamp == 0L) {
                ""
            } else {
                " · " + DateFormat.getDateTimeInstance(
                    DateFormat.SHORT,
                    DateFormat.SHORT,
                ).format(Date(report.timestamp))
            }
            Text(sources.joinToString(" + ") + time, style = MaterialTheme.typography.bodySmall)
            Text(
                report.known.values.joinToString(" · ").ifBlank {
                    tr("Keine bekannten Dienste gemeldet", "No recognized services reported")
                },
            )
            report.readings.filterNot { it.field == AudioField.VOLUME }.forEach {
                Text(tr(it.field.de, it.field.en) + " · " + it.value)
            }
            if (report.unread > 0) Text(tr("Nicht lesbare Werte", "Unreadable values") + " · " + report.unread)
            TextButton(onClick = { details = !details }) {
                Text(
                    if (details) {
                        tr("Details ausblenden", "Hide details")
                    } else {
                        tr("Dienste anzeigen", "Show services") + " (${report.all.size})"
                    },
                )
            }
            if (details) {
                for (id in report.all.sorted()) {
                    val source = if (id in report.gatt) {
                        "GATT"
                    } else if (report.sdp) {
                        "SDP"
                    } else {
                        "Cache"
                    }
                    Text(
                        "$source · " + (audioServices[id] ?: id.toString()),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
        Text(
            tr(
                "32 bekannte Dienste und bis zu 7 Standardwerte. Keine automatischen Herstellerbefehle.",
                "32 known services and up to 7 standard values. No automatic vendor commands.",
            ),
            style = MaterialTheme.typography.bodySmall,
        )
        key(address) { InspectionPanel(address, label, live, report, running) }
        if (requested) {
            OutlinedButton(onClick = {
                cache.consume()
                requested = false
                report = report.copy(phase = ScanPhase.CANCELLED)
            }) { Text(tr("Abbrechen", "Cancel")) }
        } else {
            Button(enabled = live, onClick = { requested = true }) {
                Text(tr("Funktionen prüfen", "Check capabilities"))
            }
        }
    }
}
