package com.oppzippy.openscq30.ui

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DirectConnectionTest {
    @Test
    fun wakeStartsImmediatelyAndRetriesOnlyRejections() = runTest {
        val sent = mutableListOf<Long>()
        assertTrue(
            awaitMediaLink({ currentTime >= 4000 }) {
                sent.add(currentTime)
                sent.size == 3
            },
        )
        assertEquals(listOf(0L, 750L, 2500L), sent)
    }

    @Test
    fun acceptedIsNotConnectedAndDoesNotTriggerMoreCommands() = runTest {
        val sent = mutableListOf<Long>()
        assertFalse(awaitMediaLink({ false }) { sent.add(currentTime) })
        assertEquals(listOf(0L), sent)
        assertEquals(10_000L, currentTime)
    }

    @Test
    fun powerOffStopsOutstandingRetries() = runTest {
        var requests = 0
        val job = launch {
            awaitMediaLink({ false }) {
                requests++
                false
            }
        }
        advanceTimeBy(500)
        job.cancel()
        advanceUntilIdle()
        assertEquals(1, requests)
    }

    @Test
    fun confirmationMustMatchTheSelectedDeviceEvenWhenDelayed() = runTest {
        val target = "AA:BB:CC:DD:EE:FF"
        assertEquals(
            AccessResult.GRANTED,
            verifyAccess(AccessResult.GRANTED) {
                sameBluetoothDevice(if (currentTime < 300) "AA:BB:CC:DD:EE:00" else target.lowercase(), target)
            },
        )
        assertEquals(300L, currentTime)
        assertEquals(AccessResult.UNAVAILABLE, verifyAccess(AccessResult.GRANTED) { false })
    }

    @Test
    fun noImplicitRetryAfterDeclineOrFailure() = runTest {
        for (answer in listOf(AccessResult.CANCELLED, AccessResult.UNAVAILABLE)) {
            assertEquals(answer, verifyAccess(answer) { error("Unexpected lookup") })
        }
    }
}
