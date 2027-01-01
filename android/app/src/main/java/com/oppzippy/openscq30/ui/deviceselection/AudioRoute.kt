@file:Suppress("DEPRECATION")
@file:android.annotation.SuppressLint("MissingPermission")

package com.oppzippy.openscq30.ui.deviceselection

import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.MediaRoute2Info
import android.media.MediaRouter2
import android.os.Build
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.oppzippy.openscq30.ui.tr

internal fun remote(context: Context, address: String) = runCatching {
    context.getSystemService(BluetoothManager::class.java)?.adapter?.bondedDevices?.firstOrNull {
        it.address == address
    }
}.getOrNull()

internal fun systemAlias(context: Context, address: String): String? {
    val device = remote(context, address)
    return runCatching { if (Build.VERSION.SDK_INT >= 30) device?.alias else device?.name }
        .getOrNull()?.takeIf(String::isNotBlank)
}

@Composable
internal fun androidName(address: String): String? {
    val context = LocalContext.current
    var alias by remember(address) { mutableStateOf<String?>(null) }
    androidx.lifecycle.compose.LifecycleResumeEffect(address) {
        val device = remote(context, address)
        fun refresh() {
            alias =
                runCatching { if (Build.VERSION.SDK_INT >= 30) device?.alias else device?.name }.getOrNull()
        }
        refresh()
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) = refresh()
        }
        if (Build.VERSION.SDK_INT >= 30) {
            ContextCompat.registerReceiver(
                context,
                receiver,
                IntentFilter(BluetoothDevice.ACTION_ALIAS_CHANGED),
                ContextCompat.RECEIVER_EXPORTED,
            )
        }
        onPauseOrDispose { if (Build.VERSION.SDK_INT >= 30) context.unregisterReceiver(receiver) }
    }
    return alias?.takeIf { it.isNotBlank() }
}

@Composable
internal fun AndroidAliasButton(address: String, name: String, success: () -> Unit) {
    val context = LocalContext.current
    if (Build.VERSION.SDK_INT < 31) return
    val associated = remember(address) {
        runCatching {
            context.getSystemService(android.companion.CompanionDeviceManager::class.java)
                ?.associations?.contains(address) == true
        }.getOrDefault(false)
    }
    if (!associated) return
    TextButton(enabled = name.isNotBlank(), onClick = {
        if (runCatching {
                remote(context, address)?.let {
                    it.setAlias(name.trim()) ==
                        android.bluetooth.BluetoothStatusCodes.SUCCESS &&
                        it.alias == name.trim()
                } ==
                    true
            }.getOrDefault(false)
        ) {
            success()
        } else {
            android.widget.Toast.makeText(
                context,
                tr("Android hat den Namen abgelehnt", "Android rejected this name"),
                android.widget.Toast.LENGTH_SHORT,
            ).show()
        }
    }) { Text(tr("Android-Namen ändern", "Rename in Android")) }
}

internal data class MediaSink(val address: String, val name: String)

internal fun matchesSamsungRoute(sinks: List<MediaSink>, address: String, route: String?, model: String): Boolean {
    if (route.isNullOrBlank() || route == model || sinks.size != 2) return false
    val target = sinks.singleOrNull { it.address.equals(address, true) } ?: return false
    // After reconnect both endpoints can have real names. Require an unambiguous
    // system selection in either case, even if the second name is a placeholder.
    val other = sinks.single { it !== target }
    return target.name == route && other.name.isNotBlank() && other.name != route && other.address.isNotBlank()
}

internal fun AudioManager.isOutput(address: String, context: Context? = null): Boolean = runCatching {
    if (Build.VERSION.SDK_INT < 33 || mode != AudioManager.MODE_NORMAL) return false
    val media = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build()
    val devices = getAudioDevicesForAttributes(media)
    if (Build.VERSION.SDK_INT >= 34 && devices.size > 1 && context != null && Build.MANUFACTURER.equals(
            "samsung",
            true,
        ) &&
        devices.all { it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP }
    ) {
        // On SM-P619 the second A2DP endpoint stays listed with the tablet's model
        // as a placeholder. Require an independent, single matching system route.
        val route = MediaRouter2.getInstance(context).systemController.selectedRoutes.singleOrNull()
        return route != null && route.type == MediaRoute2Info.TYPE_BLUETOOTH_A2DP &&
            matchesSamsungRoute(
                devices.map { MediaSink(it.address, it.productName.toString()) },
                address,
                route.name.toString(),
                Build.MODEL,
            )
    }
    val device = devices.singleOrNull() ?: return false
    device.address.equals(
        address,
        true,
    ) && device.type in listOf(
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
        AudioDeviceInfo.TYPE_BLE_HEADSET,
        AudioDeviceInfo.TYPE_BLE_SPEAKER,
    )
}.getOrDefault(false)
