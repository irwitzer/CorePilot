package com.oppzippy.openscq30.ui

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.media.AudioDeviceInfo
import com.oppzippy.openscq30.features.soundcoredevice.service.ActionTarget
import com.oppzippy.openscq30.features.soundcoredevice.service.acceptsAction
import com.oppzippy.openscq30.features.soundcoredevice.service.actionTarget
import com.oppzippy.openscq30.features.soundcoredevice.service.multipointStatus
import com.oppzippy.openscq30.features.soundcoredevice.service.needsRouting
import com.oppzippy.openscq30.ui.deviceselection.AudioEntry
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QuickSourcesTest {
    @Test
    fun notificationTitleUsesOnlyConnectedSourcesShownInTheControls() {
        val names = mapOf("local" to "POCO", "a" to "Tab S6 Lite", "b" to "GPC5", "c" to "Fujitsu", "d" to "TV")
        val slots = quickSlots(names.keys.toList(), "local")
        assertEquals("GPC5", multipointStatus(slots, listOf("local", "b"), names))
        assertEquals("Multipoint", multipointStatus(slots, listOf("local", "d"), names))
        assertEquals("Multipoint", multipointStatus(slots, emptyList(), names))
        assertEquals("Tab S6 Lite + Fujitsu", multipointStatus(slots, listOf("c", "a"), names))
    }

    @Test
    fun owlOutOnlyHighlightsExternalMediaDevices() {
        val internal = listOf(
            AudioDeviceInfo.TYPE_BUILTIN_SPEAKER,
            AudioDeviceInfo.TYPE_BUILTIN_SPEAKER_SAFE,
            AudioDeviceInfo.TYPE_BUILTIN_EARPIECE,
            AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
            AudioDeviceInfo.TYPE_TELEPHONY,
        )
        assertTrue(internal.none(::externalMediaOutput))
        for (type in listOf(
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
            AudioDeviceInfo.TYPE_BLE_HEADSET,
            AudioDeviceInfo.TYPE_BLE_SPEAKER,
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_USB_HEADSET,
            AudioDeviceInfo.TYPE_HEARING_AID,
            AudioDeviceInfo.TYPE_HDMI,
        )) {
            assertTrue(externalMediaOutput(type))
        }
    }

    @Test
    fun liveMultipointStatusOverridesCachedReadinessOnBothSurfaces() {
        val linked = setOf("AA", "BB")
        assertTrue(sourceAvailable("aa", linked, "AA", true) { false })
        assertTrue(!sourceAvailable("AA", linked, "aa", false) { true })
        assertTrue(sourceAvailable("BB", linked, "AA", false) { true })
        assertTrue(!sourceAvailable("CC", linked, "CC", true) { true })
        val models = mapOf("AA" to "SoundcoreA3947", "BB" to "SoundcoreA3968")
        assertEquals(setOf("BB"), sourceCandidates(models, linked, null, false) { true }.keys)
    }

    @Test
    fun firstHomeTapAfterSwitchAllowsOneSecondThenUsesPlatformTiming() {
        val taps = ControlTaps()
        assertTrue(!taps.press(0, true, 300))
        assertTrue(taps.press(1000, false, 300))
        assertTrue(!taps.press(1100, false, 300))
        assertTrue(!taps.press(1500, false, 300))
        assertTrue(taps.press(1750, false, 300))
        assertTrue(!taps.press(1800, true, 300))
        taps.reset()
        assertTrue(!taps.press(1900, false, 300))
    }

    @Test
    fun quickDisconnectExcludesPinnedAndOfflinePeers() {
        val peers = QuickSources(listOf("A", "B", "C"), listOf("A", "B"), emptyMap(), "A")
        assertTrue(!peers.mayDisconnect("A"))
        assertTrue(peers.mayDisconnect("B"))
        assertTrue(!peers.mayDisconnect("C"))
    }

    @Test
    fun avoidAskingForTheOutputTwice() {
        val ids = listOf("boom", "x20", "local")
        assertTrue(canPickOutput(ids, "boom", setOf("x20", "local")))
        assertEquals(false, canPickOutput(ids, "boom", setOf("local")))
        assertEquals(false, canPickOutput(ids, null, ids.toSet()))
        assertEquals(false, canPickOutput(listOf("local"), "local", emptySet()))
    }

    @Test
    fun disconnectRequiresOneActiveOriginalNameEvenIfPinned() {
        val peers = QuickSources(
            listOf("a", "b"),
            listOf("a", "b"),
            mapOf("b" to "Tablet"),
            "b",
            mapOf(
                "a" to "Tablet",
                "b" to "Phone",
            ),
        )
        assertEquals("a", peers.localPeer("tablet"))
        assertNull(peers.localPeer(null))
        assertNull(peers.copy(active = listOf("b")).localPeer("Tablet"))
        assertNull(peers.copy(rawNames = mapOf("a" to "Tablet", "b" to "Tablet")).localPeer("Tablet"))
        assertNull(peers.copy(active = listOf("a")).localPeer("Other"))
    }

    @Test
    fun onlyRouteToUniqueBluetoothNames() {
        val entries = listOf(AudioEntry("A", "X20", "Old", null), AudioEntry("B", "X20", "New", null))
        assertEquals("B", routeOwner(entries, "New"))
        assertNull(routeOwner(entries, "X20"))
        assertNull(routeOwner(entries, ""))
        assertNull(routeOwner(entries, "other"))
    }

    @Test
    fun onlyPreselectAnUnambiguousOutputOrTheOnlyDevice() {
        assertEquals("a", initialSourceDevice(setOf("a"), null))
        assertEquals("b", initialSourceDevice(setOf("a", "b"), "B"))
        assertNull(initialSourceDevice(setOf("a", "b"), "other"))
        assertNull(initialSourceDevice(setOf("a", "b"), null))
        assertNull(initialSourceDevice(emptySet(), "b"))
    }

    @Test
    fun companionAddressesIgnoreCaseButRequireExactDevice() {
        assertEquals(true, sameBluetoothDevice("aa:bb:cc:dd:ee:ff", "AA:BB:CC:DD:EE:FF"))
        assertEquals(false, sameBluetoothDevice("00:bb:cc:dd:ee:ff", "AA:BB:CC:DD:EE:FF"))
        assertEquals(false, sameBluetoothDevice(null, "AA:BB:CC:DD:EE:FF"))
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun noPeriodicReadsEvenOverAnIdleDay() = runTest {
        var reads = 0
        val trigger = RouteRefresh(this) { reads++ }
        repeat(30) { trigger.changed() }
        runCurrent()
        assertEquals(1, reads)
        advanceTimeBy(600)
        assertEquals(2, reads)
        advanceTimeBy(86_400_000)
        assertEquals(2, reads)
        trigger.changed()
        advanceTimeBy(600)
        assertEquals(4, reads)
    }

    @Test fun playbackWinsOverStaleRouteAndAmbiguityKeepsThePreviousHeadset() {
        val both = listOf(old, fresh)
        assertEquals("NEW", playbackAddress(setOf("NEW")) { error("stale route") })
        assertEquals("OLD", playbackAddress(emptySet()) { "OLD" })
        val ambiguous = playbackAddress(setOf("OLD", "NEW")) { error("not unique") }
        assertNull(ambiguous)
        assertEquals(fresh, actionTarget(both, ambiguous, fresh.session))
    }

    private val old = ActionTarget("s1", "OLD", 20, noise = true, peers = true)
    private val fresh = ActionTarget("s2", "NEW", 10, noise = true, peers = true)

    @Test fun podcastHandoffDisconnectAndReconnectKeepOneOwner() {
        val both = listOf(old, fresh)
        var owner = actionTarget(both, "old", null)
        assertEquals(old, owner)
        owner = actionTarget(both, "NEW", owner?.session)
        assertEquals(fresh, owner)
        assertEquals(fresh, actionTarget(both, null, owner?.session))
        assertEquals(fresh, actionTarget(both, "PHONE", owner?.session))
        assertEquals(old, actionTarget(listOf(old), "NEW", owner?.session))
        val reconnected = fresh.copy(session = "s3")
        assertEquals(reconnected, actionTarget(listOf(old, reconnected), "new", old.session))
        assertTrue(!acceptsAction("s3", "s3", "s2"))
        assertTrue(!acceptsAction("s2", "s3", "s2"))
        assertTrue(acceptsAction("s3", "s3", "s3"))
    }

    @Test fun singleControlSessionDoesNotNeedAudioOrMonitoring() {
        val disabled = old.copy(noise = false, peers = false)
        val candidates = listOf(disabled, fresh)
        assertEquals(fresh, actionTarget(candidates, "OLD", old.session))
        assertEquals(fresh, actionTarget(candidates, null, null))
        assertTrue(!needsRouting(candidates))
        assertTrue(!needsRouting(emptyList()))
        assertNull(actionTarget(listOf(disabled), "OLD", old.session))
        assertNull(actionTarget(emptyList(), null, "gone"))
        assertTrue(!acceptsAction(null, null, null))
    }

    @Test fun disjointCapabilitiesNeverCombineRowsAcrossHeadsets() {
        val noiseOnly = old.copy(peers = false)
        val peersOnly = fresh.copy(noise = false)
        val both = listOf(noiseOnly, peersOnly)
        assertTrue(needsRouting(both))
        assertEquals(noiseOnly, actionTarget(both, "OLD", fresh.session))
        assertEquals(peersOnly, actionTarget(both, "NEW", old.session))
        assertEquals(peersOnly, actionTarget(both, "SPEAKER", fresh.session))
        assertEquals(noiseOnly, actionTarget(both.reversed(), null, null))
    }

    @Test fun noiseOrderMatchesDashboard() {
        assertEquals(listOf("NoiseCanceling", "Normal", "Transparency"), noiseChoices)
    }

    @Test fun chooserOffersOnlyConnectedVerifiedDriversAndOmitsDisabledSessions() {
        val models = mapOf(
            "A" to "SoundcoreA3968",
            "B" to "SoundcoreA3968",
            "C" to "SoundcoreA3959",
            "D" to "SoundcoreA3118",
            "E" to "SoundcoreA31B1",
            "F" to "unknown",
        )
        val all = models.keys
        assertEquals(listOf("A", "B", "C"), sourceCandidates(models, all, "A", true) { true }.keys.toList())
        assertEquals(setOf("B", "C"), sourceCandidates(models, all, "A", false) { true }.keys)
        assertEquals("C", sourceCandidates(models, all - "A", "C", true) { false }.keys.singleOrNull())
        assertTrue(sourceCandidates(models, setOf("D", "E", "F"), "D", true) { true }.isEmpty())
    }

    @Test fun onlyExactSessionsAcceptActionsDuringHandoff() {
        for (displayed in listOf(null, "old", "new")) {
            for (selected in listOf(null, "old", "new")) {
                for (request in listOf(null, "old", "new")) {
                    val expected = request != null && request == selected && request == displayed
                    assertEquals(expected, acceptsAction(displayed, selected, request))
                }
            }
        }
    }

    @Test fun excludeBetaAndOnlyUseSavedValidSymbols() {
        assertTrue("SoundcoreA3968" in sourceModels)
        assertTrue(listOf("SoundcoreA3118", "SoundcoreA31B1", "unknown").none { it in sourceModels })
        assertEquals("tablet", sourceIcon("Galaxy Tab", null))
        assertEquals("tablet", sourceIcon("Tab S6 Lite", null))
        assertEquals("phone", sourceIcon("POCOX7P", null))
        assertEquals("phone", sourceIcon("moto g pro", null))
        assertEquals("pc", sourceIcon("GPC5", null))
        assertEquals("laptop", sourceIcon("Nbook", null))
        assertEquals("laptop", sourceIcon("M-Book", null))
        assertEquals("music", sourceIcon("Other 123", null))
        assertEquals("laptop", sourceIcon("Laptop", "missing"))
        assertEquals("pc", sourceIcon("Tablet", "pc"))
    }

    @Test fun slotsFollowSavedOrderRegardlessOfConnectionAndPin() {
        val order = listOf("a", "b", "c", "d", "e")
        assertEquals(listOf("a", "c", "d"), quickSlots(order, "b"))
        assertEquals(listOf("a", "b", "c"), quickSlots(order, "e"))
        assertEquals(listOf("a"), quickSlots(order.take(2), "b"))
        assertEquals("b", identifyHost(order.take(2), mapOf("a" to "guest", "b" to "TAB"), setOf("Tab")))
        assertNull(identifyHost(order.take(2), mapOf("a" to "Tab", "b" to "TAB"), setOf("Tab")))
    }

    @Test fun neverGuessWhichActiveSourceToRelease() {
        val state = QuickSources(listOf("a", "b", "c"), listOf("a", "b"), emptyMap(), null)
        assertTrue(state.ambiguous)
        assertEquals("b", state.copy(pin = "b").keep)
        assertEquals("a", state.copy(active = listOf("a")).keep)
        assertEquals(listOf("c"), state.targets)
    }

    @Test fun audioRoutingPreconditions() {
        fun next(
            permission: Boolean = true,
            state: Int = BluetoothAdapter.STATE_ON,
            bond: Int = BluetoothDevice.BOND_BONDED,
            linked: Boolean = false,
            modern: Boolean = true,
        ) = audioStep(permission, state, bond, linked, modern)
        assertEquals(AudioStep.PERMISSION, next(permission = false))
        assertEquals(AudioStep.SETTINGS, next(state = BluetoothAdapter.STATE_OFF))
        assertEquals(AudioStep.WAIT, next(state = BluetoothAdapter.STATE_TURNING_ON))
        assertEquals(AudioStep.WAIT, next(bond = BluetoothDevice.BOND_BONDING))
        assertEquals(AudioStep.PAIR, next(bond = BluetoothDevice.BOND_NONE))
        assertEquals(AudioStep.OPEN, next(linked = true, modern = false))
        assertEquals(AudioStep.SETTINGS, next(modern = false))
        assertEquals(AudioStep.DIRECT, next())
    }
}
