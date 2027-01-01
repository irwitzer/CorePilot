package com.oppzippy.openscq30.ui

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothStatusCodes
import android.companion.CompanionDeviceManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.oppzippy.openscq30.features.soundcoredevice.service.DeviceService
import com.oppzippy.openscq30.lib.bindings.SettingIdValuePair
import com.oppzippy.openscq30.lib.wrapper.toValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

internal data class LinkRequest(
    val address: String,
    val disconnect: Boolean,
    val initial: Set<Int>,
    val openControls: Boolean,
) {
    fun label(error: Boolean) = when {
        error && disconnect -> tr("Trennen fehlgeschlagen", "Disconnect failed")
        error -> tr("Verbindung fehlgeschlagen", "Connection failed")
        disconnect -> tr("Verbindung wird getrennt …", "Disconnecting …")
        else -> tr("Verbindung wird hergestellt …", "Connecting …")
    }
}

internal class BluetoothActions(
    val pending: LinkRequest? = null,
    val failure: LinkRequest? = null,
    val toggle: (String, Boolean, Boolean) -> Unit = { _, _, _ -> },
) {
    fun message(address: String) = pending?.takeIf { it.address == address }?.label(false)
        ?: failure?.takeIf { it.address == address }?.label(true)
}

internal val LocalBluetooth = staticCompositionLocalOf { BluetoothActions() }

@SuppressLint("MissingPermission")
private fun requestDisconnect(context: Context, address: String): Boolean {
    if (Build.VERSION.SDK_INT < 37) return false
    return runCatching {
        val associated = context.getSystemService(CompanionDeviceManager::class.java)?.myAssociations
            ?.any { it.deviceMacAddress?.toString().equals(address, true) } == true
        val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter
        associated && adapter?.getRemoteDevice(address)?.disconnect() == BluetoothStatusCodes.SUCCESS
    }.getOrDefault(false)
}

// Bluetooth aliases and the Multipoint pin are user choices, not proof of identity.
internal fun QuickSources.localPeer(name: String?): String? {
    if (name.isNullOrBlank()) return null
    val id = rawNames.keys.singleOrNull { rawNames[it]?.trim().equals(name.trim(), true) } ?: return null
    return id.takeIf { it in active }
}

@SuppressLint("MissingPermission")
private suspend fun disconnectViaHeadset(context: Context, address: String): Boolean {
    val manager = DeviceService.current.value?.takeIf { !it.demo && it.address.equals(address, true) } ?: return false
    if (!manager.switchLock.tryLock()) return false
    try {
        val prefs = context.getSharedPreferences("pilot", 0)
        val local = context.getSystemService(BluetoothManager::class.java)?.adapter?.name
        val peers = manager.sources(prefs) ?: return false
        val id = peers.localPeer(local) ?: return false
        if (DeviceService.current.value !== manager) return false
        // The driver validates the whole connection snapshot again before sending 0B81.
        val remaining = peers.active.filterNot { it == id }
        manager.device.setSettingValues(listOf(SettingIdValuePair("dualConnectionsDevices", remaining.toValue())))
        return true
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        return false
    } finally {
        manager.switchLock.unlock()
    }
}

/** A single request owns the Android picker and the progress indicator, even across tab changes.
 * A successful API return only means accepted. Confirm the target address before dropping its controls.
 */
@Composable
internal fun rememberBluetoothActions(profiles: ProfileSnapshot, onComplete: (LinkRequest) -> Unit): BluetoothActions {
    val context = LocalContext.current
    val complete by rememberUpdatedState(onComplete)
    var pending by remember { mutableStateOf<LinkRequest?>(null) }
    var failure by remember { mutableStateOf<LinkRequest?>(null) }
    var returned by remember { mutableStateOf(false) }
    var settings by remember { mutableStateOf(false) }
    var offerSettings by remember { mutableStateOf(false) }
    var aclDown by remember { mutableStateOf(false) }
    fun finish(ok: Boolean) {
        val request = pending ?: return
        pending = null
        if (ok) complete(request) else failure = request
    }
    val connect = rememberAudioConnect(
        profiles.reachable,
        cancelled = { pending = null },
        failed = { if (pending?.address.equals(it, true)) finish(false) },
    ) { if (pending?.address.equals(it, true)) finish(true) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        returned = true
    }
    val attempt = pending
    if (attempt != null && attempt.disconnect) {
        DisposableEffect(attempt) {
            val receiver = object : BroadcastReceiver() {
                @Suppress("DEPRECATION")
                @SuppressLint("MissingPermission")
                override fun onReceive(context: Context, intent: Intent) {
                    val device = intent.getParcelableExtra<BluetoothDevice>(BluetoothDevice.EXTRA_DEVICE)
                    if (runCatching { device?.address.equals(attempt.address, true) }.getOrDefault(false)) {
                        aclDown = true
                    }
                }
            }
            ContextCompat.registerReceiver(
                context,
                receiver,
                IntentFilter(BluetoothDevice.ACTION_ACL_DISCONNECTED),
                ContextCompat.RECEIVER_EXPORTED,
            )
            onDispose { context.unregisterReceiver(receiver) }
        }
        LaunchedEffect(attempt) {
            if (!requestDisconnect(context, attempt.address) && !disconnectViaHeadset(context, attempt.address)) {
                // A headset can close the control socket before the media profile reports its loss.
                delay(700)
                if (pending === attempt) offerSettings = true
            }
        }
        if (offerSettings) {
            fun cancel() {
                offerSettings = false
                pending = null
            }
            AlertDialog(
                onDismissRequest = ::cancel,
                title = { Text(tr("Bluetooth trennen", "Disconnect Bluetooth")) },
                text = {
                    Text(
                        tr(
                            "Direktes Trennen ist hier nicht bestätigt. Du kannst das Gerät in Android trennen. Die Kopplung bleibt erhalten.",
                            "Direct disconnection is unconfirmed. Disconnect in Android to keep the pairing.",
                        ),
                    )
                },
                dismissButton = { TextButton(onClick = ::cancel) { Text(tr("Abbrechen", "Cancel")) } },
                confirmButton = {
                    TextButton(onClick = {
                        offerSettings = false
                        settings = true
                        try {
                            picker.launch(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                        } catch (
                            _: RuntimeException,
                        ) {
                            finish(false)
                        }
                    }) { Text(tr("Einstellungen", "Settings")) }
                },
            )
        }
        val lost = profiles.lost(attempt.address, attempt.initial)
        val disconnected = lost || (aclDown && profiles.connected(attempt.address).isEmpty())
        LaunchedEffect(attempt, disconnected, aclDown) {
            if (disconnected) {
                if (!aclDown) delay(300)
                if (pending === attempt) finish(true)
            }
        }
        LaunchedEffect(attempt, settings, returned, offerSettings) {
            if (offerSettings || (settings && !returned)) return@LaunchedEffect
            delay(if (returned) 1600 else 10_000)
            if (pending === attempt) {
                if (returned) pending = null else offerSettings = true
            }
        }
    }
    LaunchedEffect(profiles, failure) {
        failure?.let {
            if (if (it.disconnect) {
                    profiles.lost(
                        it.address,
                        it.initial,
                    )
                } else {
                    it.address in profiles.reachable.orEmpty()
                }
            ) {
                failure = null
            }
        }
    }
    return BluetoothActions(pending, failure) { address, disconnect, openControls ->
        if (pending == null) {
            offerSettings = false
            returned = false
            settings = false
            aclDown = false
            failure = null
            pending = LinkRequest(address, disconnect, profiles.connected(address), openControls)
            if (!disconnect) connect(address)
        }
    }
}

@Composable
internal fun LinkButton(
    address: String,
    connected: Boolean,
    dashboard: Boolean = false,
    opening: Boolean = false,
    callsOnly: Boolean = false,
) {
    val actions = LocalBluetooth.current
    val busy = actions.pending?.address == address
    val error = actions.failure?.takeIf { it.address == address }
    var flash by remember(error) { mutableStateOf(error != null) }
    LaunchedEffect(error) {
        if (flash) {
            delay(1800)
            flash = false
        }
    }
    val label = actions.message(address) ?: if (callsOnly) {
        tr("Nur Telefonie · Bluetooth trennen", "Calls only · Disconnect Bluetooth")
    } else if (connected) {
        tr("Bluetooth trennen", "Disconnect Bluetooth")
    } else {
        tr("Bluetooth verbinden", "Connect Bluetooth")
    }
    IconButton(
        modifier = Modifier.testTag("bluetooth-link").semantics { contentDescription = label },
        enabled = !opening && actions.pending == null,
        onClick = { actions.toggle(address, connected, dashboard) },
    ) {
        Box(Modifier.size(35.dp), contentAlignment = Alignment.Center) {
            Glyph(
                if (connected) "chain" else "unlinked",
                if (flash) {
                    MaterialTheme.colorScheme.error
                } else if (connected) {
                    mint
                } else {
                    dim
                },
                23,
            )
            if (busy) {
                CircularProgressIndicator(Modifier.size(35.dp), color = blue, strokeWidth = 2.dp)
            } else if (flash) {
                CircularProgressIndicator(
                    progress = { 1f },
                    modifier = Modifier.size(35.dp),
                    color = MaterialTheme.colorScheme.error,
                    strokeWidth = 2.dp,
                )
            }
        }
    }
}

@Composable
internal fun linkColor(address: String): Color = when (address) {
    LocalBluetooth.current.failure?.address -> MaterialTheme.colorScheme.error
    LocalBluetooth.current.pending?.address -> Color(0xffe19430)
    else -> mint
}
