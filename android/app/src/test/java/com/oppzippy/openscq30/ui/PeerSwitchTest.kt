package com.oppzippy.openscq30.ui

import com.oppzippy.openscq30.lib.wrapper.QuickPreset
import com.oppzippy.openscq30.lib.wrapper.QuickPresetField
import com.oppzippy.openscq30.lib.wrapper.Value
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PeerSwitchTest {
    @Test fun hiddenAndPinnedSlotsStayInPlace() {
        val natural = listOf("a", "hidden", "b", "pin", "c")
        val moved = reorderSubset(natural, listOf("a", "b", "c"), "a", "c")
        assertEquals(listOf("b", "hidden", "c", "pin", "a"), moved)
        assertEquals(moved, orderedPeers(moved, natural, null))
        assertEquals("pin", orderedPeers(moved, natural, "pin").first())
        assertEquals(natural, reorderSubset(natural, listOf("a", "b"), "pin", "a"))
    }

    @Test fun weeklyTiming() {
        val week = com.oppzippy.openscq30.ui.settings.WEEK_MS
        assertTrue(com.oppzippy.openscq30.ui.settings.archiveDue(week + 15, 15))
        assertTrue(!com.oppzippy.openscq30.ui.settings.archiveDue(week, 15))
    }

    private val ids = listOf("phone", "old", "new", "other", "tv")
    private val initial = PeerState(ids, ids.take(2))
    private val state = MutableStateFlow(initial)
    private val writes = mutableListOf<List<String>>()
    private suspend fun switch(recover: Boolean = true, reply: (List<String>) -> Unit): SwitchResult =
        switchPeers(state, "phone", "new", "old", recover, {}) {
            writes.add(it)
            reply(it)
        }

    @Test fun intermediateFragmentsNeverMeanFreeOrDisconnected() = runTest {
        val result = switch { selection ->
            state.value = PeerState(emptyList(), emptyList())
            launch {
                delay(120)
                state.value = PeerState(ids, selection)
            }
        }
        assertEquals(SwitchResult.CONNECTED, result)
        assertEquals(listOf(listOf("phone"), listOf("phone", "new")), writes)
    }

    @Test fun incompleteListNeverAllowsFollowUpOrRestore() = runTest {
        val result = switch { state.value = PeerState(emptyList(), emptyList()) }
        assertEquals(SwitchResult.FAILED, result)
        assertEquals(listOf(listOf("phone")), writes)
    }

    @Test fun retryWithFreeSlotKeepsRecoveryTarget() = runTest {
        state.value = PeerState(ids, listOf("phone"))
        val result = switchPeers(state, "phone", "new", null, true, {}, retryFallback = "old") {
            writes.add(it)
            if ("old" in it) state.value = initial
        }
        assertEquals(SwitchResult.RESTORED, result)
        assertEquals(listOf(listOf("phone", "new"), listOf("phone", "old")), writes)
    }

    @Test fun rightEdgeAndAnchorsSurviveResizeAndReorder() {
        assertEquals(320, anchorPosition(ids, "end", 0f, 160, 320))
        assertEquals(150, anchorPosition(ids, "old", .5f, 100, 300))
        assertEquals(250, anchorPosition(ids.reversed(), "old", .5f, 100, 250))
        assertEquals(0, anchorPosition(ids, "missing", .5f, 100, 300))
    }

    @Test fun reorderRespectsPinAndBounds() {
        assertEquals(ids, movePeer(ids, "phone", "old", -1))
        assertEquals(ids, movePeer(ids, "phone", "tv", 1))
        assertEquals(listOf("phone", "new", "old", "other", "tv"), movePeer(ids, "phone", "old", 1))
    }

    @Test fun snapshotRejectsInactiveAndConflictingOptions() {
        val mode = QuickPresetField("ambientSoundMode", Value.StringValue("Normal"), true)
        val transparency = QuickPresetField("transparencyMode", Value.StringValue("Full"), true)
        assertTrue(!canActivate(QuickPreset("empty", emptyList())))
        assertTrue(!canActivate(QuickPreset("mixed", listOf(mode, transparency))))
        assertTrue(canActivate(QuickPreset("normal", listOf(mode))))
        val profile = mode.copy(settingId = "presetEqualizerProfile")
        val curve = mode.copy(settingId = "volumeAdjustments")
        assertTrue(!canActivate(QuickPreset("conflict", listOf(profile, curve))))
        assertTrue(!canActivate(QuickPreset("peers", listOf(mode.copy(settingId = "dualConnectionsDevices")))))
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

    @Test fun recoveryRetriesOnlyOnce() = runTest {
        assertEquals(SwitchResult.RECOVERY_FAILED, switch { state.value = initial.copy(active = listOf("phone")) })
        assertEquals(2, writes.count { "old" in it })
    }

    @Test fun lateSuccessWinsDuringRecovery() = runTest {
        assertEquals(
            SwitchResult.CONNECTED,
            switch {
                state.value = initial.copy(active = if ("old" in it) listOf("phone", "new") else listOf("phone"))
            },
        )
        assertEquals(3, writes.size)
    }

    @Test fun missingHostStopsRecovery() = runTest {
        assertEquals(SwitchResult.FAILED, switch { state.value = PeerState(ids, emptyList()) })
        assertEquals(1, writes.size)
    }
}
