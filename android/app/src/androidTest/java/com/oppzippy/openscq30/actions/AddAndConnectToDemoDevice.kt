package com.oppzippy.openscq30.actions

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import com.oppzippy.openscq30.R
import com.oppzippy.openscq30.lib.bindings.OpenScq30Session
import com.oppzippy.openscq30.lib.wrapper.PairedDevice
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
        composeRule.waitUntil(8000) {
            composeRule.onAllNodes(hasText("Alle Einstellungen")).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Alle Einstellungen").performScrollTo().performClick()
    }
}

fun <Rule : TestRule, A : ComponentActivity> addDemoDevice(
    composeRule: AndroidComposeTestRule<Rule, A>,
    modelName: String,
) {
    composeRule.onNodeWithTag("tab-Devices").performClick()
    composeRule.onNodeWithContentDescription(composeRule.activity.getString(R.string.add)).performClick()
    composeRule.onNodeWithTag("modelList").performScrollToNode(hasText(modelName))
    composeRule.onNodeWithText(modelName).performClick()
    composeRule.onNodeWithText(composeRule.activity.getString(R.string.demo_mode)).performClick()
    composeRule.onNodeWithText(modelName).performClick()
}
