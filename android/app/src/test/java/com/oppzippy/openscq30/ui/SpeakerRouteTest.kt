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

    @Test fun resolvesOnlySelectedSpeaker() {
        assertTrue(matchesSamsungRoute(pair, "aa", active.name, placeholder.name))
        assertFalse(matchesSamsungRoute(pair, "BB", active.name, placeholder.name))
        assertFalse(matchesSamsungRoute(pair, "AA", null, placeholder.name))
        assertFalse(matchesSamsungRoute(pair, "AA", "Motion Boom", placeholder.name))
    }

    @Test fun rejectsAmbiguousOutputs() {
        assertFalse(matchesSamsungRoute(listOf(active, active), "AA", active.name, placeholder.name))
        assertFalse(matchesSamsungRoute(listOf(active, MediaSink("BB", "Other")), "AA", active.name, placeholder.name))
        assertFalse(matchesSamsungRoute(pair + active, "AA", active.name, placeholder.name))
    }
}
