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
    fun onlyAConfirmedSideStartsOnePulse() {
        val calls = mutableListOf<Boolean>()
        composeRule.setContent {
            PilotColors(true, Accent.Petrol) {
                EarbudFinder("X20") { calls.add(it) }
            }
        }
        composeRule.onNodeWithText(tr("Links", "Left")).performClick()
        composeRule.onNodeWithText(tr("Abbrechen", "Cancel")).performClick()
        composeRule.onNodeWithText(tr("Rechts", "Right")).performClick()
        composeRule.runOnIdle { assertEquals(emptyList<Boolean>(), calls) }
        composeRule.onNodeWithText(tr("Suchton starten", "Play tone")).performClick()
        composeRule.runOnIdle { assertEquals(listOf(true), calls) }
    }
}
