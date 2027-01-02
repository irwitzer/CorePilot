package com.oppzippy.openscq30

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import com.oppzippy.openscq30.ui.Accent
import com.oppzippy.openscq30.ui.BluetoothActions
import com.oppzippy.openscq30.ui.DeviceTab
import com.oppzippy.openscq30.ui.LinkButton
import com.oppzippy.openscq30.ui.LocalBluetooth
import com.oppzippy.openscq30.ui.LocalDeviceTab
import com.oppzippy.openscq30.ui.PilotColors
import com.oppzippy.openscq30.ui.PilotTab
import com.oppzippy.openscq30.ui.TabBar
import com.oppzippy.openscq30.ui.deviceselection.AudioEntry
import com.oppzippy.openscq30.ui.deviceselection.screens.DeviceListingScreen
import com.oppzippy.openscq30.ui.tr
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Assert.assertEquals
import org.junit.Test

@HiltAndroidTest
class DeviceNavigationTest : EmptyActivityTestBase() {
    @Test
    fun controlsTabReturnsToTheSameBasicDevice() {
        val tab = DeviceTab()
        val entry = AudioEntry(id, "ACTON", "ACTON", null)
        val carousel = com.oppzippy.openscq30.ui.DeviceCarousel(listOf(id), id) {}
        composeRule.setContent {
            PilotColors(false, Accent.Amber) {
                CompositionLocalProvider(LocalDeviceTab provides tab) {
                    Column {
                        Box(Modifier.weight(1f)) {
                            com.oppzippy.openscq30.ui.LimitedControls(entry, carousel, false, null) {}
                        }
                        TabBar(PilotTab.Home) { if (it == PilotTab.Home) tab.reselect() }
                    }
                }
            }
        }
        composeRule.onNodeWithContentDescription(tr("Geräteinfo", "Device info")).performClick()
        val details = composeRule.onNodeWithText(tr("Akku & Details", "Battery & details"))
        details.performClick()
        composeRule.onNodeWithContentDescription(tr("Zurück", "Back")).performClick()
        composeRule.onNodeWithText(tr("Gerätename", "Device name")).assertExists()
        // The modal sheet covers the tab bar. Deliver the same reselect event directly.
        composeRule.runOnIdle { tab.reselect() }
        details.assertDoesNotExist()
        composeRule.onNodeWithTag("controls-header").assertExists()
        composeRule.onNodeWithText("ACTON").assertExists()
    }

    private val id = "11:22:33:44:55:66"

    @Test
    fun devicesTabClosesBasicInfoAndChainDoesNotActivateCard() {
        val tab = DeviceTab()
        val entry = AudioEntry(id, "ACTON", "ACTON", null)
        var settings = 0
        var toggles = 0
        val actions = BluetoothActions(settingsShortcut = { settings++ }) { _, _, _ -> toggles++ }
        composeRule.setContent {
            PilotColors(true, Accent.Petrol) {
                CompositionLocalProvider(LocalDeviceTab provides tab, LocalBluetooth provides actions) {
                    Column {
                        Box(Modifier.weight(1f)) {
                            DeviceListingScreen(emptyList(), basics = listOf(entry))
                        }
                        TabBar(PilotTab.Devices) { if (it == PilotTab.Devices) tab.reselect() }
                    }
                }
            }
        }
        composeRule.onNodeWithTag("bluetooth-link").performTouchInput { longClick() }
        assertEquals(1, settings)
        assertEquals(0, toggles)
        val info = composeRule.onNodeWithText(tr("Geräteinfo", "Device info"))
        repeat(2) {
            info.performClick()
            composeRule.onNodeWithText(tr("Akku & Details", "Battery & details")).assertExists()
            composeRule.onNodeWithContentDescription(tr("Zurück", "Back")).assertExists()
            composeRule.onNodeWithTag("tab-Devices").performClick()
            info.assertExists()
        }
        assertEquals(0, toggles)
    }

    @Test
    fun boomChainRequestsExactlyItsOwnAddressWithoutDriverControls() {
        val entry = AudioEntry(id, "UE BOOM 2", "BOOM 2", null)
        val requests = mutableListOf<Pair<String, Boolean>>()
        val actions = BluetoothActions(settingsShortcut = { error("Unexpected settings") }) { address, disconnect, _ ->
            requests.add(address to disconnect)
        }
        composeRule.setContent {
            PilotColors(true, Accent.Petrol) {
                CompositionLocalProvider(
                    LocalBluetooth provides actions,
                    com.oppzippy.openscq30.ui.LocalCardControls provides { error("Unexpected driver control") },
                ) {
                    DeviceListingScreen(emptyList(), basics = listOf(entry))
                }
            }
        }
        composeRule.onNodeWithTag("remote-power").assertExists()
        composeRule.onNodeWithTag("bluetooth-link").performClick()
        assertEquals(listOf(id to false), requests)
        org.junit.Assert.assertTrue(com.oppzippy.openscq30.ui.deviceselection.singleDeviceRequest(id).isSingleDevice)
    }

    @Test
    fun shortcutIsIndependentOfLinkStateAndPendingControl() {
        val busy = mutableStateOf(false)
        val connected = mutableStateOf(false)
        var settings = 0
        val toggles = mutableListOf<Boolean>()
        val actions =
            BluetoothActions(settingsShortcut = { settings++ }) { _, disconnect, _ -> toggles.add(disconnect) }
        composeRule.setContent {
            PilotColors(false, Accent.Petrol) {
                CompositionLocalProvider(LocalBluetooth provides actions) {
                    LinkButton(id, connected.value, dashboard = true, opening = busy.value)
                }
            }
        }
        val link = composeRule.onNodeWithTag("bluetooth-link")
        link.performTouchInput { longClick() }
        link.performClick()
        composeRule.runOnIdle { connected.value = true }
        link.performTouchInput { longClick() }
        link.performClick()
        composeRule.runOnIdle { busy.value = true }
        link.performTouchInput { longClick() }
        assertEquals(3, settings)
        assertEquals(listOf(false, true), toggles)
    }
}
