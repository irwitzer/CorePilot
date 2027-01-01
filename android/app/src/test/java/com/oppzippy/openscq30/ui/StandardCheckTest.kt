package com.oppzippy.openscq30.ui

import com.oppzippy.openscq30.ui.deviceselection.CapabilityReport
import com.oppzippy.openscq30.ui.deviceselection.ScanPhase
import com.oppzippy.openscq30.ui.deviceselection.StandardCheck
import com.oppzippy.openscq30.ui.deviceselection.sig
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StandardCheckTest {
    @Test fun t29_totalBudgetIncludesLookupAndClosesClientWithPartialData() = runTest {
        val published = mutableListOf<CapabilityReport>()
        var closed = 0
        val result = StandardCheck { published.add(it) }.run {
            delay(10_000)
            update(report.copy(services = setOf(sig(0x110b)), sdp = true, phase = ScanPhase.GATT))
            try {
                delay(60_001)
                error("No follow-up permitted")
            } finally {
                closed++
            }
        }
        assertEquals(70_000L, testScheduler.currentTime)
        assertEquals(1, closed)
        assertEquals(published.single().copy(phase = ScanPhase.TIMEOUT), result)
    }

    @Test fun t13_cancellationIsNotTurnedIntoAResult() = runTest {
        val started = CompletableDeferred<Unit>()
        var closed = false
        val work = async {
            StandardCheck { error("Unexpected update") }.run {
                try {
                    started.complete(Unit)
                    awaitCancellation()
                } finally {
                    closed = true
                }
            }
        }
        started.await()
        work.cancelAndJoin()
        assertTrue(work.isCancelled && closed)
    }

    @Test fun adaptsToPermissionLossAndAdapterFailure() = runTest {
        assertEquals(ScanPhase.NO_ACCESS, StandardCheck {}.run { throw SecurityException() }.phase)
        assertEquals(ScanPhase.PARTIAL, StandardCheck {}.run { throw IllegalStateException() }.phase)
    }
}
