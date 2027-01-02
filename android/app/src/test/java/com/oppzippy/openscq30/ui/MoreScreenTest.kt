package com.oppzippy.openscq30.ui

import com.oppzippy.openscq30.lib.wrapper.Setting
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MoreScreenTest {
    @Test
    fun onlyMediaOrHeldControlsQualifyForBothCarousels() {
        assertFalse(isCarouselMember("off", emptySet(), emptySet()))
        assertFalse(isCarouselMember("standby", null, emptySet()))
        assertTrue(isCarouselMember("AA", null, setOf("AA")))
        assertTrue(isCarouselMember("bb", setOf("BB"), emptySet()))
        assertEquals(listOf("AA", "BB"), orderedDevices(listOf("BB", "AA", "BB"), "off,AA"))
    }

    @Test
    fun reconnectMovesOneDeviceAndForgettingRemovesIt() {
        val known = listOf("A", "B", "C", "D", "E", "F", "G")
        val previous = listOf("B", "A", "gone")
        val recent = recentDevices(previous, listOf("A"), known)
        assertEquals(listOf("A", "B"), recent)
        assertEquals(listOf("A", "B", "C", "D", "E", "F"), homeShortcuts(known, recent))
        assertEquals(listOf("B"), recentDevices(recent, emptyList(), known - "A"))
    }

    @Test
    fun boomCardsRemainIndependentAndDoNotBreakOlderLayouts() {
        assertEquals(boomCards, basicCards("UE BOOM 2"))
        assertTrue(basicCards("ACTON BLUETOOTH").isEmpty())
        val old = DashboardLayout.parse("PRESETS,TIMER", setOf("TIMER"))
        val edited = old.toggle(CardId.SOUND_PROFILE).reorder(CardId.ALARM, CardId.SPEAKER, boomCards)
        assertEquals(listOf(CardId.ALARM, CardId.SPEAKER), edited.visible(boomCards))
        assertEquals(listOf(CardId.PRESETS), edited.visible(setOf(CardId.TIMER, CardId.PRESETS)))
        assertEquals(
            edited,
            DashboardLayout.parse(
                edited.order.joinToString(",") {
                    it.name
                },
                edited.hidden.map { it.name }.toSet(),
            ),
        )
    }

    @Test
    fun unscaledBatteryStepsAreNeverDisplayedAsPercentages() {
        val raw = listOf("batteryLevel" to Setting.InformationSetting("5", "5"))
        assertTrue(deviceReadings(raw, false).cells.isEmpty())
        assertTrue(deviceReadings(raw, false, 101).cells.isEmpty())
        assertEquals("70 %", deviceReadings(raw, false, 70).cells.single().label)
        val fraction = listOf("batteryLevel" to Setting.InformationSetting("2/5", "2"))
        assertEquals(40, deviceReadings(fraction, false, 70).cells.single().percent)
    }

    @Test
    fun acceptedRequestStillRequiresProfileConfirmation() = runTest {
        var attempts = 0
        assertFalse(
            awaitMediaLink({ false }) {
                attempts++
                true
            },
        )
        assertEquals(1, attempts)
        assertTrue(awaitMediaLink({ true }) { error("Already connected") })
    }

    @Test
    fun rejectedRequestRetriesOnlyOnceAndCanRecover() = runTest {
        var attempts = 0
        assertTrue(
            awaitMediaLink({ attempts == 2 }) {
                attempts++
                false
            },
        )
        assertEquals(2, attempts)
    }
}
