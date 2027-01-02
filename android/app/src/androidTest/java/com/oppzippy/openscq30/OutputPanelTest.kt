package com.oppzippy.openscq30

import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.oppzippy.openscq30.ui.Accent
import com.oppzippy.openscq30.ui.ControlCenterPanel
import com.oppzippy.openscq30.ui.MultipointSourceRow
import com.oppzippy.openscq30.ui.OutputItem
import com.oppzippy.openscq30.ui.OutputPanel
import com.oppzippy.openscq30.ui.PilotColors
import com.oppzippy.openscq30.ui.tr
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Assert.assertEquals
import org.junit.Test

@HiltAndroidTest
class OutputPanelTest : IsolatedUiTest() {
    @Test
    fun multipointKeepsPinnedAndUnpairedSourcesReadOnly() {
        val clicks = mutableListOf<String>()
        val disconnect = tr("Trennen", "Disconnect")
        composeRule.setContent {
            PilotColors(true, Accent.Petrol) {
                ControlCenterPanel("OwlSwitch", "Multipoint", "X20 Neu", footer = {}) {
                    MultipointSourceRow("POCO", "phone", true, true, true) { error("Pinned") }
                    MultipointSourceRow("Tab", "tablet", true, true, false) { clicks.add("Tab") }
                    MultipointSourceRow("GPC5", "pc", false, true, false) { clicks.add("GPC5") }
                    MultipointSourceRow("Moto", "phone", false, false, false) { error("Unpaired") }
                }
            }
        }
        composeRule.onNodeWithText("Multipoint").assertExists()
        composeRule.onNodeWithText("X20 Neu").assertExists()
        composeRule.onNodeWithText("POCO").assertHasNoClickAction()
        composeRule.onNodeWithContentDescription("POCO · $disconnect").assertDoesNotExist()
        composeRule.onNodeWithText("Moto").assertHasNoClickAction()
        composeRule.onNodeWithText(tr("Nicht gekoppelt", "Not paired")).assertExists()
        composeRule.onNodeWithText("Tab").assertHasNoClickAction()
        composeRule.onNodeWithContentDescription("Tab · $disconnect").performClick()
        composeRule.onNodeWithText("GPC5").performClick()
        assertEquals(listOf("Tab", "GPC5"), clicks)
    }

    @Test
    fun multipointOnlyShowsTheCurrentFooterAndUsesSourceArtwork() {
        val page = androidx.compose.runtime.mutableStateOf(0)
        val loading = androidx.compose.runtime.mutableStateOf(true)
        composeRule.setContent {
            PilotColors(true, Accent.Petrol) {
                com.oppzippy.openscq30.ui.MultipointFrame(page.value, loading.value, {}) {
                    ControlCenterPanel("OwlSwitch", "Multipoint", page = page.value, footer = {
                        if (page.value == 1) androidx.compose.material3.Text("Back")
                        androidx.compose.material3.Text("Open app")
                    }) {
                        MultipointSourceRow("M-Book", "laptop", false, true, false) {}
                        MultipointSourceRow("Unknown", "music", false, false, false) {}
                    }
                }
            }
        }
        val open = composeRule.onNodeWithText("Open app")
        open.assertDoesNotExist()
        composeRule.runOnIdle { loading.value = false }
        open.assertExists()
        composeRule.onNodeWithTag("source-laptop", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("source-music", useUnmergedTree = true).assertExists()
        composeRule.mainClock.autoAdvance = false
        composeRule.runOnIdle { page.value = 1 }
        composeRule.mainClock.advanceTimeBy(64)
        open.assertExists()
        composeRule.onNodeWithText("Back").assertExists()
        composeRule.runOnIdle { page.value = 0 }
        composeRule.mainClock.advanceTimeBy(64)
        open.assertExists()
        composeRule.onNodeWithText("Back").assertDoesNotExist()
        composeRule.mainClock.autoAdvance = true
    }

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

    @Test
    fun transferSurvivesBriefLossButReleasesVanishedTargets() {
        val pending = androidx.compose.runtime.mutableStateOf<String?>("A")
        val selected = androidx.compose.runtime.mutableStateOf("local")
        val available = androidx.compose.runtime.mutableStateOf(false)
        val results = mutableListOf<String>()
        composeRule.setContent {
            com.oppzippy.openscq30.ui.TransferMonitor(
                pending.value,
                selected.value,
                available.value,
                confirmed = { results.add("ok") },
                rejected = {
                    results.add(it)
                    pending.value = null
                },
            )
        }
        composeRule.mainClock.autoAdvance = false
        composeRule.mainClock.advanceTimeBy(400)
        composeRule.runOnIdle { available.value = true }
        composeRule.mainClock.advanceTimeBy(700)
        assertEquals(emptyList<String>(), results)
        composeRule.runOnIdle { available.value = false }
        composeRule.mainClock.advanceTimeBy(1000)
        assertEquals(listOf("A"), results)
        composeRule.runOnIdle { pending.value = "B" }
        composeRule.mainClock.advanceTimeBy(200)
        composeRule.runOnIdle { selected.value = "B" }
        composeRule.mainClock.advanceTimeBy(5000)
        assertEquals(listOf("A", "ok"), results)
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
