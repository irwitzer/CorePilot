package com.oppzippy.openscq30.ui

import android.annotation.SuppressLint
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothHeadset
import android.bluetooth.BluetoothLeAudio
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
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

// Device discovery also accepts a calls-only connection. Media controls verify the route separately.
// A missing permission, unavailable proxy or binder failure means unknown.
@SuppressLint("MissingPermission")
@Composable
internal fun audioLinks(includeCalls: Boolean = false): Set<String>? {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var links by remember { mutableStateOf<Set<String>?>(null) }
    DisposableEffect(context, lifecycle, includeCalls) {
        val monitor = observeAudioLinks(context, includeCalls) { links = it }
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) monitor.refresh() }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            monitor.stop()
        }
    }
    return links
}

internal class LinkMonitor(val refresh: () -> Unit, val playing: () -> Set<String>, val stop: () -> Unit)

@SuppressLint("MissingPermission")
internal fun observeAudioLinks(
    context: Context,
    includeCalls: Boolean = false,
    observePlayback: Boolean = false,
    onProfiles: ((ProfileSnapshot) -> Unit)? = null,
    update: (Set<String>?) -> Unit,
): LinkMonitor {
    val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter
    val profiles = buildList {
        add(BluetoothProfile.A2DP)
        if (includeCalls) add(BluetoothProfile.HEADSET)
        if (Build.VERSION.SDK_INT >= 33) add(BluetoothProfile.LE_AUDIO)
    }
    val proxies = mutableMapOf<Int, BluetoothProfile>()
    val bound = mutableSetOf<Int>()
    var disposed = false
    var previousMedia: Set<String>? = null
    fun refresh() {
        val snapshot = try {
            if (proxies.isEmpty() || adapter?.isEnabled != true) {
                ProfileSnapshot()
            } else {
                ProfileSnapshot(
                    proxies.mapValues { (_, service) ->
                        service.connectedDevices.mapTo(mutableSetOf()) { it.address.uppercase() }
                    },
                )
            }
        } catch (_: SecurityException) {
            ProfileSnapshot()
        }
        onProfiles?.invoke(snapshot)
        val links = snapshot.reachable
        // A screen recreation or lost permissions do not prove a reconnection.
        val media = snapshot.media
        if (BluetoothProfile.A2DP in proxies && media != null) {
            previousMedia?.let { previous ->
                (previous - media).forEach {
                    com.oppzippy.openscq30.ui.deviceselection.AudioCache(context, it).linkChanged(false)
                }
                (media - previous).forEach {
                    com.oppzippy.openscq30.ui.deviceselection.AudioCache(context, it).linkChanged(true)
                }
            }
            previousMedia = media
        } else {
            previousMedia = null
        }
        update(links)
    }
    val listener = object : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profile: Int, service: BluetoothProfile) {
            if (disposed) {
                adapter?.closeProfileProxy(profile, service)
                return
            }
            proxies[profile] = service
            refresh()
        }
        override fun onServiceDisconnected(profile: Int) {
            if (disposed) return
            proxies.remove(profile)
            refresh()
        }
    }
    fun check() {
        val granted = Build.VERSION.SDK_INT < 31 ||
            ContextCompat.checkSelfPermission(context, android.Manifest.permission.BLUETOOTH_CONNECT) ==
            PackageManager.PERMISSION_GRANTED
        if (adapter == null || !granted || !adapter.isEnabled) {
            onProfiles?.invoke(ProfileSnapshot())
            update(null)
            return
        }
        for (profile in profiles) {
            if (profile in bound) continue
            try {
                if (adapter.getProfileProxy(context, listener, profile)) bound.add(profile)
            } catch (_: SecurityException) {
                // Permission may have changed since the activity resumed.
                onProfiles?.invoke(ProfileSnapshot())
                update(null)
                return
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
            if (observePlayback) addAction(BluetoothA2dp.ACTION_PLAYING_STATE_CHANGED)
            if (includeCalls) addAction(BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED)
            if (Build.VERSION.SDK_INT >= 33) addAction(BluetoothLeAudio.ACTION_LE_AUDIO_CONNECTION_STATE_CHANGED)
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
        },
        ContextCompat.RECEIVER_EXPORTED,
    )
    check()
    fun playing(): Set<String> {
        val profile = proxies[BluetoothProfile.A2DP] as? BluetoothA2dp ?: return emptySet()
        return runCatching {
            profile.connectedDevices.filter(profile::isA2dpPlaying).mapTo(mutableSetOf()) { it.address.uppercase() }
        }.getOrDefault(emptySet())
    }
    return LinkMonitor(::check, ::playing) {
        disposed = true
        context.unregisterReceiver(receiver)
        proxies.toMap().forEach { (id, proxy) -> adapter?.closeProfileProxy(id, proxy) }
    }
}

// A numeric map key on every Android version. The LE profile proxy is requested only on API 33+.
@SuppressLint("InlinedApi")
internal const val LE_AUDIO_PROFILE = BluetoothProfile.LE_AUDIO

// Keep "not observed" separate from an observed, empty profile. A newly bound
// headset service must not accidentally confirm disconnection of the media link.
internal data class ProfileSnapshot(val byProfile: Map<Int, Set<String>> = emptyMap()) {
    val reachable = byProfile.values.flatten().toSet().takeIf { byProfile.isNotEmpty() }
    val media = (byProfile[BluetoothProfile.A2DP].orEmpty() + byProfile[LE_AUDIO_PROFILE].orEmpty())
        .takeIf { BluetoothProfile.A2DP in byProfile || it.isNotEmpty() }

    fun connected(address: String) = byProfile.filterValues { address.uppercase() in it }.keys

    fun lost(address: String, previous: Set<Int>): Boolean = previous.isNotEmpty() &&
        byProfile.keys.containsAll(previous) && connected(address).isEmpty()
}

internal val LocalProfiles = staticCompositionLocalOf { ProfileSnapshot() }

@Composable
internal fun rememberProfiles(): ProfileSnapshot {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var snapshot by remember { mutableStateOf(ProfileSnapshot()) }
    DisposableEffect(context, lifecycle) {
        val monitor = observeAudioLinks(context, includeCalls = true, onProfiles = { snapshot = it }) {}
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) monitor.refresh() }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            monitor.stop()
        }
    }
    return snapshot
}
