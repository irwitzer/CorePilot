package com.oppzippy.openscq30.ui.deviceselection

import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.oppzippy.openscq30.lib.bindings.deviceModels
import com.oppzippy.openscq30.lib.bindings.translateDeviceModel
import com.oppzippy.openscq30.lib.wrapper.ConnectionDescriptor

// Called only inside the Bluetooth permission gate. A paired device is not
// necessarily connected. Use the public A2DP profile and leave ambiguous names alone.
@SuppressLint("MissingPermission")
@Composable
internal fun connectedAudio(refresh: Int): List<ConnectionDescriptor> {
    val context = LocalContext.current.applicationContext
    var devices by remember(refresh) { mutableStateOf(emptyList<ConnectionDescriptor>()) }
    DisposableEffect(context, refresh) {
        val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter
        var disposed = false
        val listener = object : BluetoothProfile.ServiceListener {
            override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
                try {
                    if (!disposed) {
                        devices = proxy.connectedDevices.map {
                            ConnectionDescriptor(it.name ?: "Bluetooth", it.address)
                        }
                    }
                } catch (_: SecurityException) {
                    devices = emptyList()
                } finally {
                    adapter?.closeProfileProxy(profile, proxy)
                }
            }
            override fun onServiceDisconnected(profile: Int) {
                if (!disposed) devices = emptyList()
            }
        }
        try {
            adapter?.getProfileProxy(context, listener, BluetoothProfile.A2DP)
        } catch (_: SecurityException) {
            devices = emptyList()
        }
        onDispose { disposed = true }
    }
    return devices
}

internal fun matchedModel(name: String): String? {
    fun normalized(text: String) = text.lowercase().filter { it.isLetterOrDigit() }.removePrefix("soundcore")
    val needle = normalized(name)
    return deviceModels().singleOrNull { normalized(translateDeviceModel(it)) == needle || normalized(it) == needle }
}
