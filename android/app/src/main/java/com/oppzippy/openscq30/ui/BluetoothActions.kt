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
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.oppzippy.openscq30.features.soundcoredevice.SpeakerLink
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
    val speakerWide: Boolean = false,
    val mediaOnly: Boolean = false,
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
    val settingsShortcut: (() -> Unit)? = null,
    val disconnectSpeaker: (String) -> Unit = {},
    val requestMedia: (String) -> Unit = {},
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
    val manager =
        DeviceService.sessions.value[address]?.takeIf { !it.demo && it.address.equals(address, true) } ?: return false
    if (!manager.switchLock.tryLock()) return false
    try {
        val prefs = context.getSharedPreferences("pilot", 0)
        val local = context.getSystemService(BluetoothManager::class.java)?.adapter?.name
        val peers = manager.sources(prefs) ?: return false
        val id = peers.localPeer(local) ?: return false
        if (DeviceService.sessions.value[address] !== manager) return false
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
    // A power or control button must never take the user to Android settings.
    // Wait for the actual media profile, not just a successful API return or an HFP link.
    val latest by rememberUpdatedState(profiles)
    if (attempt?.mediaOnly == true) {
        LaunchedEffect(attempt) {
            val linked = awaitMediaLink(
                connected = { attempt.address.uppercase() in latest.media.orEmpty() },
                request = { requestMediaDirect(context, attempt.address) },
            )
            if (pending === attempt) {
                finish(linked)
                if (!linked) {
                    android.widget.Toast.makeText(
                        context,
                        tr(
                            "Audio nicht verbunden. Zum Verbinden auf die Kette tippen.",
                            "Audio not connected. Tap the link to connect.",
                        ),
                        android.widget.Toast.LENGTH_SHORT,
                    ).show()
                }
            }
        }
    }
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
        fun openBluetoothSettings() {
            if (pending !== attempt || settings) return
            settings = true
            try {
                picker.launch(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
            } catch (_: RuntimeException) {
                finish(false)
            }
        }
        LaunchedEffect(attempt) {
            if (attempt.speakerWide) {
                if (!SpeakerLink.disconnect(context, attempt.address)) finish(false)
            } else if (!requestDisconnect(context, attempt.address) &&
                !disconnectViaHeadset(context, attempt.address)
            ) {
                openBluetoothSettings()
            }
        }
        val lost = profiles.lost(attempt.address, attempt.initial)
        val disconnected = lost || (aclDown && profiles.connected(attempt.address).isEmpty())
        LaunchedEffect(attempt, disconnected, aclDown) {
            if (disconnected) {
                if (!aclDown) delay(300)
                if (pending === attempt) finish(true)
            }
        }
        LaunchedEffect(attempt, settings, returned) {
            if (settings && !returned) return@LaunchedEffect
            delay(if (returned) 900 else 5_000)
            if (pending === attempt) {
                when {
                    attempt.speakerWide -> finish(false)
                    returned -> pending = null
                    else -> openBluetoothSettings()
                }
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
                } else if (it.mediaOnly) {
                    it.address.uppercase() in profiles.media.orEmpty()
                } else {
                    it.address in profiles.reachable.orEmpty()
                }
            ) {
                failure = null
            }
        }
    }
    fun start(address: String, disconnect: Boolean, openControls: Boolean, speakerWide: Boolean = false) {
        if (pending == null) {
            returned = false
            settings = false
            aclDown = false
            failure = null
            pending = LinkRequest(address, disconnect, profiles.connected(address), openControls, speakerWide)
            if (!disconnect) connect(address)
        }
    }
    return BluetoothActions(
        pending,
        failure,
        disconnectSpeaker = { start(it, true, true, true) },
        requestMedia = { address ->
            if (pending == null && address.uppercase() !in latest.media.orEmpty()) {
                failure = null
                pending = LinkRequest(address, false, emptySet(), false, mediaOnly = true)
            }
        },
    ) { address, disconnect, openControls ->
        start(address, disconnect, openControls)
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
    val context = LocalContext.current
    val drag = LocalDeviceDrag.current
    DisposableEffect(drag, address) {
        onDispose { drag?.shortcuts?.remove(address) }
    }
    val canToggle = !opening && actions.pending == null
    Box(
        modifier = Modifier.size(48.dp).clip(CircleShape).testTag("bluetooth-link")
            .onGloballyPositioned { drag?.shortcuts?.put(address, it) }
            .semantics {
                contentDescription = label
                if (!canToggle) disabled()
            }
            .combinedClickable(
                role = Role.Button,
                onLongClickLabel = tr("Bluetooth-Einstellungen öffnen", "Open Bluetooth settings"),
                onLongClick = actions.settingsShortcut ?: {
                    try {
                        context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                    } catch (_: android.content.ActivityNotFoundException) {
                        runCatching { context.startActivity(Intent(Settings.ACTION_SETTINGS)) }
                        Unit
                    }
                },
                onClick = { if (canToggle) actions.toggle(address, connected, dashboard) },
            ),
        contentAlignment = Alignment.Center,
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

// Allow a waking speaker to reconnect by itself first. A rejected request is retried
// once, never an accepted request. No implicit pairing or output selection.
internal suspend fun awaitMediaLink(connected: () -> Boolean, request: suspend () -> Boolean): Boolean {
    var accepted = false
    repeat(40) { tick ->
        if (connected()) return true
        if (!accepted && (tick == 4 || tick == 16)) accepted = request()
        delay(250)
    }
    return connected()
}

@SuppressLint("MissingPermission")
private suspend fun requestMediaDirect(context: Context, address: String): Boolean =
    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        if (Build.VERSION.SDK_INT < 37) return@withContext false
        runCatching {
            val associated = context.getSystemService(CompanionDeviceManager::class.java)?.myAssociations
                ?.any { it.deviceMacAddress?.toString().equals(address, true) } == true
            val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter
            val device = adapter?.getRemoteDevice(address)
            associated && device?.bondState == BluetoothDevice.BOND_BONDED &&
                device.connect() == BluetoothStatusCodes.SUCCESS
        }.getOrDefault(false)
    }
