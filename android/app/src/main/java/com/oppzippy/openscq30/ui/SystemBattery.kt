package com.oppzippy.openscq30.ui

import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext

/** Android may report an accessory percentage even when the device protocol only has an opaque level. */
@Composable
internal fun systemBattery(address: String): Int? {
    val context = LocalContext.current
    val state by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
    if (!state.isAtLeast(Lifecycle.State.STARTED)) return null
    return androidx.compose.runtime.key(address) {
        produceState<Int?>(initialValue = null) {
            while (isActive) {
                value = withContext(Dispatchers.IO) {
                    runCatching {
                        val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter
                        val device = adapter?.getRemoteDevice(address) ?: return@runCatching null
                        val level = BluetoothDevice::class.java.getMethod("getBatteryLevel").invoke(device)
                        (level as? Int)?.takeIf { it in 0..100 }
                    }.getOrNull()
                }
                delay(30000)
            }
        }.value
    }
}
