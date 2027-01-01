package com.oppzippy.openscq30.actions

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.lifecycle.ViewModelProvider
import com.oppzippy.openscq30.R
import com.oppzippy.openscq30.features.soundcoredevice.service.ConnectionStatus
import com.oppzippy.openscq30.lib.bindings.OpenScq30Session
import com.oppzippy.openscq30.lib.wrapper.PairedDevice
import com.oppzippy.openscq30.ui.DeviceDetails
import com.oppzippy.openscq30.ui.OpenSCQ30RootViewModel
import com.oppzippy.openscq30.ui.PilotColors
import org.junit.rules.TestRule

fun <Rule : TestRule, A : ComponentActivity> addAndConnectToDemoDevice(
    composeRule: AndroidComposeTestRule<Rule, A>,
    modelName: String,
    openCategories: Boolean = true,
) {
    addDemoDevice(composeRule, modelName)
    // The pairing screen and the saved device row share the same model label.
    // Wait for navigation to finish before selecting the saved device.
    val add = composeRule.activity.getString(R.string.add)
    composeRule.waitUntil(5000) {
        composeRule.onAllNodes(hasContentDescription(add)).fetchSemanticsNodes().isNotEmpty() &&
            composeRule.onAllNodes(hasText(modelName)).fetchSemanticsNodes().size == 1
    }
    composeRule.onNodeWithText(modelName).performClick()
    if (openCategories) {
        // Exercise retained import/migration editors directly in the test activity.
        // Production navigation deliberately has no category directory.
        val root = composeRule.runOnIdle { ViewModelProvider(composeRule.activity)[OpenSCQ30RootViewModel::class.java] }
        composeRule.waitUntil(8000) { root.deviceSettingsManager.value != null }
        composeRule.runOnIdle {
            composeRule.activity.setContent {
                val manager = root.deviceSettingsManager.collectAsState().value
                val status = root.connectionStatusFlow.collectAsState().value
                PilotColors(false, com.oppzippy.openscq30.ui.Accent.Petrol) {
                    if (manager != null && status is ConnectionStatus.Connected) {
                        Box(Modifier.safeDrawingPadding()) { DeviceDetails(manager, status, "all") {} }
                    } else {
                        com.oppzippy.openscq30.ui.PilotRoot(root)
                    }
                }
            }
        }
    }
}

fun <Rule : TestRule, A : ComponentActivity> addDemoDevice(
    composeRule: AndroidComposeTestRule<Rule, A>,
    modelName: String,
) {
    composeRule.onNodeWithTag("tab-Devices").performClick()
    composeRule.onNodeWithContentDescription(composeRule.activity.getString(R.string.add)).performClick()
    composeRule.waitUntil(5000) {
        composeRule.onAllNodes(hasText("Choose model manually")).fetchSemanticsNodes().isNotEmpty()
    }
    composeRule.onNodeWithText("Choose model manually").performClick()
    composeRule.onNodeWithTag("modelList").performScrollToNode(hasText(modelName))
    composeRule.onNodeWithText(modelName).performClick()
    composeRule.onNodeWithText(composeRule.activity.getString(R.string.demo_mode)).performClick()
    composeRule.onNodeWithText(modelName).performClick()
}
