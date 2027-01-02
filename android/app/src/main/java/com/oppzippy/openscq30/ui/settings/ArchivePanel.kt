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
import androidx.compose.runtime.saveable.rememberSaveable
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
    var driveTarget by rememberSaveable { mutableStateOf(false) }
    var link by rememberSaveable { mutableStateOf(false) }
    var weekly by rememberSaveable { mutableStateOf(false) }
    var password by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    var encrypt by rememberSaveable { mutableStateOf(false) }
    var locked by remember { mutableStateOf<Uri?>(null) }
    var unlock by remember { mutableStateOf("") }
    var revision by remember { mutableIntStateOf(0) }
    var driveAction by rememberSaveable { mutableStateOf<DriveAction?>(null) }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    var copies by remember { mutableStateOf<List<Pair<String, String>>?>(null) }
    var restoreDrive by rememberSaveable { mutableStateOf(false) }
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
                driveAction = null
                archive.drive.failure()
                note = tr(
                    "Direktzugriff fehlgeschlagen. Konto, Netzwerk und OAuth-Registrierung prüfen. Alternativ über die Drive-App sichern.",
                    "Direct access failed. Check account, network and OAuth registration or use the Drive app.",
                )
            } catch (_: LinkedFileChanged) {
                note = tr(
                    "Die Drive-Datei wurde außerhalb von OwlSwitch geändert. Sie bleibt erhalten. Bitte eine separate Kopie speichern oder neu verbinden.",
                    "The Drive file changed outside OwlSwitch. It has been preserved. Save a separate copy or relink.",
                )
            } catch (_: SecurityException) {
                note = tr("Zugriff fehlt. Bluetooth und Dateifreigabe prüfen.", "Check Bluetooth and file permissions.")
            } catch (e: Exception) {
                android.util.Log.w("OwlSwitchBackup", "Operation failed: " + e.javaClass.simpleName)
                note = if (driveTarget && e is java.io.FileNotFoundException) {
                    tr(
                        "Drive-Datei nicht erreichbar. Drive-App, Konto und Internet prüfen. Bei verschobener oder gelöschter Datei neu verbinden.",
                        "Drive file unavailable. Check the Drive app, account and internet. Relink a moved or deleted file.",
                    )
                } else {
                    tr("Datei, Passwort, Bluetooth und Zugriff prüfen.", "Check file, password, Bluetooth and access.")
                }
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
        if ((action == DriveAction.Weekly || action == DriveAction.Save) && encrypt &&
            (password.length !in 8..256 || password != confirmation)
        ) {
            note = tr("Passwort erneut eingeben", "Enter your password again")
            return
        }
        if (action == DriveAction.Connect) withContext(Dispatchers.IO) { files.backups() }
        withContext(Dispatchers.IO) { archive.drive.connected(email) }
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
            note = tr("Drive-Freigabe abgebrochen", "Drive authorization cancelled")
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
        if (busy || driveAction != null) return
        driveTarget = true
        driveAction = action
        val email = archive.drive.account
        if (email != null) {
            authorize(email)
        } else {
            runCatching {
                picker.launch(
                    AccountManager.newChooseAccountIntent(null, null, arrayOf("com.google"), null, null, null, null),
                )
            }.onFailure {
                driveAction = null
                note = tr("Keine Google-Kontoauswahl verfügbar", "Google account picker unavailable")
            }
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
            } catch (_: javax.crypto.BadPaddingException) {
                note = tr("Passwort falsch oder Sicherung beschädigt.", "Wrong password or damaged backup.")
            } finally {
                pass?.fill('\u0000')
                unlock = ""
            }
        }
    }
    val load = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val uri = result.data?.data?.takeIf { result.resultCode == android.app.Activity.RESULT_OK }
        if (uri != null && restoreDrive != (uri.authority == DRIVE_AUTHORITY)) {
            note = tr("Bitte den gewählten Speicherort verwenden.", "Please choose the selected destination.")
        } else if (uri != null) {
            preview(uri)
        }
    }
    var fromRecovery by rememberSaveable { mutableStateOf(false) }
    var linkedRestore by rememberSaveable { mutableStateOf(false) }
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
        } else if (linkedRestore && archive.drive.linkedFile != null) {
            preview(requireNotNull(archive.drive.linkedFile))
        } else if (restoreDrive && archive.drive.account != null) {
            startDrive(DriveAction.Browse)
        } else if (fromRecovery) {
            runTask { pending = archive.match(archive.recovery()) }
        } else {
            load.launch(
                Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "*/*"
                    if (!restoreDrive) putExtra(Intent.EXTRA_LOCAL_ONLY, true)
                    if (restoreDrive && Build.VERSION.SDK_INT >= 26) {
                        val initial = archive.drive.linkedFile ?: archive.drive.location?.let(Uri::parse)
                        if (initial?.scheme ==
                            "content"
                        ) {
                            putExtra(android.provider.DocumentsContract.EXTRA_INITIAL_URI, initial)
                        }
                    }
                },
            )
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
    fun requestRestore(recovery: Boolean, drive: Boolean = false, linked: Boolean = false) {
        if (busy) return
        driveTarget = drive
        restoreDrive = drive
        linkedRestore = linked
        note = ""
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
        val target = if (driveTarget) archive.drive else archive.local
        if (uri == null) {
            note = tr("Sicherung abgebrochen", "Backup cancelled")
            return
        }
        if (encrypt && (password.length !in 8..256 || password != confirmation)) {
            note = tr("Passwort erneut eingeben", "Enter your password again")
            return
        }
        if ((uri.authority == DRIVE_AUTHORITY) != target.drive) {
            note = tr("Bitte den gewählten Speicherort verwenden.", "Please choose the selected destination.")
            return
        }
        runTask {
            val secret = password.takeIf { encrypt }?.toCharArray()
            try {
                if (weekly) archive.configure(target, uri, secret) else archive.save(uri, secret, link)
                note = if (weekly) {
                    tr("Wöchentliche Sicherung eingerichtet", "Weekly backup configured")
                } else {
                    tr("Sicherung gespeichert und geprüft", "Backup saved and verified")
                }
            } finally {
                secret?.fill('\u0000')
                password = ""
                confirmation = ""
            }
        }
    }
    val create = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        result(it.data?.data?.takeIf { _ -> it.resultCode == android.app.Activity.RESULT_OK })
    }
    fun choose(destination: BackupDestination, recurring: Boolean, createLink: Boolean = false, copy: Boolean = false) {
        if (busy) return
        driveTarget = destination.drive
        note = ""
        if (encrypt && (password.length !in 8..256 || password != confirmation)) {
            note = tr("Passwort prüfen · mindestens 8 Zeichen", "Check password · at least 8 characters")
            return
        }
        link = createLink
        weekly = recurring
        if (!recurring && !copy && destination.account == null && destination.linkedFile != null) {
            if (destination.linkedProtected && !encrypt) {
                note = tr("Bitte zuerst Verschlüsselung aktivieren.", "Please enable encryption first.")
                return
            }
            result(destination.linkedFile)
            return
        }
        if (destination.drive && destination.account != null) {
            startDrive(if (recurring) DriveAction.Weekly else DriveAction.Save)
            return
        }
        if (recurring && !destination.drive) {
            create.launch(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).putExtra(Intent.EXTRA_LOCAL_ONLY, true))
            return
        }
        val label = if (createLink) {
            "aktuell-" + android.os.Build.MODEL
        } else if (recurring) {
            "auto-" + android.os.Build.MODEL
        } else {
            java.time.LocalDateTime.now().format(
                java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss"),
            )
        }
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/octet-stream"
            putExtra(Intent.EXTRA_TITLE, "OwlSwitch-$label.owlswitch")
            addFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                    Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION,
            )
            if (!destination.drive) putExtra(Intent.EXTRA_LOCAL_ONLY, true)
            if (destination.drive && Build.VERSION.SDK_INT >= 26) {
                val initial = destination.linkedFile ?: destination.location?.let(Uri::parse)
                if (initial?.scheme ==
                    "content"
                ) {
                    putExtra(android.provider.DocumentsContract.EXTRA_INITIAL_URI, initial)
                }
            }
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
    }
    Text(
        tr(
            "Wöchentlich bei Änderungen. Android bestimmt die genaue Ausführungszeit.",
            "Weekly when settings change. Android determines the exact time.",
        ),
        color = dim,
        fontSize = 13.sp,
    )
    for (dest in listOf(archive.local, archive.drive)) {
        Block {
            val active = remember(dest, revision) { dest.location != null }
            Text(if (dest.drive) "Google Drive" else tr("Lokal", "Local"), fontWeight = FontWeight.Bold)
            if (dest.drive) {
                val account = dest.account
                if (account == null && dest.linkedFile == null) {
                    Text(
                        tr(
                            "Im Dateifenster Google Drive und deinen Ordner wählen. Die Drive-App muss aktiviert sein.",
                            "Select Google Drive and a folder in the file picker. Enable the Drive app first.",
                        ),
                        color = dim,
                    )
                } else if (account != null) {
                    Text(account)
                    Text(tr("Meine Ablage / OwlSwitch", "My Drive / OwlSwitch"), color = dim)
                }
            }
            val success = dest.success
            if (success > 0) {
                val date = java.text.DateFormat.getDateTimeInstance(
                    java.text.DateFormat.SHORT,
                    java.text.DateFormat.MEDIUM,
                ).format(java.util.Date(success))
                Text(tr("Zuletzt gesichert: ", "Last backup: ") + date, color = dim)
            } else {
                Text(tr("Noch keine Sicherung", "No backup yet"), color = dim)
            }
            val linked = dest.drive && dest.linkedFile != null
            if (linked) dest.linkedName?.let { Text(it, color = dim) }
            // Keep the action under the user's finger while progress changes to confirmation.
            val selectedTarget = driveTarget == dest.drive
            val progress = selectedTarget && busy
            val feedback = selectedTarget && note.isNotEmpty()
            val feedbackText = when {
                progress -> tr("Bitte warten …", "Please wait …")
                feedback -> note
                dest.failed -> tr("Zugriff prüfen", "Check access")
                linked -> tr("„Jetzt sichern“ aktualisiert diese Datei.", "Back up now updates this file.")
                else -> tr("„Jetzt sichern“ erstellt eine neue Datei.", "Back up now creates a new file.")
            }
            Text(
                feedbackText,
                style = MaterialTheme.typography.bodySmall,
                color = when {
                    feedback || progress -> MaterialTheme.colorScheme.onSurface
                    dest.failed -> MaterialTheme.colorScheme.error
                    else -> dim
                },
            )
            ActionRow("save", tr("Jetzt sichern", "Back up now")) { choose(dest, false) }
            if (linked) {
                ActionRow("save", tr("Separate Kopie speichern", "Save a separate copy")) {
                    choose(dest, false, copy = true)
                }
                ActionRow("reset", tr("Verbundene Datei öffnen", "Open linked file")) {
                    requestRestore(false, drive = true, linked = true)
                }
            }
            ActionRow(
                "reset",
                if (dest.drive) {
                    tr("Aus Drive wiederherstellen", "Restore from Drive")
                } else {
                    tr("Aus Datei wiederherstellen", "Restore from file")
                },
            ) { requestRestore(false, dest.drive) }
            if (dest.drive && dest.account == null) {
                if (linked) {
                    ActionRow("unlink", tr("Datei trennen", "Unlink file")) {
                        if (!busy) {
                            driveTarget = true
                            runTask {
                                archive.unlinkFile()
                                note = tr("Datei bleibt in Drive erhalten.", "File kept in Drive.")
                            }
                        }
                    }
                } else {
                    ActionRow("chain", tr("Drive-Datei verbinden", "Link a Drive file")) {
                        choose(dest, false, createLink = true)
                    }
                    Text(
                        tr(
                            "Legt eine eigene Sicherung an. Danach genügt ein Tipp auf „Jetzt sichern“.",
                            "Creates a dedicated backup. Then tap Back up now to update it in one step.",
                        ),
                        color = dim,
                        fontSize = 13.sp,
                    )
                }
            }
            HorizontalDivider()
            PilotToggle(tr("Wöchentlich sichern", "Weekly backup"), active) {
                if (!busy) {
                    driveTarget = dest.drive
                    if (it) choose(dest, true) else runTask { archive.configure(dest, null, null) }
                }
            }
            if (dest.drive && dest.account == null) {
                Text(
                    tr(
                        "Der Wochenplan aktualisiert eine eigene Datei in Drive. Manuelle Kopien bleiben erhalten.",
                        "The weekly schedule updates a dedicated file in Drive. Manual backups are kept.",
                    ),
                    color = dim,
                    fontSize = 13.sp,
                )
            }
            if (active) {
                if (dest.weeklyConflict) {
                    Text(
                        tr(
                            "Die Wochendatei wurde außerhalb der App geändert. Sie bleibt erhalten. Bitte ein neues Ziel wählen.",
                            "The weekly file changed outside OwlSwitch. It has been preserved. Choose a new destination.",
                        ),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                val status = if (dest.protected) {
                    tr("Verschlüsselt", "Encrypted")
                } else {
                    tr("Unverschlüsselt", "Unencrypted")
                }
                Text(status + " · " + java.text.DateFormat.getDateInstance().format(java.util.Date(dest.last)))
                ActionRow("edit", tr("Ziel oder Passwort ändern", "Change destination or password")) {
                    choose(dest, true)
                }
            }
            val oauth = com.oppzippy.openscq30.BuildConfig.DRIVE_OAUTH_REGISTERED
            if (dest.drive && !linked && (dest.account != null || (oauth && dest.location == null))) {
                HorizontalDivider()
                if (dest.account != null) {
                    ActionRow("unlink", tr("Konto trennen", "Disconnect account")) {
                        driveTarget = true
                        runTask {
                            note = runCatching { archive.disconnectDrive() }.fold(
                                { tr("Konto getrennt", "Account disconnected") },
                                {
                                    tr(
                                        "Lokal getrennt. Zugriff im Google-Konto prüfen.",
                                        "Check Google account access.",
                                    )
                                },
                            )
                        }
                    }
                }
                ActionRow(
                    "chain",
                    if (dest.account == null) {
                        tr("Konto direkt verbinden", "Connect account directly")
                    } else {
                        tr("Erneut freigeben", "Authorize again")
                    },
                ) { startDrive(DriveAction.Connect) }
                if (dest.account == null) {
                    Text(
                        tr(
                            "Optional für Apps mit Google-OAuth-Registrierung. Die Drive-App benötigt das nicht.",
                            "Optional for builds registered with Google OAuth. Not required for the Drive app.",
                        ),
                        color = dim,
                        fontSize = 13.sp,
                    )
                }
            }
        }
    }
    Block {
        if (archive.hasPoint) {
            ActionRow("clock", tr("Lokaler Wiederherstellungspunkt", "Local recovery point")) {
                requestRestore(true)
            }
        }
        ActionRow("reset", tr("App-Einstellungen zurücksetzen", "Reset app preferences")) { reset = "settings" }
        ActionRow("trash", tr("Vollständig zurücksetzen", "Reset everything")) { reset = "all" }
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
                    if (busy) androidx.compose.material3.LinearProgressIndicator()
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
