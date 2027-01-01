package com.oppzippy.openscq30

import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.oppzippy.openscq30.ui.Accent
import com.oppzippy.openscq30.ui.OutputItem
import com.oppzippy.openscq30.ui.OutputPanel
import com.oppzippy.openscq30.ui.PilotColors
import com.oppzippy.openscq30.ui.tr
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Assert.assertEquals
import org.junit.Test

@HiltAndroidTest
class OutputPanelTest : EmptyActivityTestBase() {
    @Test
    fun localArtworkMatchesFormFactor() {
        val tablet = androidx.compose.runtime.mutableStateOf(false)
        composeRule.setContent {
            PilotColors(tablet.value, Accent.Petrol) {
                val local = OutputItem("local", "Local", if (tablet.value) "tablet" else "phone")
                OutputPanel(listOf(local), "local", emptySet(), null, null, {}) {}
            }
        }
        composeRule.onNodeWithTag("output-phone", useUnmergedTree = true).assertExists()
        composeRule.runOnIdle { tablet.value = true }
        composeRule.onNodeWithTag("output-tablet", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("output-phone", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun emptyPanelKeepsAndroidPicker() {
        var opened = false
        composeRule.setContent {
            PilotColors(true, Accent.Petrol) {
                OutputPanel(emptyList(), null, emptySet(), null, null, { opened = true }) {}
            }
        }
        composeRule.onNodeWithText(tr("Keine Ausgabe verfügbar", "No output available")).assertExists()
        composeRule.onNodeWithText(tr("In Android öffnen", "Open in Android")).performClick()
        assertEquals(true, opened)
    }

    private val devices = listOf(OutputItem("a", "X20 Alt", "bt"), OutputItem("b", "X20 Neu", "bt"))

    @Test
    fun outputAndSystemActionsStayDistinct() {
        val clicks = mutableListOf<String>()
        composeRule.setContent {
            PilotColors(true, Accent.Petrol) {
                OutputPanel(devices, "a", setOf("b"), null, null, { clicks.add("system") }) { clicks.add(it) }
            }
        }
        composeRule.onNodeWithText("X20 Alt").assertIsSelected()
        composeRule.onNodeWithText("X20 Neu").performClick()
        composeRule.onNodeWithText(tr("In Android öffnen", "Open in Android")).performClick()
        assertEquals(listOf("b", "system"), clicks)
    }

    @Test
    fun pendingBlocksDoubleTap() {
        composeRule.setContent {
            PilotColors(false, Accent.Petrol) {
                OutputPanel(devices, "a", setOf("b"), "b", null, {}) {}
            }
        }
        composeRule.onNodeWithText("X20 Neu").assertIsNotEnabled()
        composeRule.onNodeWithText("X20 Alt").assertIsNotEnabled()
    }
}
