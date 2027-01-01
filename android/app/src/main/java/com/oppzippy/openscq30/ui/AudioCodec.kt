package com.oppzippy.openscq30.ui

import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.onEmpty
import kotlinx.coroutines.isActive

private fun CodecIssue.message() = when (this) {
    CodecIssue.PROFILE -> tr("A2DP-Dienst nicht verfügbar", "A2DP service unavailable")

    CodecIssue.UNLINKED -> tr("Keine A2DP-Verbindung", "No A2DP connection")

    CodecIssue.LE -> tr("LE Audio · A2DP nicht aktiv", "LE Audio · A2DP inactive")

    CodecIssue.PERMISSION -> tr("Berechtigung für Geräte in der Nähe fehlt", "Nearby devices permission required")

    CodecIssue.DENIED -> tr(
        "Zugriff verweigert. Android-Berechtigungen und Gerätezuordnung prüfen.",
        "Access denied. Check Android permissions and device association.",
    )

    CodecIssue.BLOCKED -> tr("Codec-Status nicht zugänglich", "Codec status inaccessible")

    CodecIssue.EMPTY -> tr("Android liefert keinen Codec-Status", "Android returned no codec status")
}

@Composable
internal fun AudioCodec(address: String, compact: Boolean = false, model: String? = null) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val state by lifecycle.currentStateFlow.collectAsState()
    if (Build.VERSION.SDK_INT < 33) {
        if (!compact) Text(tr("A2DP-Codec · Status nicht zugänglich", "A2DP codec · Status inaccessible"))
        return
    }
    if (!state.isAtLeast(Lifecycle.State.STARTED)) return
    var generation by remember(address) { mutableStateOf(0) }
    DisposableEffect(address) {
        val filter = IntentFilter(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED).apply {
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
        }
        // Invalidate pending requests even if the same address reconnects between two polls.
        val receiver = object : BroadcastReceiver() {
            @android.annotation.SuppressLint("MissingPermission")
            override fun onReceive(context: Context, intent: Intent) {
                val device = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                if (device == null || runCatching { device.address }.getOrNull() == address) generation++
            }
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
        onDispose { context.unregisterReceiver(receiver) }
    }
    key(address, generation) {
        CodecPanel(context, address, compact, model)
    }
}

@RequiresApi(33)
@Composable
private fun CodecPanel(context: Context, address: String, compact: Boolean, model: String?) {
    var access by remember { mutableStateOf<CodecAccess?>(null) }
    var reading by remember { mutableStateOf(CodecReading()) }
    var details by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var request by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var result by remember { mutableStateOf<CodecChange?>(null) }
    val lab = pilotPreferences().experiment(LAB_CODEC)
    LaunchedEffect(address) {
        val permission = android.Manifest.permission.BLUETOOTH_CONNECT
        if (ContextCompat.checkSelfPermission(context, permission) != PackageManager.PERMISSION_GRANTED) {
            reading = CodecReading(issue = CodecIssue.PERMISSION)
            return@LaunchedEffect
        }
        val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter
        if (adapter == null) {
            reading = CodecReading(issue = CodecIssue.PROFILE)
            return@LaunchedEffect
        }
        adapter.a2dp(context).catch { emit(null) }.onEmpty { emit(null) }.collectLatest { proxy ->
            access = null
            request = null
            confirm = null
            result = null
            reading = CodecReading(issue = CodecIssue.PROFILE.takeIf { proxy == null })
            if (proxy == null) return@collectLatest
            val session = CodecAccess(proxy, address, context)
            access = session
            while (isActive) {
                val next = session.read()
                if (request == null) {
                    if (next.active != reading.active) result = null
                    reading = next
                }
                if (next.active != confirm?.first || confirm?.second !in next.alternatives) confirm = null
                if (next.issue == CodecIssue.BLOCKED || next.issue == CodecIssue.DENIED) {
                    if (request == null) break
                }
                delay(if (details) 1100 else 3000)
            }
        }
    }
    LaunchedEffect(request, access) {
        val (from, target) = request ?: return@LaunchedEffect
        val session = access ?: return@LaunchedEffect
        result = try {
            session.change(from, target)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            CodecChange.REJECTED
        }
        reading = session.read()
        request = null
    }
    val active = reading.active?.let(reading::label)
    if (compact) {
        if (active != null) {
            androidx.compose.material3.OutlinedButton(onClick = { details = true }) {
                Text(if (lab && reading.alternatives.isNotEmpty()) "$active  ▾" else active)
            }
        }
    } else {
        ActionRow("music", "A2DP", active ?: reading.issue?.message() ?: tr("Unbekannt", "Unknown")) { details = true }
    }
    if (!details) return
    val selected = confirm?.second
    fun close() {
        confirm = null
        details = false
    }
    AlertDialog(
        onDismissRequest = ::close,
        title = { Text("Bluetooth · A2DP") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(tr("Aktiv: ", "Active: ") + (active ?: tr("Unbekannt", "Unknown")))
                reading.issue?.let { Text(it.message()) }
                Text(
                    tr("Aktuell wählbar: ", "Selectable now: ") +
                        (if (reading.selectable.size == 1) tr("nur ", "only ") else "") +
                        reading.selectable.joinToString { reading.label(it) }.ifBlank {
                            tr("Auswahl nicht verfügbar", "List unavailable")
                        },
                )
                documentedCodecs(model)?.let {
                    Text(tr("Herstellerangabe · ", "Manufacturer specification · ") + it)
                }
                if (lab && !reading.writable && reading.active != null && reading.selectable.size > 1) {
                    Text(tr("Android stellt keinen Wechsel bereit.", "Switching unavailable on this connection."))
                }
                if (request != null) {
                    Text(tr("Wechsel wird geprüft …", "Checking new codec …"))
                } else if (lab && selected != null && selected in reading.alternatives) {
                    Text(tr("Kurze Tonunterbrechung möglich.", "Audio may pause briefly."))
                    TextButton(onClick = {
                        request = confirm
                        confirm = null
                        result = null
                    }) { Text(tr("Wechseln zu ", "Switch to ") + reading.label(selected)) }
                } else if (lab) {
                    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        reading.active?.let { current ->
                            (listOf(current) + reading.alternatives).forEach { id ->
                                androidx.compose.material3.FilterChip(
                                    selected = id == current,
                                    onClick = { if (id != current) confirm = current to id },
                                    label = { Text(reading.label(id)) },
                                )
                            }
                        }
                    }
                    result?.let {
                        Text(
                            when (it) {
                                CodecChange.STALE -> tr("Verbindung geändert", "Connection changed")
                                CodecChange.CONFIRMED -> tr("Wechsel bestätigt", "Switch confirmed")
                                CodecChange.TIMEOUT -> tr("Keine Bestätigung", "Timed out")
                                CodecChange.UNAVAILABLE -> tr("Status nicht mehr lesbar", "Status unavailable")
                                CodecChange.REJECTED -> tr("Wechsel nicht zugelassen", "Switch denied")
                                CodecChange.REVERTED -> tr("Codec zurückgewechselt", "Codec reverted")
                            },
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = ::close) { Text(tr("Schließen", "Close")) } },
    )
}
