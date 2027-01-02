package com.oppzippy.openscq30

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import com.oppzippy.openscq30.ui.Accent
import com.oppzippy.openscq30.ui.BoomProfileCard
import com.oppzippy.openscq30.ui.DeviceCarousel
import com.oppzippy.openscq30.ui.PilotColors
import com.oppzippy.openscq30.ui.SoundPage
import com.oppzippy.openscq30.ui.deviceselection.AudioEntry
import com.oppzippy.openscq30.ui.tr
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Assert.assertEquals
import org.junit.Test

@HiltAndroidTest
class SoundPageTest : EmptyActivityTestBase() {
    @Test
    fun soundFollowsCarouselAndDistinguishesReleasedControlsFromBasicMode() {
        var address by mutableStateOf("A")
        var requested = ""
        composeRule.setContent {
            PilotColors(true, Accent.Petrol) {
                val basic = address == "A"
                SoundPage(
                    AudioEntry(
                        address,
                        if (basic) "ACTON" else "Sport X20",
                        "Test $address",
                        if (basic) null else "SoundcoreA3968",
                    ),
                    null,
                    DeviceCarousel(listOf("A", "B", "C"), address) { address = it },
                    demo = false,
                    media = true,
                    connecting = false,
                    released = !basic,
                    retry = if (basic) {
                        null
                    } else {
                        { requested = address }
                    },
                ) {}
            }
        }
        val device = composeRule.onNodeWithTag("sound-device")
        val take = composeRule.onNodeWithText(tr("Steuerung übernehmen", "Take control"))
        composeRule.onNodeWithText(tr("Keine Klangsteuerung verfügbar", "Sound controls unavailable")).assertExists()
        composeRule.onNodeWithText("Equalizer").assertDoesNotExist()
        take.assertDoesNotExist()
        device.performTouchInput { swipeLeft() }
        composeRule.onNodeWithText("Test B").assertIsDisplayed()
        take.performScrollTo().performClick()
        composeRule.runOnIdle { assertEquals("B", requested) }
        device.performScrollTo().performTouchInput { swipeRight() }
        take.assertDoesNotExist()
    }

    @Test
    fun boomOnlyMarksConfirmedProfileAndAllowsRefreshAfterFailure() {
        var preset by mutableStateOf<Int?>(0)
        var pending by mutableStateOf(false)
        var request = -1
        composeRule.setContent {
            PilotColors(false, Accent.Petrol) {
                BoomProfileCard(preset, pending, pending, retry = { request = -2 }) {
                    request = it
                    pending = true
                }
            }
        }
        val signature = composeRule.onNodeWithText("Signature")
        val bass = composeRule.onNodeWithText(tr("Bassverstärkung", "Bass boost"))
        signature.assertIsSelected()
        bass.performClick()
        signature.assertIsSelected()
        bass.assertIsNotEnabled()
        composeRule.runOnIdle {
            assertEquals(3, request)
            preset = request
            pending = false
        }
        bass.assertIsSelected()
        composeRule.runOnIdle { preset = null }
        signature.assertIsNotEnabled()
        composeRule.onNodeWithText(tr("Aktualisieren", "Refresh")).performClick()
        composeRule.runOnIdle { assertEquals(-2, request) }
    }
}
