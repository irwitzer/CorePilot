package com.oppzippy.openscq30.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PilotRulesTest {
    @Test fun savedDevicesExcludeDemoAndPreserveIdenticalModels() {
        val first = com.oppzippy.openscq30.lib.wrapper.PairedDevice("a", "SoundcoreA3968", false)
        val second = com.oppzippy.openscq30.lib.wrapper.PairedDevice("b", "SoundcoreA3968", false)
        val demo = com.oppzippy.openscq30.lib.wrapper.PairedDevice("c", "SoundcoreA3968", true)
        assertEquals(listOf(second, first), savedAudio(listOf(first, demo, second), "b"))
        assertTrue(savedAudio(listOf(demo), null).isEmpty())
    }

    @Test fun startOptions() {
        assertEquals(PilotTab.Home, startTab(null))
        assertEquals(PilotTab.Home, startTab("More"))
        assertEquals(PilotTab.Home, startTab("invalid"))
        assertEquals(PilotTab.Sound, startTab("Sound"))
        assertEquals(PilotTab.Devices, startTab("Devices"))
    }

    @Test fun staleTargets() {
        val options = listOf("a", "b", "c")
        val active = options.take(2)
        assertTrue(canSwitch(options, active, "a", "c", "b"))
        assertFalse(canSwitch(options, active, "a", "c", null))
        assertFalse(canSwitch(options, active, "b", "a", "a"))
        assertFalse(canSwitch(options, active, "b", "d", "a"))
        assertFalse(canSwitch(options, active, "c", "b", "a"))
    }
}
