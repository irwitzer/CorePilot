package com.oppzippy.openscq30.ui

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PeerSwitchTest {
    private val ids = listOf("phone", "old", "new", "other", "tv")
    private val initial = PeerState(ids, ids.take(2))
    private val state = MutableStateFlow(initial)
    private val writes = mutableListOf<List<String>>()
    private suspend fun switch(recover: Boolean = true, reply: (List<String>) -> Unit): SwitchResult =
        switchPeers(state, "phone", "new", "old", recover, {}) {
            writes.add(it)
            reply(it)
        }

    @Test fun demoAndRealLevelsAreSeparate() {
        assertEquals(95, batteryPercent("batteryLevelLeft", "0/5", true))
        assertEquals(60, batteryPercent("batteryLevelLeft", "3/5", false))
        assertEquals(null, batteryPercent("batteryLevelRight", "1/0", false))
        assertEquals(null, batteryPercent("caseBatteryLevel", "6/5", false))
    }

    @Test fun orderSurvivesReorderedNotifications() {
        assertEquals(ids, orderedPeers(ids, ids.reversed(), "phone"))
        assertEquals(listOf("other", "phone", "old", "new", "tv"), orderedPeers(ids, ids.reversed(), "other"))
    }

    @Test fun confirmedReleaseBeforeConnect() = runTest {
        assertEquals(SwitchResult.CONNECTED, switch { state.value = initial.copy(active = it) })
        assertEquals(listOf(listOf("phone"), listOf("phone", "new")), writes)
    }

    @Test fun missingReleaseDoesNotSendConnect() = runTest {
        assertEquals(SwitchResult.RESTORED, switch {})
        assertEquals(listOf(listOf("phone")), writes)
    }

    @Test fun unreachableRestoresOnce() = runTest {
        assertEquals(SwitchResult.RESTORED, switch { if ("new" !in it) state.value = initial.copy(active = it) })
        assertEquals(3, writes.size)
        assertEquals(initial.active, writes.last())
    }

    @Test fun fallbackCanBeDisabled() = runTest {
        assertEquals(SwitchResult.FAILED, switch(false) { state.value = initial.copy(active = listOf("phone")) })
        assertEquals(2, writes.size)
    }

    @Test fun concurrentThirdPartyIsNotDisconnected() = runTest {
        assertEquals(SwitchResult.FAILED, switch { state.value = initial.copy(active = listOf("phone", "other")) })
        assertEquals(1, writes.size)
    }

    @Test fun hintEnvelopeIsQuietAndShort() {
        for (ok in listOf(true, false)) {
            val signal = hintSamples(ok)
            assertEquals(14400, signal.size)
            assertTrue(signal.all { it.toInt() in -2300..2300 })
            assertTrue(signal.first().toInt() == 0 && signal.last().toInt() == 0)
        }
    }
}
