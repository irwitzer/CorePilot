package com.oppzippy.openscq30.features.soundcoredevice

import android.util.Log
import com.oppzippy.openscq30.BuildConfig
import java.util.concurrent.atomic.AtomicLong
import kotlin.time.TimeSource

/** Debug-only, fixed vocabulary. Never record addresses, user labels or payloads. */
internal class ConnectionTrace {
    enum class Event {
        REQUEST,
        CONNECTED,
        FAILED,
        CANCELLED,
        DISCONNECTED,
        NO_PERMISSION,
        NO_ADAPTER,
        NOT_PAIRED,
        NO_SERVICE,
        SOCKET_OPEN,
        SOCKET_ERROR,
        READ_ERROR,
        WRITE_ERROR,
        END_OF_STREAM,
        RELEASING,
        SLOT_FREE,
        CONNECTING_PEER,
        RESTORING,
        RESTORED,
        SWITCH_CONFIRMED,
        SETTINGS_SENT,
        SETTINGS_FAILED,
        PEERS_UPDATED,
        SETTINGS_REQUESTED,
    }

    private val id = next.incrementAndGet()
    private val start = TimeSource.Monotonic.markNow()

    fun mark(event: Event) {
        if (BuildConfig.DEBUG) {
            val line = "id=$id event=$event ms=${start.elapsedNow().inWholeMilliseconds}"
            synchronized(history) {
                if (history.size == 320) history.removeFirst()
                history.addLast(line)
            }
            Log.i("CorePilotBT", line)
        }
    }

    companion object {
        // Keep a small process-local trace even if noisy system logs roll over.
        private val history = ArrayDeque<String>()
        fun snapshot(): String = synchronized(history) { history.joinToString("\n") }
        private val next = AtomicLong()
    }
}
