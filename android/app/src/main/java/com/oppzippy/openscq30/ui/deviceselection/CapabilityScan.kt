@file:android.annotation.SuppressLint("MissingPermission")
@file:Suppress("DEPRECATION")

package com.oppzippy.openscq30.ui.deviceselection

import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

private const val DEADLINE_MS = 70_000L

/** Only the selected, bonded Android device is queried. No BLE scan or name-based identity merging. */
internal suspend fun inspectAudio(
    context: Context,
    address: String,
    live: Boolean,
    publish: (CapabilityReport) -> Unit,
): CapabilityReport {
    var report = CapabilityReport(timestamp = System.currentTimeMillis())
    fun update(next: CapabilityReport) {
        report = next
        publish(next)
    }
    try {
        val device = withContext(Dispatchers.IO) { remote(context, address) }
            ?: return report.copy(phase = ScanPhase.NO_ACCESS)
        val cache = withContext(Dispatchers.IO) { device.uuids.orEmpty().map { it.uuid }.toSet() }
        update(report.copy(services = cache, phase = ScanPhase.CACHED))
        if (!live || device.bondState != BluetoothDevice.BOND_BONDED) return report.copy(phase = ScanPhase.OFFLINE)
        return withTimeoutOrNull(DEADLINE_MS) {
            val classic = device.type != BluetoothDevice.DEVICE_TYPE_LE
            val le = device.type == BluetoothDevice.DEVICE_TYPE_DUAL || device.type == BluetoothDevice.DEVICE_TYPE_LE
            var complete = true
            if (classic) {
                update(report.copy(phase = ScanPhase.SDP))
                val refreshed = refreshServices(context, device)
                if (refreshed != null) {
                    update(report.copy(services = refreshed, sdp = true))
                } else {
                    complete = false
                }
            }
            if (le && device.bondState == BluetoothDevice.BOND_BONDED) {
                update(report.copy(phase = ScanPhase.GATT))
                val discovered = withContext(Dispatchers.IO) {
                    inspectGatt(context, device) { services, readings, unread ->
                        withContext(Dispatchers.Main.immediate) {
                            update(
                                report.copy(
                                    phase = ScanPhase.READING,
                                    gatt = services,
                                    readings = readings,
                                    unread = unread,
                                ),
                            )
                        }
                    }
                }
                complete = complete && discovered
            }
            report.copy(phase = if (complete && report.unread == 0) ScanPhase.DONE else ScanPhase.PARTIAL)
        } ?: report.copy(phase = ScanPhase.TIMEOUT)
    } catch (e: CancellationException) {
        throw e
    } catch (_: SecurityException) {
        return report.copy(phase = ScanPhase.NO_ACCESS)
    } catch (_: RuntimeException) {
        // Bluetooth can disappear between permission, adapter and binder calls.
        return report.copy(phase = ScanPhase.PARTIAL)
    }
}

private suspend fun refreshServices(context: Context, device: BluetoothDevice): Set<UUID>? {
    val reply = CompletableDeferred<Boolean>()
    val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, intent: Intent) {
            if (intent.action == BluetoothDevice.ACTION_UUID &&
                intent.getParcelableExtra<BluetoothDevice>(BluetoothDevice.EXTRA_DEVICE) == device
            ) {
                reply.complete(!intent.getParcelableArrayExtra(BluetoothDevice.EXTRA_UUID).isNullOrEmpty())
            }
        }
    }
    ContextCompat.registerReceiver(
        context,
        receiver,
        IntentFilter(BluetoothDevice.ACTION_UUID),
        ContextCompat.RECEIVER_EXPORTED,
    )
    return try {
        if (!device.fetchUuidsWithSdp() || withTimeoutOrNull(18_000) { reply.await() } != true) {
            null
        } else {
            device.uuids.orEmpty().map { it.uuid }.toSet().takeIf { it.isNotEmpty() }
        }
    } finally {
        context.unregisterReceiver(receiver)
    }
}

private data class Reply(val characteristic: BluetoothGattCharacteristic, val value: ByteArray?, val status: Int)

private class ReadSession : BluetoothGattCallback() {
    val connected = CompletableDeferred<Boolean>()
    val discovered = CompletableDeferred<Boolean>()
    val replies = Channel<Reply>(1)

    override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
        if (status == BluetoothGatt.GATT_SUCCESS && newState == BluetoothProfile.STATE_CONNECTED) {
            connected.complete(true)
        } else if (status != BluetoothGatt.GATT_SUCCESS || newState == BluetoothProfile.STATE_DISCONNECTED) {
            connected.complete(false)
            discovered.complete(false)
            replies.close()
        }
    }

    override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
        discovered.complete(status == BluetoothGatt.GATT_SUCCESS)
    }

    @Deprecated("Callback for Android 12 and earlier")
    override fun onCharacteristicRead(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic, status: Int) {
        replies.trySend(Reply(characteristic, characteristic.value?.copyOf(), status))
    }

    override fun onCharacteristicRead(
        gatt: BluetoothGatt,
        characteristic: BluetoothGattCharacteristic,
        value: ByteArray,
        status: Int,
    ) {
        replies.trySend(Reply(characteristic, value.copyOf(), status))
    }
}

/** A single in-flight read keeps responses attributable, including devices with two batteries.
 * End the session on timeout rather than treating a late callback as the next answer. */
private suspend fun inspectGatt(
    context: Context,
    device: BluetoothDevice,
    publish: suspend (Set<UUID>, List<Reading>, Int) -> Unit,
): Boolean {
    val session = ReadSession()
    val gatt =
        device.connectGatt(context.applicationContext, false, session, BluetoothDevice.TRANSPORT_LE) ?: return false
    try {
        if (withTimeoutOrNull(12_000) { session.connected.await() } != true) return false
        if (!gatt.discoverServices() || withTimeoutOrNull(10_000) { session.discovered.await() } != true) return false
        val services = gatt.services
        val ids = services.map { it.uuid }.toSet()
        if (ids.isEmpty()) return false
        val values = mutableListOf<Reading>()
        var unread = 0
        suspend fun emit() = publish(ids, values.toList(), unread)
        emit()
        for (field in AudioField.entries) {
            if (field == AudioField.VOLUME) continue
            for (service in services.filter { it.uuid == field.serviceId }) {
                val characteristic = service.getCharacteristic(field.characteristicId) ?: continue
                if (device.bondState != BluetoothDevice.BOND_BONDED) return false
                if (characteristic.properties and BluetoothGattCharacteristic.PROPERTY_READ == 0 ||
                    !gatt.readCharacteristic(characteristic)
                ) {
                    unread++
                    emit()
                    continue
                }
                val reply = withTimeoutOrNull(3_000) { session.replies.receiveCatching().getOrNull() }
                    ?: return false
                if (reply.characteristic !== characteristic) return false
                if (reply.status == BluetoothGatt.GATT_INSUFFICIENT_AUTHENTICATION ||
                    reply.status == BluetoothGatt.GATT_INSUFFICIENT_ENCRYPTION
                ) {
                    return false
                }
                val value = reply.value?.takeIf { reply.status == BluetoothGatt.GATT_SUCCESS }?.let(field::decode)
                if (value == null) unread++ else values += Reading(field, value)
                emit()
            }
        }
        return true
    } finally {
        session.replies.close()
        // Close only our client. Never disconnect Android's media profiles.
        runCatching { gatt.disconnect() }
        runCatching { gatt.close() }
    }
}
