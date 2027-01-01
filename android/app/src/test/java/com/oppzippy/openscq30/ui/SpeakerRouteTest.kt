package com.oppzippy.openscq30.ui

import com.oppzippy.openscq30.ui.deviceselection.MediaSink
import com.oppzippy.openscq30.ui.deviceselection.matchesSamsungRoute
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeakerRouteTest {
    private val active = MediaSink("AA", "Select 4 Go")
    private val placeholder = MediaSink("BB", "SM-P619")
    private val pair = listOf(placeholder, active)

    @Test fun onlyVerifiedSpeakerServicesCanDisconnect() {
        val boom = java.util.UUID.fromString("0cf12d31-fac3-4553-bd80-d6832e7b3118")
        val go = java.util.UUID.fromString("0cf12d31-fac3-4553-bd80-d6832e7b31b1")
        val generic = java.util.UUID.fromString("00001101-0000-1000-8000-00805f9b34fb")
        fun frame(vararg ids: java.util.UUID) =
            com.oppzippy.openscq30.features.soundcoredevice.SpeakerLink.command(ids.toList())
                ?.joinToString("") { "%02x".format(it) }
        org.junit.Assert.assertEquals("08ee00000001810a0082", frame(boom))
        org.junit.Assert.assertEquals("08ee00000001930a0094", frame(generic, go))
        org.junit.Assert.assertNull(frame(generic))
        org.junit.Assert.assertNull(frame(go, boom))
    }

    @Test fun recognizesExactBoomModelOnly() {
        assertTrue(isBoomTwo(" UE Boom 2 "))
        assertFalse(isBoomTwo("UE BOOM 3"))
        assertFalse(isBoomTwo("UE BOOM 2 Plus"))
        assertFalse(isBoomTwo(null))
    }

    @Test fun resolvesOnlySelectedSpeaker() {
        assertTrue(matchesSamsungRoute(pair, "aa", active.name, placeholder.name))
        assertFalse(matchesSamsungRoute(pair, "BB", active.name, placeholder.name))
        assertFalse(matchesSamsungRoute(pair, "AA", null, placeholder.name))
        assertFalse(matchesSamsungRoute(pair, "AA", "Motion Boom", placeholder.name))
    }

    @Test fun usesSelectedRouteWithTwoNamedSamsungEndpoints() {
        val named = listOf(active, MediaSink("BB", "UE BOOM 2"))
        assertTrue(matchesSamsungRoute(named, "BB", "UE BOOM 2", placeholder.name))
        assertFalse(matchesSamsungRoute(named, "AA", "UE BOOM 2", placeholder.name))
    }

    @Test fun rejectsAmbiguousOutputs() {
        assertFalse(matchesSamsungRoute(listOf(active, active), "AA", active.name, placeholder.name))
        assertFalse(
            matchesSamsungRoute(listOf(active, MediaSink("BB", active.name)), "AA", active.name, placeholder.name),
        )
        assertFalse(matchesSamsungRoute(pair + active, "AA", active.name, placeholder.name))
    }
}
