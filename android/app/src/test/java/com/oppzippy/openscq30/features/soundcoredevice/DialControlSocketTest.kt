package com.oppzippy.openscq30.features.soundcoredevice

import java.io.Closeable
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class DialControlSocketTest {
    private class Socket : Closeable {
        var closed = false
        override fun close() {
            closed = true
        }
    }

    private val sockets = mutableListOf<Socket>()
    private fun create() = Socket().also { sockets.add(it) }

    @Test
    fun switchesRetryOnceWithAFreshSocketAfterAnIoError() = runTest {
        var retries = 0
        val connected = dialControlSocket(true, ::create, { retries++ }) {
            if (sockets.size == 1) throw IOException()
            assertTrue(sockets.first().closed)
        }
        assertSame(sockets.last(), connected)
        assertFalse(connected.closed)
        assertEquals(1, retries)
    }

    @Test
    fun stalledSwitchClosesBothAttemptsAndStops() = runTest {
        val result = runCatching { dialControlSocket(true, ::create, {}) { awaitCancellation() } }
        assertTrue(result.exceptionOrNull() is IOException)
        assertEquals(2, sockets.size)
        assertTrue(sockets.all { it.closed })
        assertEquals(8250L, testScheduler.currentTime)
    }

    @Test
    fun nextSwipeCancelsTheDialWithoutReopeningTheOldDevice() = runTest {
        val started = CompletableDeferred<Unit>()
        val pending = launch {
            dialControlSocket(true, ::create, { error("unexpected retry") }) {
                started.complete(Unit)
                awaitCancellation()
            }
        }
        started.await()
        pending.cancelAndJoin()
        assertTrue(sockets.single().closed)
    }

    @Test
    fun explicitTakeoverRetriesOnlyOnceEvenOnFirstConnection() = runTest {
        var retries = 0
        val result = runCatching {
            dialControlSocket(false, ::create, { retries++ }, explicit = true) {
                throw IOException("busy")
            }
        }
        assertTrue(result.exceptionOrNull() is IOException)
        assertEquals(1, retries)
        assertEquals(250L, testScheduler.currentTime)
        assertEquals(2, sockets.size)
        assertTrue(sockets.all { it.closed })
    }

    @Test
    fun passiveOpenDoesNotRepeatRejectedConnection() = runTest {
        val result = runCatching {
            dialControlSocket(false, ::create, { error("unexpected retry") }) { throw IOException() }
        }
        assertTrue(result.exceptionOrNull() is IOException)
        assertTrue(sockets.single().closed)
    }

    @Test
    fun stalledInitialConnectionClosesOnceWithoutRetry() = runTest {
        val result = runCatching {
            dialControlSocket(false, ::create, { error("unexpected retry") }) { awaitCancellation() }
        }
        assertTrue(result.exceptionOrNull() is IOException)
        assertTrue(sockets.single().closed)
        assertEquals(12000L, testScheduler.currentTime)
    }

    @Test
    fun initialConnectionAllowsSlowServiceDiscovery() = runTest {
        val connected = dialControlSocket(false, ::create, { error("unexpected retry") }) { delay(10_000) }
        assertSame(sockets.single(), connected)
        assertFalse(connected.closed)
    }
}
