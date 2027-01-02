package com.oppzippy.openscq30.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class DashboardLayoutTest {
    @Test
    fun disabledCardsKeepTheirPositionAndHiddenState() {
        val timer = CardId.TIMER
        val beta = CardId.EXPERIMENT
        val shown = setOf(timer, CardId.PRESETS)
        val all = shown + beta
        val initial = DashboardLayout.parse("TIMER,EXPERIMENT,PRESETS,TIMER,OLD", setOf("EXPERIMENT"))
        val moved = initial.move(timer, 1, shown)
        assertEquals(listOf(CardId.PRESETS, timer), moved.visible(all))
        assertEquals(listOf(CardId.PRESETS, beta, timer), moved.toggle(beta).visible(all))
        assertEquals(moved, moved.move(timer, 1, shown))
        assertEquals(CardId.PROMPT, moved.order.filterNot { it in boomCards }.last())
        assertFalse(beta in moved.toggle(beta).visible(shown))
    }
}
