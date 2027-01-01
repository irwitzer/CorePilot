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
