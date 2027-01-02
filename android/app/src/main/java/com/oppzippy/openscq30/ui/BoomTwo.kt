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
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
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

    private companion object {
        val powerLock = kotlinx.coroutines.sync.Mutex()

        // Controls and Sound can overlap briefly during the tab animation.
        val serialLock = kotlinx.coroutines.sync.Mutex()
    }

    suspend fun changePower(target: Boolean?, onWake: () -> Unit = {}): BoomReading? = powerLock.withLock {
        val first = exchangePower(target, onWake)
        if (target == null || first?.awake == target) return@withLock first
        // Changing audio profiles can drop GATT. Retry the read, never the command.
        delay(2400)
        exchangePower(null)
    }

    suspend fun power(): BoomReading? = changePower(null)

    private suspend fun exchangePower(target: Boolean?, onWake: () -> Unit = {}): BoomReading? = request {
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
            if (target == true && awake) withContext(Dispatchers.Main.immediate) { onWake() }
            if (target != null && target != awake) {
                val control =
                    checkNotNull(service.getCharacteristic(UUID.fromString("c6d6dc0d-07f5-47ef-9b59-630622b01fd3")))
                control.writeType = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
                control.value = byteArrayOf(0, 0, 0, 0, 0, 0, if (target) 1 else 2)
                check(link.writeCharacteristic(control))
                // Start Classic Bluetooth as soon as the wake write is queued. The
                // independent GATT readback below remains the only power confirmation.
                if (target) withContext(Dispatchers.Main.immediate) { onWake() }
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
    private suspend fun <T> serial(timeoutMs: Long = 6500, block: suspend (BluetoothSocket, DataInputStream) -> T): T? =
        serialLock.withLock {
            request {
                val socket = paired().createRfcommSocketToServiceRecord(standard("1101"))
                withContext(Dispatchers.IO) {
                    // Closing the socket interrupts blocking RFCOMM connect/read on cancellation.
                    val watchdog = launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
                        try {
                            delay(timeoutMs)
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

    private class AlarmPort(val socket: BluetoothSocket, val input: DataInputStream) {
        fun send(code: Int, vararg bytes: Int) {
            socket.outputStream.write(
                byteArrayOf((bytes.size + 2).toByte(), (code shr 8).toByte(), code.toByte()) +
                    ByteArray(bytes.size) { bytes[it].toByte() },
            )
        }
    }

    private suspend fun AlarmPort.query(): SpeakerAlarm {
        suspend fun field(id: Int): ByteArray {
            send(382, id)
            val result = input.response(383, id)
            send(0, 1, 127, 0)
            // Firmware 2.4.7 can drop a request sent immediately after the response ACK.
            delay(180)
            return result
        }
        val repeat = field(7)
        val volume = field(10)
        val time = field(1)
        return BoomAlarm.decode(time, repeat, volume, System.currentTimeMillis())
    }

    private suspend fun AlarmPort.confirm(code: Int) {
        check(input.response(0).contentEquals(byteArrayOf((code shr 8).toByte(), code.toByte(), 0)))
        delay(80)
    }

    suspend fun alarm(target: SpeakerAlarm? = null, expected: SpeakerAlarm? = null): SpeakerAlarm? =
        serial { socket, input ->
            with(AlarmPort(socket, input)) {
                val current = query()
                if (target == null) return@serial current
                check(expected != null && expected.matches(current))
                require(target.mask in listOf(0, 31, 127) && target.index in 0..6)
                require(target.at == 0L || target.at - System.currentTimeMillis() in 65000L..BoomAlarm.DAY * 4)
                if (current.volume != target.volume) {
                    require(target.volume in 1..31)
                    send(384, 10, target.volume)
                    confirm(384)
                }
                if (current.mask != target.mask || current.index != target.index) {
                    send(384, 7, target.mask, target.index)
                    confirm(384)
                }
                if (!BoomAlarm.matches(current.at, target.at)) {
                    val millis = if (target.at == 0L) 0L else target.at - System.currentTimeMillis()
                    check(target.at == 0L || millis > 0L)
                    socket.outputStream.write(BoomAlarm.command(millis))
                    confirm(384)
                }
                query().also { check(target.matches(it)) }
            }
        }

    // A real ringing report, not a local clock alone, authorises one request to the last player.
    suspend fun startAlarmMusic(ready: () -> Boolean, onPlay: () -> Unit): Boolean? = serial(4500) { socket, input ->
        with(AlarmPort(socket, input)) {
            send(382, 1)
            val state = input.response(383, 1)
            send(0, 1, 127, 0)
            delay(180)
            if (!BoomAlarm.ringing(state) || !ready()) return@serial false
            send(384, 5, 0)
            confirm(384)
            if (!ready()) return@serial false
            onPlay()
            send(391, 1)
            confirm(391)
            true
        }
    }

    suspend fun stopAlarmMusic(pause: Boolean) = serial(4500) { socket, input ->
        with(AlarmPort(socket, input)) {
            send(384, 3, 0)
            confirm(384)
            if (pause) {
                send(391, 2)
                confirm(391)
            }
        }
    }

    suspend fun preview(level: Int, stop: Deferred<Unit>): Boolean? = serial(10500) { socket, input ->
        require(level in 1..31)
        val audio = app.getSystemService(android.media.AudioManager::class.java)
        check(!audio.isMusicActive && audio.mode == android.media.AudioManager.MODE_NORMAL)
        with(AlarmPort(socket, input)) {
            send(398)
            val previous = input.response(399).single().toInt()
            require(previous in 0..31)
            delay(100)
            var started = false
            try {
                if (stop.isCompleted) return@serial true
                send(397, level)
                confirm(397)
                if (!stop.isCompleted && !audio.isMusicActive) {
                    started = true
                    send(391, 1)
                    confirm(391)
                    withTimeoutOrNull(6000) { stop.await() }
                }
            } finally {
                withContext(NonCancellable) {
                    try {
                        if (started) {
                            send(391, 2)
                            confirm(391)
                            delay(300)
                        }
                    } finally {
                        send(397, previous)
                        confirm(397)
                    }
                }
            }
            true
        }
    }
}
