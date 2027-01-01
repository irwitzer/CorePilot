package com.oppzippy.openscq30.features.soundcoredevice

import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// Empty payloads observed on A3118 (00.55) and A31B1 (4.5.6).
// Never send these commands to a generic serial service or a name-based match.
internal object SpeakerLink {
    private val codes = mapOf(
        UUID.fromString("0cf12d31-fac3-4553-bd80-d6832e7b3118") to 0x81,
        UUID.fromString("0cf12d31-fac3-4553-bd80-d6832e7b31b1") to 0x93,
    )
    private val active = ConcurrentHashMap<String, BluetoothSocket>()

    fun register(address: String, uuid: UUID, socket: BluetoothSocket) {
        if (uuid in codes) active[address.uppercase()] = socket
    }

    fun unregister(address: String, socket: BluetoothSocket) {
        active.remove(address.uppercase(), socket)
    }

    fun command(services: List<UUID>): ByteArray? {
        val code = services.distinct().mapNotNull { codes[it] }.singleOrNull() ?: return null
        return byteArrayOf(8, 0xee.toByte(), 0, 0, 0, 1, code.toByte(), 10, 0, (code + 1).toByte())
    }

    @SuppressLint("MissingPermission")
    suspend fun disconnect(context: Context, address: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val device = context.getSystemService(BluetoothManager::class.java).adapter.bondedDevices
                .singleOrNull { it.address.equals(address, true) } ?: return@withContext false
            val services = device.uuids.orEmpty().map { it.uuid }.distinct()
            val frame = command(services) ?: return@withContext false
            val existing = active[address.uppercase()] ?: return@withContext false
            synchronized(existing) { existing.outputStream.write(frame) }
            true
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }
}
