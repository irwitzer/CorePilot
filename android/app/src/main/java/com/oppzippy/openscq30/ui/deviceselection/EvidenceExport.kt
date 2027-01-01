package com.oppzippy.openscq30.ui.deviceselection

import android.content.ContentResolver
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.oppzippy.openscq30.lib.bindings.InspectionPlan
import com.oppzippy.openscq30.ui.PilotToggle
import com.oppzippy.openscq30.ui.tr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// Allowlist stable standard identifiers only. No addresses, free text, metadata or unknown UUIDs.
private val outcomes = setOf(
    "Offline", "Permission", "Basic", "ServiceMissing", "Conflict", "ConfirmModel",
    "FirmwareMissing", "Variant", "Busy", "Driver", "MotionBoomStatus", "SelectGoStatus", "SourceStatus",
)

internal fun exportEvidence(
    report: CapabilityReport,
    revision: UInt,
    services: Boolean,
    fields: Boolean,
    outcome: String? = null,
) = buildString {
    appendLine("OwlSwitch · $revision")
    appendLine(report.phase.name)
    if (outcome != null && outcome in outcomes) appendLine(outcome)
    if (services) appendLine(report.known.values.joinToString(", "))
    if (fields) {
        appendLine(
            report.readings.map { it.field }.distinct()
                .joinToString(", ") { it.name },
        )
    }
}

// Write exactly the approved preview, including its trailing newline. Truncate an
// existing document so a shorter report cannot leave private old content behind.
internal fun saveEvidence(resolver: ContentResolver, uri: Uri, preview: String): Boolean = try {
    resolver.openOutputStream(uri, "wt")?.use { it.write(preview.toByteArray(Charsets.UTF_8)) } != null
} catch (_: java.io.IOException) {
    false
} catch (cancelled: kotlinx.coroutines.CancellationException) {
    throw cancelled
} catch (_: RuntimeException) {
    // Providers may deny the URI or reject truncating writes.
    false
}

@Composable
internal fun EvidenceExport(report: CapabilityReport, plan: InspectionPlan) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var open by remember { mutableStateOf(false) }
    var services by remember { mutableStateOf(true) }
    var outcome by remember { mutableStateOf(false) }
    var fields by remember { mutableStateOf(false) }
    var payload by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        val text = payload
        payload = null
        if (uri != null && text != null) {
            scope.launch {
                val success = withContext(Dispatchers.IO) {
                    saveEvidence(context.contentResolver, uri, text)
                }
                message = if (success) tr("Gespeichert", "Saved") else tr("Export fehlgeschlagen", "Export failed")
            }
        }
    }
    TextButton(onClick = { open = true }) { Text(tr("Prüfbericht auswählen", "Choose report contents")) }
    message?.let { Text(it) }
    if (!open) return
    val preview = exportEvidence(report, plan.revision, services, fields, plan.reason.takeIf { outcome })
    AlertDialog(
        onDismissRequest = { open = false },
        title = { Text(tr("Vorschau", "Preview")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                PilotToggle(tr("Standarddienste", "Standard services"), services) { services = it }
                PilotToggle(tr("Feldnamen ohne Werte", "Field names without values"), fields) { fields = it }
                PilotToggle(tr("Prüfentscheidung", "Decision"), outcome) { outcome = it }
                Text(preview)
            }
        },
        confirmButton = {
            TextButton(enabled = services || fields || outcome, onClick = {
                open = false
                payload = preview
                export.launch("OwlSwitch.txt")
            }) { Text(tr("Speichern", "Save")) }
        },
        dismissButton = { TextButton(onClick = { open = false }) { Text(tr("Abbrechen", "Cancel")) } },
    )
}
