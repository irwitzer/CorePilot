package com.oppzippy.openscq30

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import com.oppzippy.openscq30.ui.Accent
import com.oppzippy.openscq30.ui.CardId
import com.oppzippy.openscq30.ui.DashboardEditor
import com.oppzippy.openscq30.ui.DashboardLayout
import com.oppzippy.openscq30.ui.DeviceCarousel
import com.oppzippy.openscq30.ui.MoreHome
import com.oppzippy.openscq30.ui.PilotColors
import com.oppzippy.openscq30.ui.boomCards
import com.oppzippy.openscq30.ui.deviceselection.AudioEntry
import com.oppzippy.openscq30.ui.tr
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@HiltAndroidTest
class MoreScreenTest : EmptyActivityTestBase() {
    @Test
    fun sharedFocusFollowsSwipesAndNoDeviceLeavesOnlyGlobalSettings() {
        var address by mutableStateOf<String?>("A")
        val ids = listOf("B", "A", "C")
        composeRule.setContent {
            PilotColors(true, Accent.Petrol) {
                val entry = address?.let { AudioEntry(it, "UE BOOM 2", "Test $it", null) }
                MoreHome(
                    rememberScrollState(),
                    entry,
                    null,
                    address?.let {
                        DeviceCarousel(ids, it) { address = it }
                    },
                    true,
                    false,
                ) {}
            }
        }
        val device = composeRule.onNodeWithTag("more-device")
        device.performScrollTo().performTouchInput { swipeLeft() }
        composeRule.onNodeWithText("Test C").assertIsDisplayed()
        device.performTouchInput { swipeRight() }
        composeRule.onNodeWithText("Test A").assertIsDisplayed()
        composeRule.runOnIdle { address = null }
        device.assertDoesNotExist()
        composeRule.onNodeWithTag("device-dots").assertDoesNotExist()
        composeRule.onNodeWithText(tr("Quellengeräte", "Source devices")).assertExists()
    }

    @Test
    fun sharedSourcesStayEditableOfflineAndCanBeRestored() {
        val prefs = composeRule.activity.getSharedPreferences("offline-source-editor-test", 0)
        val phone = "AA:00:00:00:00:01"
        val laptop = "AA:00:00:00:00:02"
        val book = com.oppzippy.openscq30.ui.SourceBook(prefs, false)
        prefs.edit().clear().commit()
        try {
            book.observe("first", mapOf(phone to "Phone"))
            book.observe("second", mapOf(laptop to "Laptop"))
            composeRule.setContent {
                PilotColors(false, Accent.Petrol) { com.oppzippy.openscq30.ui.SourceEditor(prefs) }
            }
            val label = book.label(phone, "")
            composeRule.onNodeWithText(book.label(laptop, "")).assertExists()
            composeRule.onNodeWithContentDescription(
                tr("Ausblenden", "Hide") + " · " + label,
            ).performScrollTo().performClick()
            composeRule.runOnIdle { assertTrue(phone in book.hidden) }
            composeRule.onNodeWithContentDescription(
                tr("Entfernen", "Remove") + " · " + label,
            ).performScrollTo().performClick()
            composeRule.onNodeWithText(tr("Entfernen", "Remove")).performClick()
            composeRule.runOnIdle { assertTrue(phone in book.removed) }
            composeRule.onNodeWithContentDescription(
                tr("Wiederherstellen", "Restore") + " · " + label,
            ).performScrollTo().performClick()
            composeRule.runOnIdle { assertEquals(listOf(laptop, phone), book.order) }
        } finally {
            prefs.edit().clear().commit()
        }
    }

    @Test
    fun hidingTheAlarmOnlyChangesTheSelectedLayout() {
        val prefs = composeRule.activity.getSharedPreferences("pilot", 0)
        val address = "layout-test-a"
        val other = "layout-test-b"
        try {
            composeRule.setContent {
                PilotColors(false, Accent.Petrol) {
                    Column { DashboardEditor(address, "BOOM 2", boomCards) }
                }
            }
            val alarm = CardId.ALARM.title
            composeRule.onNodeWithContentDescription(
                tr("Ausblenden", "Hide") + " · " + alarm,
            ).performScrollTo().performClick()
            composeRule.runOnIdle {
                assertEquals(setOf(CardId.ALARM), DashboardLayout.read(prefs, address).hidden)
                assertTrue(DashboardLayout.read(prefs, other).hidden.isEmpty())
            }
            composeRule.onNodeWithText(
                tr("Standard wiederherstellen", "Restore defaults"),
            ).performScrollTo().performClick()
            composeRule.runOnIdle { assertTrue(DashboardLayout.read(prefs, address).hidden.isEmpty()) }
        } finally {
            prefs.edit().remove("cards-$address").remove("hidden-cards-$address").apply()
        }
    }
}
