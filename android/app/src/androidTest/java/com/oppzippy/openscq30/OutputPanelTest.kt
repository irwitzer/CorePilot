package com.oppzippy.openscq30

import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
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
