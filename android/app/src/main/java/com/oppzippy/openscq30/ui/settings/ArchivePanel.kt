package com.oppzippy.openscq30.ui.settings

import android.Manifest
import android.accounts.AccountManager
import android.app.ActivityManager
import android.bluetooth.BluetoothManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.google.android.gms.auth.api.identity.Identity
import com.oppzippy.openscq30.ui.ActionRow
import com.oppzippy.openscq30.ui.Block
import com.oppzippy.openscq30.ui.PilotToggle
import com.oppzippy.openscq30.ui.dim
import com.oppzippy.openscq30.ui.tr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

private class DriveFailure : Exception()

private enum class DriveAction { Connect, Save, Weekly, Browse }

@Composable
internal fun ArchivePanel(archive: SettingsArchive) {
    val activity = LocalActivity.current ?: return
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf<RestorePlan?>(null) }
    var reset by remember { mutableStateOf<String?>(null) }
    var note by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var target by remember { mutableStateOf(archive.local) }
    var weekly by remember { mutableStateOf(false) }
    var password by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    var encrypt by remember { mutableStateOf(false) }
    var locked by remember { mutableStateOf<Uri?>(null) }
    var unlock by remember { mutableStateOf("") }
    var revision by remember { mutableIntStateOf(0) }
    var driveAction by remember { mutableStateOf<DriveAction?>(null) }
    var selected by remember { mutableStateOf<String?>(null) }
    var copies by remember { mutableStateOf<List<Pair<String, String>>?>(null) }
    var restoreDrive by remember { mutableStateOf(false) }
    fun runTask(action: suspend () -> Unit) {
        if (busy) return
        busy = true
        note = ""
        scope.launch {
            try {
                action()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: DriveFailure) {
                archive.drive.failure()
                note = tr(
                    "Drive nicht erreichbar. Konto, Internet und OAuth-Freigabe prüfen.",
                    "Drive unavailable. Check your account, network and OAuth consent.",
                )
            } catch (_: SecurityException) {
                note = tr("Zugriff fehlt. Bluetooth und Dateifreigabe prüfen.", "Check Bluetooth and file permissions.")
            } catch (_: Exception) {
                note =
                    tr("Datei, Passwort, Bluetooth und Zugriff prüfen.", "Check file, password, Bluetooth and access.")
            } finally {
                busy = false
                revision++
            }
        }
    }
    fun driveTask(action: suspend () -> Unit) = runTask {
        try {
            action()
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            throw DriveFailure()
        }
    }

    suspend fun authorized(token: String) {
        val action = driveAction ?: return
        val email = selected ?: return
        driveAction = null
        val files = DriveFiles(token)
        archive.drive.connected(email)
        when (action) {
            DriveAction.Connect -> note = tr("Drive verbunden", "Drive connected")

            DriveAction.Browse -> copies = withContext(Dispatchers.IO) { files.backups() }

            else -> {
                val secret = password.takeIf { encrypt }?.toCharArray()
                try {
                    archive.saveDrive(files, secret, action == DriveAction.Weekly)
                    note = tr("In Drive gesichert", "Saved to Drive")
                } finally {
                    secret?.fill(0.toChar())
                    password = ""
                    confirmation = ""
                }
            }
        }
    }
    val consent = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK && driveAction != null) {
            driveTask {
                val auth = Identity.getAuthorizationClient(activity).getAuthorizationResultFromIntent(result.data)
                authorized(requireNotNull(auth.accessToken))
            }
        } else {
            driveAction = null
        }
    }
    fun authorize(email: String) {
        selected = email
        driveTask {
            val auth = withContext(Dispatchers.IO) { DriveFiles.authorize(activity, email) }
            if (auth.hasResolution()) {
                consent.launch(IntentSenderRequest.Builder(requireNotNull(auth.pendingIntent)).build())
            } else {
                authorized(requireNotNull(auth.accessToken))
            }
        }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val email = result.data?.getStringExtra(AccountManager.KEY_ACCOUNT_NAME)
        if (email != null && driveAction != null) authorize(email) else driveAction = null
    }
    fun startDrive(action: DriveAction) {
        driveAction = action
        val email = archive.drive.account
        if (email != null) {
            authorize(email)
        } else {
            runCatching {
                picker.launch(
                    AccountManager.newChooseAccountIntent(null, null, arrayOf("com.google"), null, null, null, null),
                )
            }.onFailure { note = tr("Keine Google-Kontoauswahl verfügbar", "Google account picker unavailable") }
        }
    }
    fun preview(uri: Uri, pass: CharArray? = null) {
        runTask {
            try {
                val data = archive.preview(uri, pass)
                pending = archive.match(data)
                locked = null
            } catch (_: PasswordRequired) {
                locked = uri
            } finally {
                pass?.fill('\u0000')
                unlock = ""
            }
        }
    }
    val load = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let { preview(it) } }
    var fromRecovery by remember { mutableStateOf(false) }
    fun openRestore() {
        val adapter = activity.getSystemService(BluetoothManager::class.java)?.adapter
        if (adapter?.isEnabled != true) {
            note = tr("Bitte Bluetooth für den Geräteabgleich einschalten.", "Turn on Bluetooth to match devices.")
            val settings = Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
            try {
                activity.startActivity(settings)
            } catch (_: android.content.ActivityNotFoundException) {
                // The inline Bluetooth prompt remains visible on stripped-down Android builds.
            }
        } else if (restoreDrive) {
            startDrive(DriveAction.Browse)
        } else if (fromRecovery) {
            runTask { pending = archive.match(archive.recovery()) }
        } else {
            load.launch(arrayOf("*/*"))
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            openRestore()
        } else {
            note = tr(
                "Geräteabgleich erfordert Zugriff auf Geräte in der Nähe.",
                "Allow Nearby devices to match your paired devices.",
            )
        }
    }
    fun requestRestore(recovery: Boolean, drive: Boolean = false) {
        restoreDrive = drive
        if (busy) return
        fromRecovery = recovery
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            activity.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
        ) {
            permission.launch(Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            openRestore()
        }
    }
    fun result(uri: Uri?) {
        if (uri == null) return
        if ((uri.authority == DRIVE_AUTHORITY) != target.drive) {
            note = tr("Bitte den gewählten Speicherort verwenden.", "Please choose the selected destination.")
            return
        }
        runTask {
            val secret = password.takeIf { encrypt }?.toCharArray()
            try {
                if (weekly) archive.configure(target, uri, secret) else archive.save(uri, secret)
                note = if (weekly) {
                    tr("Wöchentliche Sicherung eingerichtet", "Weekly backup configured")
                } else {
                    tr("Sicherung gespeichert", "Backup saved")
                }
            } finally {
                secret?.fill('\u0000')
                password = ""
                confirmation = ""
            }
        }
    }
    val tree = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree(), ::result)
    val create = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == android.app.Activity.RESULT_OK) result(it.data?.data)
    }
    fun choose(destination: BackupDestination, recurring: Boolean) {
        if (busy) return
        if (encrypt && (password.length !in 8..256 || password != confirmation)) {
            note = tr("Passwort prüfen · mindestens 8 Zeichen", "Check password · at least 8 characters")
            return
        }
        target = destination
        weekly = recurring
        if (destination.drive) {
            startDrive(if (recurring) DriveAction.Weekly else DriveAction.Save)
            return
        }
        if (recurring) {
            tree.launch(null)
            return
        }
        val label = java.time.LocalDate.now().toString()
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/octet-stream"
            putExtra(Intent.EXTRA_TITLE, "OwlSwitch-$label.owlswitch")
            addFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                    Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION,
            )
            putExtra(Intent.EXTRA_LOCAL_ONLY, true)
        }
        create.launch(intent)
    }
    fun finish(locale: String) {
        activity.stopService(
            Intent(activity, com.oppzippy.openscq30.features.soundcoredevice.service.DeviceService::class.java),
        )
        activity.stopService(
            Intent(activity, com.oppzippy.openscq30.features.autoconnect.AutoConnectService::class.java),
        )
        activity.finishAffinity()
        androidx.appcompat.app.AppCompatDelegate.setApplicationLocales(
            androidx.core.os.LocaleListCompat.forLanguageTags(locale),
        )
    }

    Block {
        Text(tr("Sicherung & Wiederherstellung", "Backup & restore"), fontWeight = FontWeight.Bold)
        Text(
            tr(
                "Enthält Namen, Geräteadressen, Profile und Einstellungen. Wähle einen privaten Ordner.",
                "Includes names, device addresses, presets and preferences. Choose a private folder.",
            ),
            color = dim,
            fontSize = 13.sp,
        )
        PilotToggle(tr("Neue Sicherungen verschlüsseln", "Encrypt new backups"), encrypt) {
            encrypt = it
            password = ""
            confirmation = ""
        }
        if (encrypt) {
            SecretField(password, tr("Passwort · mindestens 8 Zeichen", "Password · at least 8 characters")) {
                password =
                    it
            }
            SecretField(confirmation, tr("Passwort wiederholen", "Repeat password")) { confirmation = it }
            Text(
                tr(
                    "Ohne Passwort ist die Sicherung nicht lesbar. Für den Wochenplan wird es lokal geschützt hinterlegt.",
                    "You need this password to restore. Weekly backups keep it protected on this device.",
                ),
                color = dim,
            )
        }
        if (busy) Text(tr("Bitte warten …", "Please wait …"))
        if (note.isNotEmpty()) Text(note)
        if (!busy) {
            for (dest in listOf(archive.local, archive.drive)) {
                val title = if (dest.drive) "Google Drive" else tr("Lokal", "Local")
                val active = remember(dest, revision) { dest.location != null }
                HorizontalDivider()
                Text(title, fontWeight = FontWeight.Bold)
                Text(
                    if (dest.drive) {
                        tr(
                            "OwlSwitch speichert im sichtbaren Ordner „OwlSwitch“ in Meine Ablage.",
                            "Backups appear in the OwlSwitch folder in My Drive.",
                        )
                    } else {
                        tr(
                            "Wochenplan · die letzten zehn automatischen Kopien bleiben im gewählten Ordner.",
                            "Weekly · keeps the last ten automatic copies in your selected folder.",
                        )
                    },
                    color = dim,
                    fontSize = 13.sp,
                )
                if (dest.drive) {
                    dest.account?.let { email ->
                        Text(email)
                        ActionRow("unlink", tr("Konto trennen", "Disconnect account")) {
                            runTask {
                                note = runCatching { archive.disconnectDrive() }.fold(
                                    { tr("Konto getrennt", "Account disconnected") },
                                    {
                                        tr(
                                            "Lokal getrennt. Zugriff im Google-Konto prüfen.",
                                            "Disconnected locally. Review Google account access.",
                                        )
                                    },
                                )
                            }
                        }
                    }
                    ActionRow(
                        "chain",
                        if (dest.account ==
                            null
                        ) {
                            tr("Konto verbinden", "Connect account")
                        } else {
                            tr("Erneut freigeben", "Authorize again")
                        },
                    ) {
                        startDrive(DriveAction.Connect)
                    }
                    ActionRow("reset", tr("Aus Drive wiederherstellen", "Restore from Drive")) {
                        requestRestore(false, true)
                    }
                }
                if (dest.success > 0) {
                    val date = java.text.DateFormat.getDateTimeInstance().format(java.util.Date(dest.success))
                    Text(tr("Zuletzt gesichert: ", "Last backup: ") + date, color = dim)
                }
                if (dest.failed) Text(tr("Zugriff prüfen", "Check access"), color = MaterialTheme.colorScheme.error)
                ActionRow("save", tr("Jetzt sichern", "Back up now"), ".owlswitch") { choose(dest, false) }
                PilotToggle(tr("Wöchentlich sichern", "Weekly backup"), active) {
                    if (it) choose(dest, true) else runTask { archive.configure(dest, null, null) }
                }
                if (active) {
                    val status = if (dest.protected) {
                        tr(
                            "Verschlüsselt",
                            "Encrypted",
                        )
                    } else {
                        tr("Unverschlüsselt", "Unencrypted")
                    }
                    Text(status + " · " + java.text.DateFormat.getDateInstance().format(java.util.Date(dest.last)))
                    ActionRow("edit", tr("Ziel oder Passwort ändern", "Change destination or password")) {
                        choose(dest, true)
                    }
                }
            }
            Text(
                tr(
                    "Erste Kopie beim Einrichten, danach bei Änderungen und geöffneter App.",
                    "First copy on setup, then only when settings change and the app is open.",
                ),
                color = dim,
                fontSize = 13.sp,
            )
            HorizontalDivider()
            ActionRow("reset", tr("Sicherung einspielen", "Restore backup")) { requestRestore(false) }
            if (archive.hasPoint) {
                ActionRow("clock", tr("Lokaler Wiederherstellungspunkt", "Local recovery point")) {
                    requestRestore(true)
                }
            }
            ActionRow("reset", tr("App-Einstellungen zurücksetzen", "Reset app preferences")) { reset = "settings" }
            ActionRow("trash", tr("Vollständig zurücksetzen", "Reset everything")) { reset = "all" }
        }
    }
    copies?.let { entries ->
        AlertDialog(
            onDismissRequest = { copies = null },
            title = { Text("Google Drive · OwlSwitch") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    if (entries.isEmpty()) Text(tr("Keine Sicherungen gefunden", "No backups found"))
                    entries.forEach { (id, name) ->
                        TextButton(onClick = {
                            copies = null
                            preview(Uri.Builder().scheme("drive").authority("files").appendPath(id).build())
                        }) { Text(name) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { copies = null }) { Text(tr("Schließen", "Close")) } },
        )
    }
    locked?.let { uri ->
        AlertDialog(
            onDismissRequest = {
                locked = null
                unlock = ""
            },
            title = { Text(tr("Sicherung entsperren", "Unlock backup")) },
            text = {
                Column {
                    SecretField(unlock, tr("Passwort", "Password")) { unlock = it }
                    if (note.isNotBlank()) Text(note)
                }
            },
            confirmButton = {
                TextButton(enabled = !busy, onClick = {
                    preview(uri, unlock.toCharArray())
                }) { Text(tr("Öffnen", "Open")) }
            },
            dismissButton = {
                TextButton(onClick = {
                    locked = null
                    unlock = ""
                }) { Text(tr("Abbrechen", "Cancel")) }
            },
        )
    }
    pending?.let { plan ->
        val count = plan.devices.count { it.matched }
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text(tr("Sicherung einspielen?", "Restore backup?")) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        tr("Übernahme · $count von ${plan.devices.size}", "Import · $count of ${plan.devices.size}"),
                        fontWeight = FontWeight.Bold,
                    )
                    plan.devices.forEach {
                        val status = if (it.matched) "✓ " else tr("Übersprungen · ", "Skipped · ")
                        Text(status + it.label + " · " + it.address.takeLast(5))
                    }
                    Text(
                        tr(
                            "Ersetzt alle lokalen Einstellungen, Geräte und Profile. Nur in Android gekoppelte Geräte (✓) werden übernommen. Kopplungen und Ordner bleiben unverändert. Ein lokaler Wiederherstellungspunkt wird angelegt. App danach neu öffnen.",
                            "Replaces all local preferences, devices and presets. Only Android-paired devices (✓) are imported. Pairings and folders remain unchanged. A local recovery point is created. Reopen the app afterwards.",
                        ),
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    pending = null
                    runTask {
                        val checked = archive.match(plan.payload)
                        check(checked.devices.all { it.matched })
                        archive.restore(plan.payload)
                        finish(JSONObject(plan.payload).getJSONObject("pilot").optString("language"))
                    }
                }) { Text(tr("Ersetzen", "Replace")) }
            },
            dismissButton = { TextButton(onClick = { pending = null }) { Text(tr("Abbrechen", "Cancel")) } },
        )
    }
    reset?.let { mode ->
        val full = mode == "all"
        AlertDialog(
            onDismissRequest = { reset = null },
            title = {
                Text(
                    if (full) {
                        tr(
                            "Alle App-Daten löschen?",
                            "Erase all app data?",
                        )
                    } else {
                        tr("Einstellungen zurücksetzen?", "Reset preferences?")
                    },
                )
            },
            text = {
                Column {
                    Text(
                        if (full) {
                            tr(
                                "Entfernt auch Profile und den lokalen Wiederherstellungspunkt. Alle Geräte müssen erneut in OwlSwitch hinzugefügt werden. Android-Kopplungen und externe Sicherungen bleiben erhalten.",
                                "Deletes presets and the local recovery point. Add all devices to OwlSwitch again. Android pairings and external backups remain.",
                            )
                        } else {
                            tr(
                                "Geräte, Profile und individuelle Einstellungen bleiben erhalten. Wochenpläne werden deaktiviert.",
                                "Devices, presets and individual settings are kept. Weekly schedules are disabled.",
                            )
                        },
                    )
                    TextButton(onClick = {
                        reset = null
                        choose(archive.local, false)
                    }) { Text(tr("Zuerst sichern", "Back up first")) }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    reset = null
                    runTask {
                        if (full) {
                            check(activity.getSystemService(ActivityManager::class.java).clearApplicationUserData())
                        } else {
                            archive.resetPreferences()
                            finish("")
                        }
                    }
                }) {
                    Text(
                        if (full) tr("Alles löschen", "Erase all") else tr("Zurücksetzen", "Reset"),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = { TextButton(onClick = { reset = null }) { Text(tr("Abbrechen", "Cancel")) } },
        )
    }
}

@Composable
private fun SecretField(value: String, label: String, edit: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { if (it.length <= 256) edit(it) },
        label = { Text(label) },
        singleLine = true,
        visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
            keyboardType = androidx.compose.ui.text.input.KeyboardType.Password,
        ),
    )
}
