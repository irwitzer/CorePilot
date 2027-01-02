package com.oppzippy.openscq30.ui

import android.bluetooth.BluetoothManager
import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.media.MediaRoute2Info
import android.media.MediaRouter2
import android.media.RouteDiscoveryPreference
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.annotation.MainThread
import androidx.annotation.RequiresApi
import com.oppzippy.openscq30.ui.deviceselection.mediaAddress
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal data class MediaOutput(val address: String?, val playing: Boolean)

internal fun playbackAddress(streams: Set<String>, fallback: () -> String?): String? = when (streams.size) {
    0 -> fallback()
    1 -> streams.single()
    else -> null
}

internal class RouteRefresh(private val scope: CoroutineScope, private val read: () -> Unit) {
    private var pending: Job? = null

    fun changed() {
        pending?.cancel()
        pending = scope.launch {
            read()
            delay(550)
            read()
        }
    }
}

// One passive monitor, shared by visible screens and the service. Only a change
// schedules a second read, since Android may deliver the event before the route.
@MainThread
internal object MediaOutputs {
    private val listeners = mutableSetOf<(MediaOutput) -> Unit>()
    private var monitor: Monitor? = null

    fun observe(context: Context, listener: (MediaOutput) -> Unit): () -> Unit {
        val current = monitor?.also { it.changed() } ?: Monitor(context.applicationContext).also { monitor = it }
        listeners.add(listener)
        listener(current.value)
        return {
            listeners.remove(listener)
            if (listeners.isEmpty()) {
                monitor?.close()
                monitor = null
            }
        }
    }

    fun currentAddress() = monitor?.refreshNow()?.address

    fun changed() {
        monitor?.changed()
    }

    private class Monitor(context: Context) {
        private val app = context
        private val audio = context.getSystemService(AudioManager::class.java)
        private val handler = Handler(Looper.getMainLooper())
        private val devices = object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<AudioDeviceInfo>) = changed()
            override fun onAudioDevicesRemoved(removedDevices: Array<AudioDeviceInfo>) = changed()
        }
        private val playback = object : AudioManager.AudioPlaybackCallback() {
            override fun onPlaybackConfigChanged(configs: List<AudioPlaybackConfiguration>) = changed()
        }
        private val scope = CoroutineScope(Dispatchers.Main)
        private val refresh = RouteRefresh(scope) { refreshNow() }
        private var connected = emptySet<String>()
        private val links = observeAudioLinks(context, observePlayback = true) {
            connected = it.orEmpty()
            changed()
        }
        private val stopRoutes = if (Build.VERSION.SDK_INT >= 30) routes(context, ::changed) else null
        var value = read()
            private set

        init {
            audio.registerAudioDeviceCallback(devices, handler)
            audio.registerAudioPlaybackCallback(playback, handler)
        }

        fun refreshNow(): MediaOutput {
            val next = read()
            if (next != value) {
                value = next
                listeners.toList().forEach { it(next) }
            }
            return next
        }

        private fun read(): MediaOutput {
            val streams = links.playing()
            val selected = playbackAddress(streams) {
                audio.mediaAddress(app) ?: if (Build.VERSION.SDK_INT >= 34 && connected.isNotEmpty() &&
                    audio.mode == AudioManager.MODE_NORMAL
                ) {
                    runCatching { selectedBluetoothRoute(app, connected) }.getOrNull()
                } else {
                    null
                }
            }
            return MediaOutput(selected?.uppercase(), streams.isNotEmpty() || audio.isMusicActive)
        }

        fun changed() = refresh.changed()

        fun close() {
            links.stop()
            stopRoutes?.invoke()
            audio.unregisterAudioDeviceCallback(devices)
            audio.unregisterAudioPlaybackCallback(playback)
            scope.cancel()
        }
    }

    // When Android reports several potential outputs during a pause, accept
    // only one selected Bluetooth route with a unique, connected system name.
    @RequiresApi(34)
    @android.annotation.SuppressLint("MissingPermission")
    private fun selectedBluetoothRoute(context: Context, connected: Set<String>): String? {
        val route = MediaRouter2.getInstance(context).systemController.selectedRoutes.singleOrNull() ?: return null
        if (route.type != MediaRoute2Info.TYPE_BLUETOOTH_A2DP && route.type != MediaRoute2Info.TYPE_BLE_HEADSET) {
            return null
        }
        val name = route.name.toString()
        if (name.isBlank() || name == Build.MODEL) return null
        val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter ?: return null
        return connected.singleOrNull {
            val device = adapter.getRemoteDevice(it)
            device.alias == name || device.name == name
        }
    }

    @RequiresApi(30)
    private fun routes(context: Context, changed: () -> Unit): () -> Unit {
        val router = MediaRouter2.getInstance(context)
        val route = object : MediaRouter2.RouteCallback() {
            override fun onRoutesUpdated(routes: List<MediaRoute2Info>) = changed()
        }
        val controller = object : MediaRouter2.ControllerCallback() {
            override fun onControllerUpdated(controller: MediaRouter2.RoutingController) = changed()
        }
        val preference = RouteDiscoveryPreference.Builder(listOf(MediaRoute2Info.FEATURE_LIVE_AUDIO), false).build()
        runCatching { router.registerRouteCallback(context.mainExecutor, route, preference) }
        runCatching { router.registerControllerCallback(context.mainExecutor, controller) }
        return {
            runCatching { router.unregisterControllerCallback(controller) }
            runCatching { router.unregisterRouteCallback(route) }
        }
    }
}
