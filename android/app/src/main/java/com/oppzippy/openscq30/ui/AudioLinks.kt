package com.oppzippy.openscq30.ui

import android.annotation.SuppressLint
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

// A2DP describes the media link, not whether audio is currently playing.
// A missing permission, unavailable proxy or binder failure means unknown.
@SuppressLint("MissingPermission")
@Composable
internal fun audioLinks(): Set<String>? {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var links by remember { mutableStateOf<Set<String>?>(null) }
    DisposableEffect(context, lifecycle) {
        val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter
        var proxy: BluetoothProfile? = null
        var bound = false
        var disposed = false
        fun refresh() {
            links = try {
                proxy?.connectedDevices?.map { it.address.uppercase() }?.toSet()
            } catch (_: SecurityException) {
                null
            }
        }
        val listener = object : BluetoothProfile.ServiceListener {
            override fun onServiceConnected(profile: Int, service: BluetoothProfile) {
                if (disposed) {
                    adapter?.closeProfileProxy(profile, service)
                    return
                }
                proxy = service
                refresh()
            }
            override fun onServiceDisconnected(profile: Int) {
                proxy = null
                links = null
            }
        }
        fun check() {
            val granted = Build.VERSION.SDK_INT < 31 ||
                ContextCompat.checkSelfPermission(context, android.Manifest.permission.BLUETOOTH_CONNECT) ==
                PackageManager.PERMISSION_GRANTED
            if (adapter == null || !granted || !adapter.isEnabled) {
                links = null
                return
            }
            if (!bound) {
                bound = try {
                    adapter.getProfileProxy(context, listener, BluetoothProfile.A2DP)
                } catch (_: SecurityException) {
                    false
                }
            }
            refresh()
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) = check()
        }
        ContextCompat.registerReceiver(
            context,
            receiver,
            IntentFilter().apply {
                addAction(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED)
                addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            },
            ContextCompat.RECEIVER_EXPORTED,
        )
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) check() }
        lifecycle.addObserver(observer)
        onDispose {
            disposed = true
            lifecycle.removeObserver(observer)
            context.unregisterReceiver(receiver)
            proxy?.let { adapter?.closeProfileProxy(BluetoothProfile.A2DP, it) }
        }
    }
    return links
}
