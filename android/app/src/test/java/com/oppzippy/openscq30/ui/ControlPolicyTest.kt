package com.oppzippy.openscq30.ui

import android.content.pm.ActivityInfo
import com.oppzippy.openscq30.features.soundcoredevice.service.remainingIdleMs
import com.oppzippy.openscq30.test.MainDispatcherRule
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ControlPolicyTest {
    @get:Rule val main = MainDispatcherRule()

    @Test
    fun transitionsReuseTheSameNativeSnapshotUntilNotification() = runTest {
        val revision = kotlinx.coroutines.flow.MutableStateFlow(0)
        var reads = 0
        val snapshot = DeviceSnapshot(revision) { listOf(++reads) }
        assertEquals(0, reads)
        assertEquals(listOf(1), snapshot.current())
        assertEquals(listOf(1), snapshot.first())
        assertEquals(listOf(1), snapshot.first())
        revision.value++
        assertEquals(listOf(2), snapshot.first())
        assertEquals(listOf(2), snapshot.current())
        assertEquals(2, reads)
    }

    @Test
    fun infoSheetReservesSpaceForActionsBeforeIllustration() {
        assertEquals(0, sheetArtHeight(300, 1f, false))
        assertEquals(94, sheetArtHeight(380, 1f, false))
        assertEquals(0, sheetArtHeight(380, 1.6f, false))
        assertEquals(0, sheetArtHeight(380, 1f, true))
        assertEquals(152, sheetArtHeight(720, 1.3f, true))
    }

    @Test
    fun onlyReleaseWhenLastScreenLeaves() {
        assertNull(remainingIdleMs(-1, true, 500, 300))
        assertEquals(0L, remainingIdleMs(-1, false, 500, 300))
        assertNull(remainingIdleMs(0, false, Long.MAX_VALUE, 0))
        assertNull(remainingIdleMs(10, false, Long.MAX_VALUE, 0))
    }

    @Test
    fun deadlinesAreIndependentOfVisibleDashboardAndOtherSessions() {
        for (minutes in listOf(2, 5, 15, 30, 60)) {
            val deadline = minutes * 60_000L
            assertEquals(1L, remainingIdleMs(minutes, false, deadline - 1, 0))
            assertEquals(0L, remainingIdleMs(minutes, true, deadline, 0))
            assertEquals(0L, remainingIdleMs(minutes, false, deadline + 1, 0))
            assertEquals(7500L, remainingIdleMs(minutes, true, deadline, 7500))
        }
    }

    @Test
    fun portraitIgnoresFlatAndLandscapeAndSupportsNaturalLandscape() {
        assertNull(portraitRequest(-1, true))
        assertNull(portraitRequest(90, true))
        assertNull(portraitRequest(270, true))
        assertNull(portraitRequest(0, false))
        for (tilt in -25..25) {
            assertEquals(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, portraitRequest((360 + tilt) % 360, true))
            assertEquals(ActivityInfo.SCREEN_ORIENTATION_REVERSE_PORTRAIT, portraitRequest(180 + tilt, true))
            assertEquals(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, portraitRequest(270 + tilt, false))
            assertEquals(ActivityInfo.SCREEN_ORIENTATION_REVERSE_PORTRAIT, portraitRequest(90 + tilt, false))
        }
    }

    @Test
    fun unconfirmedPowerStartsOnceAndOnlyReadbackSetsOn() = runTest {
        val link = RemotePower()
        val response = CompletableDeferred<Boolean?>()
        val calls = mutableListOf<Boolean>()
        link.toggle {
            calls.add(it)
            response.await()
        }
        link.toggle {
            calls.add(it)
            false
        }
        link.refresh { false }
        assertTrue(link.switching)
        assertNull(link.awake)
        assertEquals(listOf(true), calls)
        response.complete(true)
        advanceUntilIdle()
        assertTrue(link.awake == true)
        link.toggle {
            calls.add(it)
            false
        }
        assertEquals(listOf(true, false), calls)
        assertFalse(link.switching || link.failed)
        assertEquals(false, link.awake)
    }

    @Test
    fun aSlowPassiveReadCannotOverwriteTheCommand() = runTest {
        val link = RemotePower()
        var closed = false
        launch {
            link.refresh {
                try {
                    awaitCancellation()
                } finally {
                    closed = true
                }
            }
        }
        runCurrent()
        link.toggle {
            assertTrue(closed)
            true
        }
        advanceUntilIdle()
        assertEquals(true, link.awake)
        assertFalse(link.failed)
    }

    @Test
    fun failedReadbackAllowsRetryAndExpires() = runTest {
        val link = RemotePower()
        link.refresh { true }
        link.toggle {
            assertFalse(it)
            null
        }
        assertTrue(link.failed)
        assertNull(link.awake)
        link.toggle {
            assertTrue(it)
            false
        }
        assertTrue(link.failed)
        advanceUntilIdle()
        assertFalse(link.failed)
        assertEquals(false, link.awake)
    }
}
