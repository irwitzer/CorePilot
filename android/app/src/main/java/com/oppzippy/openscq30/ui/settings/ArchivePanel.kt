package com.oppzippy.openscq30.ui.settings

import android.app.ActivityManager
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.oppzippy.openscq30.ui.ActionRow
import com.oppzippy.openscq30.ui.Block
import com.oppzippy.openscq30.ui.PilotToggle
import com.oppzippy.openscq30.ui.dim
import com.oppzippy.openscq30.ui.tr
import kotlinx.coroutines.launch
import org.json.JSONObject

@Composable
internal fun ArchivePanel(archive: SettingsArchive) {
    val activity = LocalActivity.current ?: return
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf<String?>(null) }
    var reset by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var folder by remember { mutableStateOf(archive.folder) }
    var last by remember { mutableLongStateOf(archive.last) }
    fun runTask(action: suspend () -> Unit) {
        if (busy) return
        busy = true
        note = ""
        scope.launch {
            try {
                action()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                note =
                    tr(
                        "Vorgang fehlgeschlagen. Datei, Format und Zugriff prüfen.",
                        "Operation failed. Check file, format and access.",
                    )
            } finally {
                busy = false
            }
        }
    }
    val create =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
            if (uri != null) {
                runTask {
                    archive.save(uri)
                    note = tr("Sicherung gespeichert", "Backup saved")
                }
            }
        }
    fun save() = create.launch("OwlSwitch-${java.time.LocalDate.now()}.owlswitch")
    val load = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runTask { pending = archive.preview(uri) }
    }
    val tree = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            runTask {
                archive.configure(uri)
                folder = archive.folder
                archive.weekly()
                last = archive.last
                note =
                    if (archive.failed) {
                        tr(
                            "Ordner nicht beschreibbar",
                            "Cannot write to folder",
                        )
                    } else {
                        tr("Sicherung eingerichtet", "Backup configured")
                    }
            }
        }
    }
    Block {
        Text(tr("Sicherung & Wiederherstellung", "Backup & restore"), fontWeight = FontWeight.Bold)
        Text(
            tr(
                "Geräte, Namen, Reihenfolge, Profile und App-Einstellungen. Die Datei enthält Geräteadressen und ist unverschlüsselt. Wähle einen privaten Ordner.",
                "Devices, names, order, profiles and app preferences. The file contains device addresses and is unencrypted. Choose a private folder.",
            ),
            color = dim,
            fontSize = 13.sp,
        )
        if (!busy) {
            ActionRow("save", tr("Sicherung erstellen", "Create backup"), ".owlswitch") { save() }
            ActionRow("reset", tr("Sicherung einspielen", "Restore backup")) { load.launch(arrayOf("*/*")) }
            PilotToggle(tr("Wöchentlich sichern", "Weekly backup"), folder != null) {
                if (it) {
                    tree.launch(null)
                } else {
                    runTask {
                        archive.configure(null)
                        folder = null
                        last = 0L
                    }
                }
            }
            if (folder != null) {
                ActionRow(
                    "list",
                    tr("Ordner wechseln", "Change folder"),
                    android.net.Uri.parse(folder).lastPathSegment.orEmpty().substringAfter(':'),
                ) {
                    tree.launch(null)
                }
                if (last >
                    0
                ) {
                    Text(
                        tr("Letzte Sicherung · ", "Last backup · ") +
                            java.text.DateFormat.getDateInstance().format(java.util.Date(last)),
                        color = dim,
                    )
                }
                if (archive.failed) {
                    Text(
                        tr("Ordnerzugriff prüfen", "Check folder access"),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
        Text(
            tr(
                "Erste Kopie bei der Einrichtung, danach nur bei Änderungen und geöffneter App.",
                "First copy on setup, then only when settings change and the app is open.",
            ),
            color = dim,
            fontSize = 13.sp,
        )
        if (busy) Text(tr("Bitte warten …", "Please wait …"))
        if (note.isNotEmpty()) Text(note)
        if (!busy) ActionRow("trash", tr("App zurücksetzen", "Reset app")) { reset = true }
    }
    pending?.let { payload ->
        val data = remember(payload) { JSONObject(payload) }
        val db = remember(payload) { JSONObject(data.getString("native")) }
        val devices =
            db.getJSONArray("devices").length() + (data.getJSONObject("pilot").optJSONArray("basic")?.length() ?: 0)
        val count = db.getJSONArray("presets").length() + db.getJSONArray("equalizers").length()
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text(tr("Sicherung einspielen?", "Restore backup?")) },
            text = {
                Text(
                    tr(
                        "$devices Geräte und $count Profile. Ersetzt deine lokalen Geräte, Profile und Einstellungen. Bluetooth-Kopplungen und Ordnerfreigaben werden nicht übertragen. OwlSwitch anschließend neu öffnen.",
                        "$devices devices and $count profiles. Replaces local devices, profiles and preferences. Bluetooth bonds and folder grants are not transferred. Reopen OwlSwitch afterwards.",
                    ),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    pending = null
                    runTask {
                        archive.restore(payload)
                        val locale = data.getJSONObject("pilot").optString("language")
                        activity.finishAffinity()
                        androidx.appcompat.app.AppCompatDelegate.setApplicationLocales(
                            androidx.core.os.LocaleListCompat.forLanguageTags(locale),
                        )
                    }
                }) { Text(tr("Ersetzen", "Replace")) }
            },
            dismissButton = { TextButton(onClick = { pending = null }) { Text(tr("Abbrechen", "Cancel")) } },
        )
    }
    if (reset) {
        AlertDialog(
            onDismissRequest = { reset = false },
            title = { Text(tr("Alle App-Daten löschen?", "Erase all app data?")) },
            text = {
                Column {
                    Text(
                        tr(
                            "Entfernt alle Geräte, Profile, Einstellungen und Freigaben aus OwlSwitch. Externe Sicherungen und Bluetooth-Kopplungen bleiben erhalten. Die App wird beendet.",
                            "Removes all devices, profiles, settings and grants from OwlSwitch. External backups and Bluetooth bonds remain. The app will close.",
                        ),
                    )
                    TextButton(onClick = {
                        reset = false
                        save()
                    }) { Text(tr("Zuerst sichern", "Back up first")) }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    reset = false
                    runTask { check(activity.getSystemService(ActivityManager::class.java).clearApplicationUserData()) }
                }) { Text(tr("Alles löschen", "Erase all"), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { reset = false }) { Text(tr("Abbrechen", "Cancel")) } },
        )
    }
}
