package com.oppzippy.openscq30

import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.oppzippy.openscq30.ui.Accent
import com.oppzippy.openscq30.ui.EarbudFinder
import com.oppzippy.openscq30.ui.PilotColors
import com.oppzippy.openscq30.ui.tr
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Assert.assertEquals
import org.junit.Test

@HiltAndroidTest
class EarbudFinderTest : EmptyActivityTestBase() {
    @Test
    fun bothX20PairsOfferFinderRegardlessOfMediaAndNeverSharePlayback() {
        val first = "11:22:33:44:55:66"
        val second = "11:22:33:44:55:77"
        val selected = androidx.compose.runtime.mutableStateOf(first)
        val model = androidx.compose.runtime.mutableStateOf("SoundcoreA3968")
        val calls = mutableListOf<Pair<String, Boolean>>()
        composeRule.setContent {
            PilotColors(true, Accent.Petrol) {
                val id = selected.value
                com.oppzippy.openscq30.ui.deviceselection.DeviceTools(model.value, id, id == first) {
                    calls.add(id to it)
                }
            }
        }
        composeRule.mainClock.autoAdvance = false
        val title = composeRule.onNodeWithText(tr("Gerät finden", "Find device"))
        title.assertExists()
        composeRule.onNodeWithText(tr("Links", "Left")).performClick()
        composeRule.mainClock.advanceTimeBy(60)
        composeRule.runOnIdle { selected.value = second }
        composeRule.mainClock.advanceTimeBy(800)
        title.assertExists()
        composeRule.onNodeWithText(tr("Stopp", "Stop")).assertDoesNotExist()
        composeRule.onNodeWithText(tr("Rechts", "Right")).performClick()
        composeRule.mainClock.advanceTimeBy(60)
        composeRule.runOnIdle { model.value = "SoundcoreA3118" }
        composeRule.mainClock.advanceTimeBy(800)
        title.assertDoesNotExist()
        assertEquals(listOf(first to false, second to true), calls)
    }

    @Test
    fun repeatsOnlySelectedSideUntilStopped() {
        val calls = mutableListOf<Boolean>()
        composeRule.setContent {
            PilotColors(true, Accent.Petrol) {
                EarbudFinder("X20") { calls.add(it) }
            }
        }
        composeRule.mainClock.autoAdvance = false
        for (right in listOf(false, true)) {
            calls.clear()
            composeRule.onNodeWithText(if (right) tr("Rechts", "Right") else tr("Links", "Left")).performClick()
            composeRule.mainClock.advanceTimeBy(500)
            composeRule.onNodeWithText(tr("Stopp", "Stop")).performClick()
            composeRule.mainClock.advanceTimeBy(1500)
            composeRule.runOnIdle { assertEquals(listOf(right, right), calls) }
        }
    }
}
