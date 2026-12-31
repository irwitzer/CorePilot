package com.oppzippy.openscq30.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PilotRulesTest {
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
