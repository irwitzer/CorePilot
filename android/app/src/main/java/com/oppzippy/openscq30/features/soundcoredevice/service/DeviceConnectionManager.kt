package com.oppzippy.openscq30.features.soundcoredevice.service

import com.oppzippy.openscq30.features.soundcoredevice.ConnectionTrace
import com.oppzippy.openscq30.lib.bindings.ConnectionStatusCallback
import com.oppzippy.openscq30.lib.bindings.EarbudSearch
import com.oppzippy.openscq30.lib.bindings.NotificationCallback
import com.oppzippy.openscq30.lib.bindings.OpenScq30Device
import com.oppzippy.openscq30.lib.wrapper.ConnectionStatus
import com.oppzippy.openscq30.ui.FinderRequest
import com.oppzippy.openscq30.ui.quickSwitch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class DeviceConnectionManager internal constructor(
    val device: OpenScq30Device,
    internal val trace: ConnectionTrace,
    internal val address: String = "",
    internal val demo: Boolean = false,
) : AutoCloseable {
    // Finishing the tile dialog must not interrupt a two-step handoff.
    private val switchScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    internal fun runSwitch(
        prefs: android.content.SharedPreferences,
        id: String,
        expected: List<String>,
        keep: String?,
    ) = switchScope.async { quickSwitch(prefs, id, expected, keep) }

    internal val switchLock = kotlinx.coroutines.sync.Mutex()
    internal val sessionId = java.util.UUID.randomUUID().toString()
    val connectionStatusFlow = MutableStateFlow(ConnectionStatus.Connected)

    val watchForChangeNotification = MutableStateFlow(0)

    init {
        device.setConnectionStatusCallback(
            object : ConnectionStatusCallback {
                override fun onChange(connectionStatus: ConnectionStatus) {
                    connectionStatusFlow.value = connectionStatus
                }
            },
        )
        device.setWatchForChangesCallback(
            object : NotificationCallback {
                override fun onNotify() {
                    watchForChangeNotification.update { it + 1 }
                }
            },
        )
    }

    internal var monitor: kotlinx.coroutines.Job? = null
    internal var lastUse = android.os.SystemClock.elapsedRealtime()
    private val writes = java.util.concurrent.atomic.AtomicInteger()
    internal val busy get() = switchLock.isLocked || finder != null || writes.get() > 0

    internal suspend fun <T> writing(block: suspend () -> T): T {
        writes.incrementAndGet()
        try {
            return block()
        } finally {
            writes.decrementAndGet()
        }
    }

    private var finder: FinderRequest? = null

    internal suspend fun findEarbud(request: FinderRequest): Boolean? = kotlinx.coroutines.coroutineScope {
        if (finder != null || demo || connectionStatusFlow.value != ConnectionStatus.Connected) {
            return@coroutineScope false
        }
        EarbudSearch().use { search ->
            finder = request
            val stop = request.stop.invokeOnCompletion { search.stop() }
            val activation = launch {
                search.awaitActivation()
                request.active = true
            }
            try {
                device.locateEarbud(request.right, search)
            } finally {
                stop.dispose()
                search.stop()
                activation.cancel()
                finder = null
            }
        }
    }

    override fun close() {
        finder?.finish()
        switchScope.cancel()
        device.close()
    }
}
