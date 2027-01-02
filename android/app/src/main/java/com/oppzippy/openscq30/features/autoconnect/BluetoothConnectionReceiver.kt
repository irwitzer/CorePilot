package com.oppzippy.openscq30.features.autoconnect

import android.bluetooth.BluetoothDevice
import android.companion.CompanionDeviceManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.IntentCompat
import com.oppzippy.openscq30.features.preferences.Preferences
import com.oppzippy.openscq30.features.soundcoredevice.service.DeviceService
import com.oppzippy.openscq30.lib.bindings.OpenScq30Session
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class BluetoothConnectionReceiver(
    private val preferences: Preferences,
    private val session: dagger.Lazy<OpenScq30Session>,
    private val coroutineScope: CoroutineScope,
) : BroadcastReceiver() {
    companion object {
        private const val TAG = "BluetoothConnectionReceiver"
    }

    override fun onReceive(context: Context?, intent: Intent?) {
        if (!preferences.backgroundAutoConnect) {
            Log.w(
                TAG,
                "Got device connected event, but auto connect is disabled. This service should not be running.",
            )
            return
        }

        if (context != null &&
            DeviceService.canRunConnectedService(context) &&
            intent != null &&
            intent.action == BluetoothDevice.ACTION_ACL_CONNECTED
        ) {
            val device = IntentCompat.getParcelableExtra(
                intent,
                BluetoothDevice.EXTRA_DEVICE,
                BluetoothDevice::class.java,
            )
            if (device != null) {
                coroutineScope.launch {
                    if (DeviceService.isRunning.value || !isPaired(context, device.address)) return@launch
                    // A manual connection may have started while reading the saved devices.
                    if (!DeviceService.isRunning.value && preferences.backgroundAutoConnect &&
                        device.address.uppercase() !in DeviceService.releasedControls.value
                    ) {
                        Log.d(TAG, "automatic connection requested")
                        val serviceIntent = Intent(context, DeviceService::class.java)
                        serviceIntent.putExtra(DeviceService.INTENT_EXTRA_MAC_ADDRESS, device.address)
                        try {
                            context.startForegroundService(serviceIntent)
                        } catch (_: IllegalStateException) {
                            Log.i(TAG, "Waiting for foreground to resume")
                        } catch (_: SecurityException) {
                            Log.i(TAG, "Background connection unavailable")
                        }
                    }
                }
            }
        }
    }

    private suspend fun isPaired(context: Context, macAddress: String): Boolean {
        // Avoid opening SQLite or loading Rust at boot and for unrelated Bluetooth links.
        return withContext(Dispatchers.IO) {
            val manager = context.getSystemService(CompanionDeviceManager::class.java)
                ?: return@withContext false
            val associated = try {
                manager.associations.any { it.equals(macAddress, ignoreCase = true) }
            } catch (_: SecurityException) {
                false
            }
            associated && session.get().pairedDevices().any { it.macAddress.equals(macAddress, ignoreCase = true) }
        }
    }
}
