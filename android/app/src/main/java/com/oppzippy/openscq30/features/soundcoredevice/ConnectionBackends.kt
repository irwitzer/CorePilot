package com.oppzippy.openscq30.features.soundcoredevice

import android.Manifest
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.ActivityCompat
import com.oppzippy.openscq30.R
import com.oppzippy.openscq30.features.soundcoredevice.ConnectionTrace.Event
import com.oppzippy.openscq30.lib.bindings.AndroidException
import com.oppzippy.openscq30.lib.bindings.AndroidRfcommConnectionBackend
import com.oppzippy.openscq30.lib.bindings.AndroidRfcommConnectionWriter
import com.oppzippy.openscq30.lib.bindings.ConnectionException
import com.oppzippy.openscq30.lib.bindings.MacAddr6
import com.oppzippy.openscq30.lib.bindings.ManualConnectionBackends
import com.oppzippy.openscq30.lib.bindings.ManualRfcommConnection
import com.oppzippy.openscq30.lib.bindings.ManualRfcommConnectionBox
import com.oppzippy.openscq30.lib.bindings.RfcommServiceSelectionStrategy
import com.oppzippy.openscq30.lib.wrapper.ConnectionDescriptor
import com.oppzippy.openscq30.lib.wrapper.ConnectionStatus
import java.io.Closeable
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

internal fun connectionBackends(
    context: Context,
    coroutineScope: CoroutineScope,
    trace: ConnectionTrace = ConnectionTrace(),
    switching: Boolean = false,
    explicit: Boolean = false,
): ManualConnectionBackends = ManualConnectionBackends(
    rfcomm = AndroidRfcommConnectionBackendImpl(context, coroutineScope, trace, switching, explicit),
)

internal class AndroidRfcommConnectionBackendImpl(
    private val context: Context,
    private val coroutineScope: CoroutineScope,
    private val trace: ConnectionTrace = ConnectionTrace(),
    private val switching: Boolean = false,
    private val explicit: Boolean = false,
) : AndroidRfcommConnectionBackend {
    companion object {
        private const val TAG = "AndroidRfcommConnectionBackendImpl"
    }

    override suspend fun devices(): List<ConnectionDescriptor> {
        try {
            val bluetoothManager: BluetoothManager? = context.getSystemService(BluetoothManager::class.java)
            if (bluetoothManager == null) {
                Log.e(TAG, "BluetoothManager is null. Does the system not support bluetooth?")
                return emptyList()
            }

            if (
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                ActivityCompat.checkSelfPermission(
                    context,
                    Manifest.permission.BLUETOOTH_CONNECT,
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                Log.e(TAG, "Missing BLUETOOTH_CONNECT permission")
                return emptyList()
            }

            if (
                Build.VERSION.SDK_INT in Build.VERSION_CODES.Q..Build.VERSION_CODES.R &&
                ActivityCompat.checkSelfPermission(
                    context,
                    Manifest.permission.ACCESS_FINE_LOCATION,
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                Log.e(TAG, "Missing ACCESS_FINE_LOCATION permission on Android 10-11")
                return emptyList()
            }

            val bondedDevices: Set<BluetoothDevice>? = bluetoothManager.adapter?.bondedDevices
            if (bondedDevices == null) {
                Log.e(TAG, "bondedDevices is null, see preceding error message from bluetooth adapter")
                return emptyList()
            }

            return bondedDevices.map {
                val name: String? = it.name
                if (name == null) {
                    Log.w(TAG, "bonded device has no name")
                }
                ConnectionDescriptor(
                    name = name ?: context.getString(R.string.unknown),
                    macAddress = it.address,
                )
            }
        } catch (ex: CancellationException) {
            throw ex
        } catch (ex: Exception) {
            throw AndroidException.Other(ex.stackTraceToString())
        }
    }

    override suspend fun connect(
        macAddress: MacAddr6,
        serviceSelectionStrategy: RfcommServiceSelectionStrategy,
        outputBox: ManualRfcommConnectionBox,
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            ActivityCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            trace.mark(Event.NO_PERMISSION)
            Log.e(TAG, "Missing BLUETOOTH_CONNECT permission")
            return
        }

        if (Build.VERSION.SDK_INT in Build.VERSION_CODES.Q..Build.VERSION_CODES.R &&
            ActivityCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            trace.mark(Event.NO_PERMISSION)
            Log.e(TAG, "Missing ACCESS_FINE_LOCATION permission on Android 10-11")
            return
        }

        val bluetoothManager: BluetoothManager? = context.getSystemService(BluetoothManager::class.java)
        if (bluetoothManager == null) {
            trace.mark(Event.NO_ADAPTER)
            Log.e(TAG, "BluetoothManager is null. Does the system not support bluetooth?")
            return
        }

        val bondedDevices: Set<BluetoothDevice>? = bluetoothManager.adapter?.bondedDevices
        if (bondedDevices == null) {
            trace.mark(Event.NO_ADAPTER)
            Log.e(TAG, "bondedDevices is null, see preceding error message from bluetooth adapter")
            return
        }
        val device = bondedDevices.find { it.address == macAddress }
        if (device == null) {
            trace.mark(Event.NOT_PAIRED)
            return
        }

        val uuid = when (serviceSelectionStrategy) {
            is RfcommServiceSelectionStrategy.Constant -> serviceSelectionStrategy.uuid

            is RfcommServiceSelectionStrategy.Dynamic -> {
                val uuids = device.uuids?.map { it.uuid }
                if (uuids == null) {
                    trace.mark(Event.NO_SERVICE)
                    return
                }
                serviceSelectionStrategy.selectService.select(uuids)
            }
        }

        val socket = try {
            dialControlSocket(
                switching,
                create = { device.createRfcommSocketToServiceRecord(uuid) },
                onRetry = { trace.mark(Event.SOCKET_RETRY) },
                explicit = explicit,
            ) { channel ->
                // BluetoothSocket.connect blocks. Closing the socket interrupts a cancelled dial.
                withContext(Dispatchers.IO) {
                    suspendCancellableCoroutine<Unit> { continuation ->
                        continuation.invokeOnCancellation { channel.closeQuietly() }
                        continuation.resumeWith(runCatching { channel.connect() })
                    }
                }
            }
        } catch (_: IOException) {
            trace.mark(Event.SOCKET_ERROR)
            throw AndroidException.Other("RFCOMM connect failed")
        }

        SpeakerLink.register(device.address, uuid, socket)
        trace.mark(Event.SOCKET_OPEN)
        lateinit var connection: ManualRfcommConnection
        connection = ManualRfcommConnection(
            AndroidRfcommConnectionWriterImpl(socket, trace) { connection.setConnectionStatus(it) },
        )
        outputBox.set(connection)
        coroutineScope.launch(Dispatchers.IO) {
            try {
                val input = socket.inputStream
                // Reuse the scratch space, but pass an owned copy across the native boundary.
                val buffer = ByteArray(1000)
                while (isActive) {
                    val count = input.read(buffer)
                    if (count < 0) {
                        trace.mark(Event.END_OF_STREAM)
                        break
                    }
                    if (count > 0) connection.addInboundPacket(buffer.copyOf(count))
                }
            } catch (_: IOException) {
                trace.mark(Event.READ_ERROR)
            } catch (_: ConnectionException) {
                trace.mark(Event.END_OF_STREAM)
            } finally {
                SpeakerLink.unregister(device.address, socket)
                socket.closeQuietly()
                connection.setConnectionStatus(ConnectionStatus.Disconnected)
            }
        }
    }
}

/**
 * A cancelled RFCOMM dial can briefly occupy the Android stack. When browsing
 * connected products, allow one fresh socket after a short cooldown. Keep the
 * first attempt bounded even if Android never returns. Never retry a write or a model command.
 */
internal suspend fun <T : Closeable> dialControlSocket(
    switching: Boolean,
    create: () -> T,
    onRetry: () -> Unit,
    explicit: Boolean = false,
    connect: suspend (T) -> Unit,
): T {
    // A competing local session can finish closing just after the first failed open.
    // Retry an explicit user request once. An open socket with no device reply is
    // a different failure and must never trigger replay of a device command.
    var retry = switching || explicit
    while (true) {
        currentCoroutineContext().ensureActive()
        val socket = create()
        var opened = false
        try {
            val timeoutMs = when {
                explicit -> 6000L
                switching -> 4000L
                else -> 12000L
            }
            withTimeoutOrNull(timeoutMs) { connect(socket) } ?: throw IOException("RFCOMM dial timed out")
            currentCoroutineContext().ensureActive()
            opened = true
            return socket
        } catch (error: IOException) {
            currentCoroutineContext().ensureActive()
            if (!retry) throw error
        } finally {
            if (!opened) socket.closeQuietly()
        }
        retry = false
        delay(250)
        onRetry()
    }
}

private fun Closeable.closeQuietly() {
    try {
        close()
    } catch (_: IOException) {
        Log.w("OwlSwitchSocket", "Socket close failed")
    }
}

internal class AndroidRfcommConnectionWriterImpl(
    private val socket: BluetoothSocket,
    private val trace: ConnectionTrace,
    private val setConnectionStatus: (ConnectionStatus) -> Unit,
) : AndroidRfcommConnectionWriter {
    override suspend fun write(data: ByteArray) {
        withContext(Dispatchers.IO) {
            try {
                synchronized(socket) { socket.outputStream.write(data) }
            } catch (_: IOException) {
                trace.mark(Event.WRITE_ERROR)
                setConnectionStatus(ConnectionStatus.Disconnected)
                socket.closeQuietly()
                throw AndroidException.Other("RFCOMM write failed")
            }
        }
    }

    override fun closeSocket() = socket.closeQuietly()
}
