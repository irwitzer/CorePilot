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
import android.os.ParcelUuid
import androidx.core.content.ContextCompat
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

private const val DEADLINE_MS = 70_000L

/** One deadline includes adapter lookup, cached UUIDs and the full radio session.
 * The latest partial result survives a timeout, but cancellation belongs to the caller. */
internal class StandardCheck(private val publish: suspend (CapabilityReport) -> Unit) {
    var report = CapabilityReport(timestamp = System.currentTimeMillis())
        private set

    suspend fun update(next: CapabilityReport) {
        currentCoroutineContext().ensureActive()
        report = next
        publish(next)
    }

    suspend fun run(scan: suspend StandardCheck.() -> ScanPhase): CapabilityReport {
        val phase = try {
            withTimeoutOrNull(DEADLINE_MS) { scan() } ?: ScanPhase.TIMEOUT
        } catch (e: CancellationException) {
            throw e
        } catch (_: SecurityException) {
            ScanPhase.NO_ACCESS
        } catch (_: RuntimeException) {
            // Bluetooth may disappear between permission, adapter and binder calls.
            ScanPhase.PARTIAL
        }
        return report.copy(phase = phase)
    }
}

/** Only the selected, bonded Android device is queried. No BLE scan or name-based identity merging. */
internal suspend fun inspectAudio(
    context: Context,
    address: String,
    live: Boolean,
    publish: (CapabilityReport) -> Unit,
): CapabilityReport = StandardCheck { next ->
    withContext(Dispatchers.Main.immediate) { publish(next) }
}.run {
    withContext(Dispatchers.IO) {
        val device = remote(context, address) ?: return@withContext ScanPhase.NO_ACCESS
        val cache = device.uuids.orEmpty().map { it.uuid }.toSet()
        update(report.copy(services = cache, phase = ScanPhase.CACHED))
        if (!live || device.bondState != BluetoothDevice.BOND_BONDED) return@withContext ScanPhase.OFFLINE
        val type = device.type
        val classic = type != BluetoothDevice.DEVICE_TYPE_LE
        val le = type == BluetoothDevice.DEVICE_TYPE_DUAL || type == BluetoothDevice.DEVICE_TYPE_LE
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
        if (le) {
            if (device.bondState != BluetoothDevice.BOND_BONDED) return@withContext ScanPhase.OFFLINE
            update(report.copy(phase = ScanPhase.GATT))
            val discovered = inspectGatt(context, device) { services, readings, unread ->
                update(report.copy(phase = ScanPhase.READING, gatt = services, readings = readings, unread = unread))
            }
            complete = complete && discovered
        }
        if (complete && report.unread == 0) ScanPhase.DONE else ScanPhase.PARTIAL
    }
}

private suspend fun refreshServices(context: Context, device: BluetoothDevice): Set<UUID>? {
    val reply = CompletableDeferred<Set<UUID>?>()
    val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, intent: Intent) {
            if (intent.action == BluetoothDevice.ACTION_UUID &&
                intent.getParcelableExtra<BluetoothDevice>(BluetoothDevice.EXTRA_DEVICE) == device
            ) {
                // Read the result of this refresh, not a second, possibly stale adapter cache.
                val ids = intent.getParcelableArrayExtra(BluetoothDevice.EXTRA_UUID)
                    ?.filterIsInstance<ParcelUuid>()?.map { it.uuid }?.toSet()
                reply.complete(ids?.takeIf { it.isNotEmpty() })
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
        currentCoroutineContext().ensureActive()
        if (device.fetchUuidsWithSdp()) withTimeoutOrNull(18_000) { reply.await() } else null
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
    currentCoroutineContext().ensureActive()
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
            for (service in services.filter { it.uuid == field.serviceId }) {
                currentCoroutineContext().ensureActive()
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
