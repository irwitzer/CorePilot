package com.oppzippy.openscq30

import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.oppzippy.openscq30.ui.Accent
import com.oppzippy.openscq30.ui.EarbudFinder
import com.oppzippy.openscq30.ui.PilotColors
import com.oppzippy.openscq30.ui.tr
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@HiltAndroidTest
class EarbudFinderTest : EmptyActivityTestBase() {
    @Test
    fun bothX20PairsOfferFinderRegardlessOfMediaAndNeverSharePlayback() {
        val first = "11:22:33:44:55:66"
        val second = "11:22:33:44:55:77"
        val selected = androidx.compose.runtime.mutableStateOf(first)
        val model = androidx.compose.runtime.mutableStateOf("SoundcoreA3968")
        val stops = mutableListOf<String>()
        val calls = mutableListOf<Pair<String, Boolean>>()
        composeRule.setContent {
            PilotColors(true, Accent.Petrol) {
                val id = selected.value
                com.oppzippy.openscq30.ui.deviceselection.DeviceTools(model.value, id, id == first) {
                    calls.add(id to it.right)
                    it.active = true
                    it.stop.await()
                    stops.add(id)
                    true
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
        assertEquals(listOf(first, second), stops)
    }

    @Test
    fun holdsEachSideForTwelveSecondsAndStopsOnce() {
        val calls = mutableListOf<Boolean>()
        val stops = mutableListOf<Boolean>()
        composeRule.setContent {
            PilotColors(true, Accent.Petrol) {
                EarbudFinder("X20") {
                    calls.add(it.right)
                    it.active = true
                    it.stop.await()
                    stops.add(it.right)
                    true
                }
            }
        }
        composeRule.mainClock.autoAdvance = false
        for (right in listOf(false, true)) {
            val leftLabel = tr("Links", "Left")
            val rightLabel = tr("Rechts", "Right")
            composeRule.onNodeWithText(if (right) rightLabel else leftLabel).performClick()
            composeRule.mainClock.advanceTimeBy(12000)
            composeRule.onNodeWithText(if (right) leftLabel else rightLabel).assertIsNotEnabled()
            composeRule.onNodeWithText(tr("Suchton läuft …", "Playing tone …")).assertExists()
            assertEquals(stops.size + 1, calls.size)
            composeRule.onNodeWithText(tr("Stopp", "Stop")).performClick()
            composeRule.mainClock.advanceTimeBy(1500)
            composeRule.onNodeWithText(tr("Suchton beendet", "Tone stopped")).assertExists()
            assertEquals(calls, stops)
        }
        assertEquals(listOf(false, true), calls)
    }

    @Test
    fun pendingActivationCanStopAndMissingConfirmationIsVisible() {
        composeRule.setContent {
            PilotColors(true, Accent.Petrol) {
                EarbudFinder("X20") {
                    it.stop.await()
                    null
                }
            }
        }
        composeRule.onNodeWithText(tr("Links", "Left")).performClick()
        composeRule.onNodeWithText(tr("Suchton wird gestartet …", "Starting tone …")).assertExists()
        composeRule.onNodeWithText(tr("Stopp", "Stop")).performClick()
        composeRule.onNodeWithText(tr("Stopp nicht bestätigt.", "Stop unconfirmed."), substring = true).assertExists()
        composeRule.onNodeWithText(tr("Suchton beendet", "Tone stopped")).assertDoesNotExist()
    }

    @Test
    fun pauseStopsAndResumeDoesNotRestart() {
        val calls = mutableListOf<Boolean>()
        var stopped = false
        composeRule.setContent {
            PilotColors(true, Accent.Petrol) {
                EarbudFinder("X20") {
                    calls.add(it.right)
                    it.active = true
                    it.stop.await()
                    stopped = true
                    true
                }
            }
        }
        composeRule.onNodeWithText(tr("Rechts", "Right")).performClick()
        composeRule.onNodeWithText(tr("Stopp", "Stop")).assertExists()
        val scenario = composeRule.activityRule.scenario
        scenario.moveToState(androidx.lifecycle.Lifecycle.State.STARTED)
        scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED)
        composeRule.onNodeWithText(tr("Stopp", "Stop")).assertDoesNotExist()
        assertTrue(stopped)
        assertEquals(listOf(true), calls)
    }
}
