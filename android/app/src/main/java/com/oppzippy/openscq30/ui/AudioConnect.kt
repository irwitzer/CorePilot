@file:android.annotation.SuppressLint("MissingPermission")
@file:Suppress("DEPRECATION")

package com.oppzippy.openscq30.ui

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothStatusCodes
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.oppzippy.openscq30.features.soundcoredevice.ConnectionTrace
import com.oppzippy.openscq30.features.soundcoredevice.ConnectionTrace.Event
import kotlinx.coroutines.delay

internal enum class AudioStep { PERMISSION, SETTINGS, WAIT, PAIR, OPEN, DIRECT }

internal fun audioStep(permission: Boolean, state: Int, bond: Int, linked: Boolean, direct: Boolean) = when {
    !permission -> AudioStep.PERMISSION
    state == BluetoothAdapter.STATE_TURNING_ON -> AudioStep.WAIT
    state != BluetoothAdapter.STATE_ON -> AudioStep.SETTINGS
    linked -> AudioStep.OPEN
    bond == BluetoothDevice.BOND_BONDING -> AudioStep.WAIT
    bond == BluetoothDevice.BOND_NONE -> AudioStep.PAIR
    direct -> AudioStep.DIRECT
    else -> AudioStep.SETTINGS
}

internal fun sameBluetoothDevice(reported: String?, target: String) = reported.equals(target, ignoreCase = true)

private enum class Stage {
    CHECK,
    PERMISSION,
    APP_SETTINGS,
    SYSTEM,
    PAIR,
    ACCESS,
    UNAVAILABLE,
    REJECTED,
    AUDIO,
    POWER,
    BLOCKED,
    DENIED,
    TIMEOUT,
}

private data class Attempt(
    val address: String,
    val stage: Stage = Stage.CHECK,
    val returned: Boolean = false,
    val requestedAccess: Boolean = false,
    val trace: ConnectionTrace = ConnectionTrace().apply { mark(Event.AUDIO_REQUEST) },
)

/** Only explicit taps enter this flow. Never scan, pair or open Settings during auto-connect. */
@Composable
internal fun rememberAudioConnect(
    links: Set<String>?,
    busy: (Boolean) -> Unit = {},
    failed: ((String) -> Unit)? = null,
    cancelled: () -> Unit = {},
    ready: (String) -> Unit,
): (String) -> Unit {
    val activity = LocalActivity.current!!
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val resumed by lifecycle.currentStateFlow.collectAsState()
    val onReady by rememberUpdatedState(ready)
    val onCancel by rememberUpdatedState(cancelled)
    val onFailed by rememberUpdatedState(failed)
    var pending by remember { mutableStateOf<Attempt?>(null) }
    fun fail() {
        val address = pending?.address ?: return
        pending = null
        onFailed?.invoke(address)
    }
    SideEffect { busy(pending != null) }
    val permission = if (Build.VERSION.SDK_INT >=
        31
    ) {
        Manifest.permission.BLUETOOTH_CONNECT
    } else {
        Manifest.permission.BLUETOOTH
    }
    val permissionPrompt = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        pending = pending?.copy(
            stage = when {
                ok -> Stage.CHECK
                ActivityCompat.shouldShowRequestPermissionRationale(activity, permission) -> Stage.DENIED
                else -> Stage.BLOCKED
            },
        )
    }
    val settings = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        pending = pending?.copy(stage = Stage.CHECK, returned = pending?.stage == Stage.SYSTEM)
    }
    fun system(app: Boolean = false) {
        val intent = if (app) {
            Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:" + activity.packageName),
            )
        } else {
            Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
        }
        pending?.trace?.mark(Event.AUDIO_SETTINGS)
        pending = pending?.copy(stage = if (app) Stage.APP_SETTINGS else Stage.SYSTEM)
        try {
            settings.launch(intent)
        } catch (_: ActivityNotFoundException) {
            fail()
            Toast.makeText(
                activity,
                tr("Einstellungen nicht verfügbar", "Settings unavailable"),
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    pending?.let { request ->
        val address = request.address
        val linked = address.uppercase() in links.orEmpty()
        var revision by remember(address) { mutableIntStateOf(0) }
        DisposableEffect(address) {
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(context: Context, intent: Intent) {
                    if (intent.action == BluetoothAdapter.ACTION_STATE_CHANGED ||
                        intent.getParcelableExtra<BluetoothDevice>(BluetoothDevice.EXTRA_DEVICE)?.address == address
                    ) {
                        revision++
                    }
                }
            }
            ContextCompat.registerReceiver(
                activity,
                receiver,
                IntentFilter().apply {
                    addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
                    addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
                },
                ContextCompat.RECEIVER_EXPORTED,
            )
            onDispose { activity.unregisterReceiver(receiver) }
        }
        if (request.stage == Stage.ACCESS && Build.VERSION.SDK_INT >= 37) {
            DirectAccess(address) { result ->
                if (pending == request) {
                    when (result) {
                        AccessResult.GRANTED -> pending = request.copy(stage = Stage.CHECK)

                        AccessResult.UNAVAILABLE -> pending = request.copy(stage = Stage.UNAVAILABLE)

                        AccessResult.CANCELLED -> {
                            request.trace.mark(Event.CANCELLED)
                            pending = null
                            onCancel()
                        }
                    }
                }
            }
        }
        // Timeout is a ceiling. Successful broadcasts advance immediately.
        LaunchedEffect(request) {
            if (request.stage in setOf(Stage.PAIR, Stage.POWER, Stage.AUDIO)) {
                delay(if (request.stage == Stage.PAIR) 60_000L else 10_000L)
                if (pending == request) {
                    request.trace.mark(Event.AUDIO_TIMEOUT)
                    pending = request.copy(stage = Stage.TIMEOUT)
                }
            }
        }
        LaunchedEffect(request, linked, revision, resumed) {
            if (pending == request && linked && request.stage == Stage.TIMEOUT && resumed == Lifecycle.State.RESUMED) {
                pending = null
                onReady(address)
                return@LaunchedEffect
            }
            if (pending != request || resumed != Lifecycle.State.RESUMED ||
                request.stage !in setOf(Stage.CHECK, Stage.POWER, Stage.PAIR, Stage.AUDIO)
            ) {
                return@LaunchedEffect
            }
            if (request.returned && !linked && request.stage == Stage.CHECK) {
                // Profile broadcasts may follow the activity result on some OEMs.
                delay(650)
                if (pending != request) return@LaunchedEffect
                request.trace.mark(Event.CANCELLED)
                pending = null
                onCancel()
                return@LaunchedEffect
            }
            fun fallback() {
                if (request.returned) {
                    fail()
                } else {
                    system()
                }
            }
            try {
                val adapter = activity.getSystemService(BluetoothManager::class.java)?.adapter
                if (adapter == null || !BluetoothAdapter.checkBluetoothAddress(address)) {
                    fallback()
                    return@LaunchedEffect
                }
                val granted = Build.VERSION.SDK_INT < 31 ||
                    ContextCompat.checkSelfPermission(activity, permission) == PackageManager.PERMISSION_GRANTED
                val device = adapter.getRemoteDevice(address)
                val state = adapter.state
                val bond = if (granted &&
                    state == BluetoothAdapter.STATE_ON
                ) {
                    device.bondState
                } else {
                    BluetoothDevice.ERROR
                }
                if (request.stage == Stage.PAIR && bond == BluetoothDevice.BOND_NONE) {
                    // A rejected bond must never relaunch the system pairing dialog.
                    if (state == BluetoothAdapter.STATE_ON) {
                        fail()
                        Toast.makeText(
                            activity,
                            tr("Kopplung abgebrochen", "Pairing cancelled"),
                            Toast.LENGTH_SHORT,
                        ).show()
                        return@LaunchedEffect
                    }
                }
                when (audioStep(granted, state, bond, linked, Build.VERSION.SDK_INT >= 37)) {
                    AudioStep.PERMISSION -> {
                        if (request.returned) {
                            fail()
                        } else {
                            pending = request.copy(stage = Stage.PERMISSION)
                            permissionPrompt.launch(permission)
                        }
                    }

                    AudioStep.OPEN -> {
                        request.trace.mark(Event.AUDIO_READY)
                        pending = null
                        onReady(address)
                    }

                    AudioStep.SETTINGS -> fallback()

                    AudioStep.WAIT -> pending = request.copy(
                        stage =
                            if (state == BluetoothAdapter.STATE_TURNING_ON) Stage.POWER else Stage.PAIR,
                    )

                    AudioStep.PAIR -> {
                        if (request.returned) {
                            fail()
                        } else if (device.createBond()) {
                            pending = request.copy(stage = Stage.PAIR)
                        } else {
                            fallback()
                        }
                    }

                    AudioStep.DIRECT -> {
                        if (request.stage == Stage.AUDIO) return@LaunchedEffect
                        if (Build.VERSION.SDK_INT < 37 || !activity.hasDirectAccess(address)) {
                            request.trace.mark(Event.NO_ASSOCIATION)
                            pending = request.copy(
                                stage = if (request.requestedAccess) Stage.UNAVAILABLE else Stage.ACCESS,
                                requestedAccess = true,
                            )
                        } else {
                            request.trace.mark(Event.DIRECT_CONNECT)
                            val result = device.connect()
                            request.trace.mark(
                                if (result ==
                                    BluetoothStatusCodes.SUCCESS
                                ) {
                                    Event.ACCEPTED
                                } else {
                                    Event.REJECTED
                                },
                            )
                            when (result) {
                                BluetoothStatusCodes.SUCCESS ->
                                    pending =
                                        request.copy(stage = Stage.AUDIO)

                                BluetoothStatusCodes.ERROR_BLUETOOTH_NOT_ALLOWED ->
                                    pending =
                                        request.copy(stage = Stage.DENIED)

                                BluetoothStatusCodes.ERROR_MISSING_BLUETOOTH_CONNECT_PERMISSION ->
                                    pending = request.copy(stage = Stage.BLOCKED)

                                BluetoothStatusCodes.ERROR_DEVICE_NOT_BONDED -> {
                                    if (device.bondState == BluetoothDevice.BOND_NONE && device.createBond()) {
                                        pending = request.copy(stage = Stage.PAIR)
                                    } else {
                                        pending = request.copy(stage = Stage.REJECTED)
                                    }
                                }

                                else -> pending = request.copy(stage = Stage.REJECTED)
                            }
                        }
                    }
                }
            } catch (_: SecurityException) {
                pending = request.copy(stage = Stage.BLOCKED)
            } catch (_: IllegalStateException) {
                pending = request.copy(stage = Stage.REJECTED)
            } catch (_: UnsupportedOperationException) {
                pending = request.copy(stage = Stage.REJECTED)
            }
        }
        val blocked = request.stage == Stage.BLOCKED
        val prompt = when (request.stage) {
            Stage.BLOCKED -> tr(
                "Bitte „Geräte in der Nähe“ in den App-Berechtigungen erlauben.",
                "Allow Nearby devices in app permissions.",
            )

            Stage.DENIED -> tr(
                "Bluetooth-Zugriff nicht erlaubt. Bitte Berechtigungen und Systemvorgaben prüfen.",
                "Bluetooth access denied. Check permissions and system restrictions.",
            )

            Stage.UNAVAILABLE -> tr(
                "Android hat dieses Gerät nicht für OwlSwitch freigegeben. Du kannst es in den Bluetooth-Einstellungen verbinden.",
                "Android did not grant OwlSwitch access to this device. You can connect it in Bluetooth settings.",
            )

            Stage.REJECTED -> tr(
                "Android hat die Verbindungsanfrage abgelehnt.",
                "Android rejected the connection request.",
            )

            Stage.TIMEOUT -> tr("Keine Audioverbindung bestätigt.", "Audio connection not confirmed.")

            Stage.AUDIO -> tr("Audio wird verbunden …", "Connecting audio …")

            Stage.PAIR -> tr("Kopplung bestätigen …", "Confirm pairing …")

            Stage.POWER -> tr("Bluetooth startet …", "Starting Bluetooth …")

            else -> null
        }
        if (prompt != null && !(request.stage == Stage.AUDIO && onFailed != null)) {
            AlertDialog(
                onDismissRequest = { fail() },
                title = { Text("Bluetooth") },
                text = { Text(prompt) },
                confirmButton = {
                    TextButton(onClick = { system(blocked || request.stage == Stage.DENIED) }) {
                        Text(tr("Einstellungen", "Settings"))
                    }
                },
                dismissButton = { TextButton(onClick = { fail() }) { Text(tr("Schließen", "Close")) } },
            )
        }
    }
    return { address -> if (pending == null) pending = Attempt(address.uppercase()) }
}
