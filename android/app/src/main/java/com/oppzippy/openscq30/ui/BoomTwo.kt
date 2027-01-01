@file:Suppress("DEPRECATION")
@file:android.annotation.SuppressLint("MissingPermission")

package com.oppzippy.openscq30.ui

import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.BluetoothSocket
import android.content.Context
import java.io.DataInputStream
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

internal fun isBoomTwo(name: String?) = name?.trim().equals("UE BOOM 2", ignoreCase = true)

internal data class BoomReading(val awake: Boolean, val battery: Int?, val firmware: String?)

private fun standard(short: String) = UUID.fromString("0000$short-0000-1000-8000-00805f9b34fb")

internal class BoomTwo(context: Context, private val address: String) {
    private val app = context.applicationContext

    private fun paired(): BluetoothDevice = app.getSystemService(BluetoothManager::class.java).adapter
        .bondedDevices.first { it.address.equals(address, true) && isBoomTwo(it.name) }

    private suspend fun <T> request(block: suspend () -> T): T? = withContext(Dispatchers.IO) {
        try {
            withTimeoutOrNull(11000) { block() }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    suspend fun power(target: Boolean? = null): BoomReading? = request {
        val events = Channel<ByteArray>(Channel.UNLIMITED)
        val callback = object : BluetoothGattCallback() {
            private fun complete(status: Int, bytes: ByteArray = byteArrayOf()) {
                if (status == 0) events.trySend(bytes) else events.close()
            }

            override fun onConnectionStateChange(g: BluetoothGatt, status: Int, state: Int) {
                if (state == BluetoothProfile.STATE_CONNECTED) complete(status) else events.close()
            }

            override fun onServicesDiscovered(g: BluetoothGatt, status: Int) = complete(status)

            override fun onCharacteristicRead(g: BluetoothGatt, c: BluetoothGattCharacteristic, status: Int) =
                complete(status, c.value?.clone() ?: byteArrayOf())

            override fun onCharacteristicWrite(g: BluetoothGatt, c: BluetoothGattCharacteristic, status: Int) =
                complete(status)
        }
        val link = checkNotNull(paired().connectGatt(app, false, callback, BluetoothDevice.TRANSPORT_LE))
        try {
            events.receive()
            check(link.discoverServices())
            events.receive()
            val service = checkNotNull(link.getService(standard("61fe")))
            suspend fun read(c: BluetoothGattCharacteristic): ByteArray {
                check(link.readCharacteristic(c))
                return events.receive()
            }
            val state = checkNotNull(service.getCharacteristic(UUID.fromString("4356a21c-a599-4b94-a1c8-4b91fca02a9a")))
            var awake = read(state).single().toInt() != 0
            if (target != null && target != awake) {
                val control =
                    checkNotNull(service.getCharacteristic(UUID.fromString("c6d6dc0d-07f5-47ef-9b59-630622b01fd3")))
                control.writeType = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
                control.value = byteArrayOf(0, 0, 0, 0, 0, 0, if (target) 1 else 2)
                check(link.writeCharacteristic(control))
                events.receive()
                for (attempt in 1..5) {
                    delay(600)
                    awake = read(state).single().toInt() != 0
                    if (awake == target) break
                }
                check(awake == target)
            }
            suspend fun optional(id: String) =
                link.services.firstNotNullOfOrNull { it.getCharacteristic(standard(id)) }?.let { read(it) }
            val battery = optional("2a19")?.singleOrNull()?.toInt()?.takeIf { it in 0..100 }
            val version = optional("2a28")?.takeIf {
                it.size >= 3
            }?.take(3)?.joinToString(".") { (it.toInt() and 255).toString() }
            BoomReading(awake, battery, version)
        } finally {
            events.close()
            try {
                link.disconnect()
            } finally {
                link.close()
            }
        }
    }

    // The serial channel carries a one-byte length followed by a big-endian command and its payload.
    private suspend fun <T> serial(block: suspend (BluetoothSocket, DataInputStream) -> T): T? = request {
        val socket = paired().createRfcommSocketToServiceRecord(standard("1101"))
        withContext(Dispatchers.IO) {
            // Closing the socket interrupts blocking RFCOMM connect/read on cancellation.
            val watchdog = launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
                try {
                    delay(6500)
                } finally {
                    runCatching { socket.close() }
                }
            }
            try {
                socket.connect()
                block(socket, DataInputStream(socket.inputStream))
            } finally {
                watchdog.cancel()
            }
        }
    }

    private fun DataInputStream.response(expected: Int, sub: Int? = null): ByteArray {
        repeat(12) {
            val length = readUnsignedByte()
            require(length >= 2)
            val code = readUnsignedShort()
            val body = ByteArray(length - 2)
            readFully(body)
            if (code == expected && (sub == null || body.firstOrNull()?.toInt() == sub)) return body
        }
        error("No matching speaker response")
    }

    suspend fun preset(target: Int? = null): Int? = serial { socket, input ->
        fun query(): Int {
            socket.outputStream.write(byteArrayOf(2, 1, 119))
            return input.response(376).single().toInt().also { check(it in 0..3) }
        }
        val current = query()
        if (target == null || current == target) {
            current
        } else {
            require(target in 0..3)
            socket.outputStream.write(byteArrayOf(3, 1, 121, target.toByte()))
            delay(350)
            query().also { check(it == target) }
        }
    }

    // Return the estimated wall-clock time, zero when off. Never overwrite another controller's change.
    suspend fun alarm(target: Long? = null, expected: Long? = null): Long? = serial { socket, input ->
        fun query(): Long {
            socket.outputStream.write(byteArrayOf(3, 1, 126, 1))
            val remaining = BoomAlarm.remaining(input.response(383, 1))
            return if (remaining == 0L) 0L else System.currentTimeMillis() + remaining
        }
        val current = query()
        if (target == null) return@serial current
        check(expected != null && BoomAlarm.matches(expected, current))
        socket.outputStream.write(byteArrayOf(3, 1, 126, 7))
        check(input.response(383, 7).contentEquals(byteArrayOf(7, 0, 0)))
        val millis = if (target == 0L) 0L else target - System.currentTimeMillis()
        socket.outputStream.write(BoomAlarm.command(millis.also { check(target == 0L || it > 0) }))
        check(input.response(0).contentEquals(byteArrayOf(1, -128, 0)))
        query().also { check(BoomAlarm.matches(target, it)) }
    }
}
