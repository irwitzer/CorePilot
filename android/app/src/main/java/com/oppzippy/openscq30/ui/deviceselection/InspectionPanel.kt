package com.oppzippy.openscq30.ui.deviceselection

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.oppzippy.openscq30.features.soundcoredevice.service.DeviceConnectionManager
import com.oppzippy.openscq30.features.soundcoredevice.service.DeviceService
import com.oppzippy.openscq30.lib.bindings.InspectionPlan
import com.oppzippy.openscq30.lib.bindings.InspectionSnapshot
import com.oppzippy.openscq30.lib.bindings.inspectProfile
import com.oppzippy.openscq30.lib.bindings.inspectSources
import com.oppzippy.openscq30.lib.bindings.translateDeviceModel
import com.oppzippy.openscq30.lib.wrapper.Setting
import com.oppzippy.openscq30.ui.AudioCodec
import com.oppzippy.openscq30.ui.Block
import com.oppzippy.openscq30.ui.FinderRequest
import com.oppzippy.openscq30.ui.LAB_LEARN
import com.oppzippy.openscq30.ui.LocalProfiles
import com.oppzippy.openscq30.ui.experiment
import com.oppzippy.openscq30.ui.paper
import com.oppzippy.openscq30.ui.pilotPreferences
import com.oppzippy.openscq30.ui.tr
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

@Composable
internal fun ConnectedInspection(current: DeviceConnectionManager, model: String) {
    if (current.demo) return
    val address = current.address
    val media = address.uppercase() in LocalProfiles.current.media.orEmpty()
    key(current.sessionId) {
        DeviceTools(model, address, media) { request ->
            if (DeviceService.current.value !== current) return@DeviceTools false
            current.findEarbud(request)
        }
    }
}

// Codec controls need a media link. The finder uses the model's control session.
@Composable
internal fun DeviceTools(model: String, address: String, media: Boolean, locate: suspend (FinderRequest) -> Boolean?) {
    if (media) {
        Column(Modifier.background(paper, RoundedCornerShape(20.dp)).padding(horizontal = 16.dp, vertical = 7.dp)) {
            AudioCodec(address)
        }
    }
    if (model == "SoundcoreA3968") {
        key(address) {
            val label = pilotPreferences().getString("name-$address", null)?.takeIf(String::isNotBlank)
                ?: androidName(address) ?: "Sport X20"
            com.oppzippy.openscq30.ui.EarbudFinder("$label · ${address.takeLast(5)}", locate)
        }
    }
}

private fun InspectionPlan.reasonLabel() = when (reason) {
    "Permission" -> tr("Zugriff auf Geräte in der Nähe fehlt.", "Nearby devices permission required.")
    "Offline" -> tr("Keine Audioverbindung. Gespeicherte Daten sind Hinweise.", "Offline. Saved data is a hint.")
    "Conflict" -> tr("Widersprüchliche Modellmerkmale.", "Conflicting model evidence.")
    "Busy" -> tr("Steuerkanal belegt.", "Control channel busy.")
    "ServiceMissing" -> tr("Passender Live-Dienst fehlt.", "Matching live service missing.")
    "ConfirmModel" -> tr("Modell noch nicht bestätigt.", "Unconfirmed model.")
    "FirmwareMissing" -> tr("Firmware unbekannt.", "Unknown firmware.")
    "Variant" -> tr("Diese Firmware ist nicht geprüft.", "This firmware has not been verified.")
    "SourceStatus", "Driver" -> tr("Aktiver Gerätetreiber", "Active device driver")
    "MotionBoomStatus", "SelectGoStatus" -> tr("Leser passt zur Variante.", "A matching reader is available.")
    else -> tr("Kein bestätigtes Herstellerprofil.", "No confirmed vendor profile.")
}

private fun InspectionPlan.nextStep() = when (reason) {
    "MotionBoomStatus" -> "Motion Boom · 01 06"
    "SelectGoStatus" -> "Select 4 Go · 01 01"
    "SourceStatus" -> tr("Quellenstatus ansehen", "View source state")
    "Driver" -> tr("Vorhandene Steuerverbindung nutzen", "Use existing controls")
    "Permission" -> tr("Berechtigung prüfen", "Review permissions")
    "Offline" -> tr("Audio verbinden", "Connect audio")
    "Conflict", "Variant" -> tr("Variante prüfen, Basismodus beibehalten", "Check variant and retain basic mode")
    "ConfirmModel" -> tr("Gerätemodell prüfen", "Check product model")
    else -> tr("Bluetooth-Standarddienste prüfen", "Check standard Bluetooth services")
}

@Composable
internal fun InspectionPanel(
    address: String,
    label: String,
    live: Boolean,
    report: CapabilityReport,
    running: Boolean,
) {
    val context = LocalContext.current
    val cache = remember(address) { AudioCache(context, address) }
    val session by DeviceService.current.collectAsState()
    val manager = session?.takeIf { it.address.equals(address, true) && !it.demo }
    val tick = manager?.watchForChangeNotification?.collectAsState()?.value
    val settings = remember(manager, tick) {
        runCatching { manager?.device?.readSettings(null)?.associate { it.id to it.value } }.getOrNull().orEmpty()
    }
    val model = remember(manager) { runCatching { manager?.device?.model() }.getOrNull().orEmpty() }
    val firmware = (settings["firmwareVersion"] as? Setting.InformationSetting)?.value
        ?: report.value(AudioField.FIRMWARE)
    val fresh = live && report.sdp && (running || report.phase in setOf(ScanPhase.DONE, ScanPhase.PARTIAL))
    val lab = pilotPreferences().experiment(LAB_LEARN)
    val plan = remember(address, label, model, report, live, firmware, fresh) {
        inspectProfile(
            InspectionSnapshot(
                label = label,
                model = report.value(AudioField.MODEL),
                firmware = firmware,
                cachedProfile = cache.profile(),
                confirmedModel = "",
                driverModel = model,
                services = if (fresh) report.services.map { it.toString() } else emptyList(),
                linked = live,
                permitted = report.phase != ScanPhase.NO_ACCESS,
                busy = false,
            ),
        )
    }
    val driver = plan.reason in listOf("SourceStatus", "Driver") ||
        (live && manager != null && model.isNotEmpty() && plan.reason == "Basic")
    val reference = report.standardProfile(label, live)
    val profileKey = when {
        driver -> plan.profile.ifEmpty { model }
        plan.reason == "Conflict" -> null
        fresh && plan.endpoint -> plan.profile
        reference != null -> reference.name
        else -> null
    }
    var stale by remember(address) { mutableStateOf(false) }
    var ready by remember(address, profileKey, firmware, running) { mutableStateOf(false) }
    LaunchedEffect(address, plan.revision, profileKey, firmware, running, live) {
        if (!running && live) {
            val code = profileKey ?: cache.profile()
            stale = cache.rememberProfile(code, firmware, plan.revision) || stale
            ready = true
        }
    }
    var attempted by remember(manager, profileKey, firmware, report.timestamp) { mutableStateOf(false) }
    var expanded by remember(address) { mutableStateOf(false) }
    val profile = when (plan.profile) {
        "A3118" -> "Motion Boom"

        "A31B1" -> "Select 4 Go"

        "A3968" -> "Sport X20"

        else -> when {
            model.isNotBlank() -> translateDeviceModel(model)
            reference != null -> tr("Standarddienste", "Standard services")
            else -> tr("Basismodus", "Basic mode")
        }
    }
    val evidence = when {
        driver -> tr("Modellsteuerung verbunden", "Model controls connected")
        plan.endpoint -> tr("Passende Dienstkennung", "Matching service identifier")
        fresh -> tr("Aktuelle Bluetooth-Dienste", "Live Bluetooth services")
        report.all.isNotEmpty() -> tr("Gespeicherte Dienste", "Saved services")
        else -> tr("Noch kein Dienstnachweis", "No service evidence yet")
    }
    if (running) {
        if (report.all.isNotEmpty()) Text(tr("Vorläufig", "Preliminary") + " · $profile · $evidence")
        return
    }
    TextButton(onClick = { expanded = !expanded }) {
        Text(tr("Profil", "Profile") + " · $profile " + if (expanded) "▴" else "▾")
    }
    if (expanded) {
        Text(tr("Beleg", "Evidence") + " · " + evidence)
        if (!driver) {
            Text(plan.reasonLabel())
            StandardFindings(report, label, live, lab)
            if (plan.reason != "Basic") Text(tr("Nächster Schritt", "Next step") + " · " + plan.nextStep())
        }
        if (stale) Text(tr("Frühere Beobachtungen sind veraltet.", "Previous evidence is stale."))
        if (plan.reason == "SourceStatus") SourceFindings(settings)
        val sources =
            plan.reason == "SourceStatus" && (settings["dualConnections"] as? Setting.ToggleSetting)?.value == true
        if (lab && (plan.reason == "Driver" || sources) && manager != null) {
            key(manager.sessionId, report.timestamp) {
                VerifyStatus(manager, profile, firmware, sources, attempted) { attempted = true }
            }
        }
        EvidenceExport(report, plan)
    }
    if (live && lab && ready && plan.reason != "Conflict") {
        key(manager?.sessionId, profileKey, firmware, stale) {
            GuidedChecks(address, cache, "dualConnections" in settings)
        }
    }
}

@Composable
private fun SourceFindings(settings: Map<String, Setting>) {
    val enabled = (settings["dualConnections"] as? Setting.ToggleSetting)?.value
    val peers = settings["dualConnectionsDevices"] as? Setting.MultiSelectWithRemoveSetting
    val ids = peers?.setting?.options.orEmpty()
    val active = peers?.values.orEmpty()
    // Give the evaluator only positional tokens. No source names or addresses are needed.
    val state = inspectSources(
        enabled,
        ids.indices.map { it.toString() },
        active.map { ids.indexOf(it).toString() },
        peers != null && ids.distinct().size == ids.size && ids.size == peers.setting.localizedOptions.size,
    )
    val status = when (state.reason) {
        "Counts" -> tr(
            "${state.saved} gespeichert · ${state.active} verbunden",
            "${state.saved} saved · ${state.active} connected",
        )

        "Disabled" -> tr("Dual-Modus aus", "Dual mode off")

        else -> tr("Quellenliste unvollständig", "Incomplete source list")
    }
    Text("Multipoint · $status")
}

@Composable
private fun VerifyStatus(
    manager: DeviceConnectionManager,
    profile: String,
    firmware: String,
    sources: Boolean,
    attempted: Boolean,
    onAttempt: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var ask by remember { mutableStateOf(false) }
    var running by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<String?>(null) }
    var job by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    androidx.lifecycle.compose.LifecycleResumeEffect(manager) {
        onPauseOrDispose {
            ask = false
            job?.cancel()
        }
    }
    val ready = sources || (profile == "Motion Boom" && firmware == "00.55") ||
        (profile == "Select 4 Go" && firmware == "4.3.6")
    if (!ready) {
        Text(tr("Kein zusätzlicher Test für diese Firmware.", "No additional test for this firmware."))
        return
    }
    OutlinedButton(enabled = !attempted && !running, onClick = { ask = true }) {
        Text(if (sources) tr("Quellen prüfen", "Check sources") else tr("Status prüfen", "Verify status"))
    }
    if (running) {
        TextButton(onClick = { job?.cancel() }) { Text(tr("Prüfung abbrechen", "Cancel check")) }
    }
    result?.let { Text(it) }
    if (attempted && !running && result == null) {
        Text(tr("Für diesen Check bereits angefragt.", "Already requested for this check."))
    }
    if (ask) {
        AlertDialog(
            onDismissRequest = { ask = false },
            title = { Text(if (firmware.isBlank()) profile else "$profile · $firmware") },
            text = {
                Text(
                    if (sources) {
                        tr(
                            "Quellenliste einmal lesen? Es wird keine Verbindung geändert.",
                            "Read the source list once? Connections will remain unchanged.",
                        )
                    } else {
                        tr(
                            "Gesamtstatus einmal über die aktive Steuerung lesen?",
                            "Read status once using the active controller?",
                        )
                    },
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (attempted || running) return@TextButton
                    ask = false
                    running = true
                    onAttempt()
                    job = scope.launch {
                        result = try {
                            val ok = withTimeoutOrNull(6000) {
                                if (manager !== DeviceService.current.value || !manager.switchLock.tryLock()) {
                                    return@withTimeoutOrNull false
                                }
                                try {
                                    manager.device.inspectStatus() && manager === DeviceService.current.value
                                } finally {
                                    manager.switchLock.unlock()
                                }
                            }
                            if (ok == true) {
                                tr("Status gelesen", "Status received")
                            } else {
                                tr("Keine Bestätigung", "Unconfirmed")
                            }
                        } catch (cancelled: CancellationException) {
                            result = tr("Prüfung abgebrochen", "Check cancelled")
                            throw cancelled
                        } catch (_: Exception) {
                            tr("Steuerung nicht verfügbar", "Controls unavailable")
                        } finally {
                            running = false
                        }
                    }
                }) { Text(tr("Lesen", "Read")) }
            },
            dismissButton = { TextButton(onClick = { ask = false }) { Text(tr("Abbrechen", "Cancel")) } },
        )
    }
}
