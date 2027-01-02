package com.oppzippy.openscq30

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.oppzippy.openscq30.ui.Accent
import com.oppzippy.openscq30.ui.CellReading
import com.oppzippy.openscq30.ui.ChargeSummary
import com.oppzippy.openscq30.ui.CodecAction
import com.oppzippy.openscq30.ui.EarbudFinder
import com.oppzippy.openscq30.ui.PilotColors
import com.oppzippy.openscq30.ui.base
import com.oppzippy.openscq30.ui.paper
import com.oppzippy.openscq30.ui.tr
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@HiltAndroidTest
class DeviceReadingsScreenTest : EmptyActivityTestBase() {
    @Test
    fun narrowLayoutKeepsEarbudsSideBySideWithCaseBelow() {
        composeRule.setContent {
            PilotColors(true, Accent.Petrol) {
                Column(
                    Modifier.width(318.dp).background(base).verticalScroll(rememberScrollState()).padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ChargeSummary(
                        "SoundcoreA3968",
                        listOf(
                            CellReading("batteryLevelLeft", 80, "80 %", tr("Lädt", "Charging")),
                            CellReading("batteryLevelRight", 60, "60 %", tr("Lädt nicht", "Not charging")),
                            CellReading("caseBatteryLevel", 40, "40 %", null),
                        ),
                    )
                    Column(
                        Modifier.background(
                            paper,
                            RoundedCornerShape(20.dp),
                        ).padding(horizontal = 16.dp, vertical = 7.dp),
                    ) {
                        CodecAction("AAC", true) {}
                    }
                    EarbudFinder("Sport X20 · 12:34") { error("No live search in a layout test") }
                }
            }
        }
        val left = composeRule.onNodeWithTag("batteryLevelLeft").assertHasNoClickAction().getUnclippedBoundsInRoot()
        val right = composeRule.onNodeWithTag("batteryLevelRight").assertHasNoClickAction().getUnclippedBoundsInRoot()
        assertEquals(left.top, right.top)
        assertTrue(left.right < right.left)
        assertTrue(composeRule.onNodeWithText("40 %").assertIsDisplayed().getUnclippedBoundsInRoot().top > left.bottom)
        composeRule.onNodeWithText("AAC").assertHasClickAction()
        if (InstrumentationRegistry.getArguments().getString("preview") == "true") {
            val bitmap = composeRule.onRoot().captureToImage().asAndroidBitmap()
            composeRule.activity.openFileOutput("readings.png", 0).use {
                bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
            }
        }
    }

    @Test
    fun singleBatteryDoesNotShowExtraCellsOrAnInventedPercentage() {
        composeRule.setContent {
            PilotColors(false, Accent.Petrol) {
                ChargeSummary("Unknown", listOf(CellReading("batteryLevel", null, "Unavailable", null)))
            }
        }
        composeRule.onNodeWithTag("batteryLevel").assertIsDisplayed().assertHasNoClickAction()
        composeRule.onNodeWithText("Unavailable").assertIsDisplayed()
        composeRule.onNodeWithTag("batteryLevelLeft").assertDoesNotExist()
        composeRule.onNodeWithTag("batteryLevelRight").assertDoesNotExist()
        composeRule.onNodeWithText("%", substring = true).assertDoesNotExist()
    }

    @Test
    fun codecLabelOnlyPromisesAChangeWhenAvailable() {
        var editable by mutableStateOf(false)
        var calls = 0
        composeRule.setContent {
            PilotColors(false, Accent.Petrol) {
                CodecAction("AAC", editable) { calls++ }
            }
        }
        composeRule.onNodeWithText("Details").assertHasClickAction().performClick()
        composeRule.runOnIdle { editable = true }
        composeRule.onNodeWithText(tr("Ändern", "Change")).assertHasClickAction().performClick()
        composeRule.runOnIdle { assertEquals(2, calls) }
    }
}
