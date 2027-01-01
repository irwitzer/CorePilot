package com.oppzippy.openscq30.ui

import android.bluetooth.BluetoothProfile
import com.oppzippy.openscq30.ui.deviceselection.sig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioProfilesTest {
    private val a2dp = BluetoothProfile.A2DP
    private val calls = BluetoothProfile.HEADSET
    private val le = BluetoothProfile.LE_AUDIO

    @Test
    fun callsOnlyIsNotMediaAndOtherDevicesDoNotMaskLoss() {
        val signals = ProfileSnapshot(mapOf(a2dp to setOf("BB"), calls to setOf("AA"), le to setOf("CC")))
        assertEquals(setOf("AA", "BB", "CC"), signals.reachable)
        assertEquals(setOf("BB", "CC"), signals.media)
        assertEquals(setOf(calls), signals.connected("aa"))
        assertFalse(signals.lost("aa", setOf(a2dp, calls)))
        assertTrue(signals.lost("dd", setOf(le)))
    }

    @Test
    fun missingProfileNeverConfirmsDisconnect() {
        val snapshot = ProfileSnapshot(mapOf(calls to emptySet()))
        assertEquals(null, snapshot.media)
        assertFalse(snapshot.lost("AA", setOf(a2dp, calls)))
        assertFalse(snapshot.lost("AA", emptySet()))
        assertFalse(ProfileSnapshot().lost("AA", setOf(calls)))
        assertTrue(snapshot.lost("AA", setOf(calls)))
    }

    @Test
    fun cachedServicesDoNotImplyLiveLinks() {
        val services = listOf(0x110b, 0x110d, 0x110c, 0x110e, 0x110f, 0x1108, 0x111e).map(::sig).toSet()
        assertEquals(
            listOf(ProfileLabel("A2DP", false), ProfileLabel("HFP/HSP", true), ProfileLabel("AVRCP", false)),
            profileLabels(setOf(calls), services),
        )
        assertEquals(
            listOf(ProfileLabel("A2DP", true), ProfileLabel("LE Audio", true)),
            profileLabels(setOf(le, a2dp), emptySet()),
        )
        assertTrue(profileLabels(emptySet(), setOf(sig(0x1101))).isEmpty())
    }

    @Test
    fun codecOrderUnaffectedByNegotiation() {
        val first = CodecReading(0, setOf(0, 1, 4))
        assertEquals(listOf(1, 4, 0), first.choices)
        assertEquals(first.choices, CodecReading(1, setOf(4, 1, 0)).choices)
        assertEquals(listOf(0), CodecReading(0).choices)
    }

    @Test
    fun carouselWrapsWithoutAutomaticOutputAction() {
        val destinations = mutableListOf<String>()
        val devices = orderedDevices(listOf("AA", "BB", "CC"), "CC,AA")
        val carousel = DeviceCarousel(devices, "CC", destinations::add)
        carousel.step(-1)
        carousel.step(1)
        DeviceCarousel(listOf("AA"), "AA", destinations::add).step(1)
        assertEquals(listOf("BB", "AA"), destinations)
    }
}
