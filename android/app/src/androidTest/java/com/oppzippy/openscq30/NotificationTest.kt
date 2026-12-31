package com.oppzippy.openscq30

import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isOn
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import com.oppzippy.openscq30.actions.addAndConnectToDemoDevice
import com.oppzippy.openscq30.lib.bindings.OpenScq30Session
import com.oppzippy.openscq30.lib.bindings.newSessionWithInMemoryDb
import com.oppzippy.openscq30.lib.bindings.translateDeviceModel
import com.oppzippy.openscq30.lib.hilt.OpenSCQ30SessionModule
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.UninstallModules
import java.util.regex.Pattern
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@UninstallModules(OpenSCQ30SessionModule::class)
@HiltAndroidTest
class NotificationTest : OpenSCQ30RootTestBase() {
    // Room and the native preset store have independent lifetimes.
    @BindValue
    val session: OpenScq30Session = runBlocking { newSessionWithInMemoryDb() }

    @get:Rule(order = 0)
    val notificationPermissionRule: GrantPermissionRule =
        GrantPermissionRule.grant(android.Manifest.permission.POST_NOTIFICATIONS)

    private lateinit var uiDevice: UiDevice

    private val notificationTitle = By.text("Connected to ${translateDeviceModel("SoundcoreA3028")}")
    private val notification: UiObject2
        get() {
            return uiDevice.findObject(notificationTitle).parent.parent.parent!!
        }

    private fun expandNotification() {
        notification.findObject(By.desc("Expand"))?.click()
        val disconnect = By.desc(getString(R.string.disconnect))
        check(notification.wait(Until.hasObject(disconnect), 5000))
        // System UI animates the action buttons independently of Compose.
        uiDevice.waitForIdle()
    }

    @Before
    fun setUp() {
        uiDevice = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
    }

    @After
    fun tearDown() {
        uiDevice.pressHome()
    }

    @Test
    fun opensAppWhenNotificationIsClicked() {
        addAndConnectToDemoDevice(composeRule, translateDeviceModel("SoundcoreA3028"), openCategories = false)
        awaitText("Quick presets")
        composeRule.waitForIdle()

        uiDevice.pressHome()
        uiDevice.openNotification()
        uiDevice.wait(Until.hasObject(notificationTitle), 5000)
        uiDevice.findObject(notificationTitle).click()
        uiDevice.wait(Until.hasObject(By.pkg("com.oppzippy.openscq30.debug")), 5000)
        assertEquals("com.oppzippy.openscq30.debug", uiDevice.currentPackageName)
    }

    @Test
    fun disconnectsAndClosesNotificationWhenDisconnectIsClicked() {
        addAndConnectToDemoDevice(composeRule, translateDeviceModel("SoundcoreA3028"), openCategories = false)
        awaitText("Quick presets")
        composeRule.waitForIdle()

        uiDevice.openNotification()
        uiDevice.wait(Until.hasObject(notificationTitle), 5000)
        expandNotification()

        val disconnect = By.desc(getString(R.string.disconnect))
        notification.findObject(disconnect).click()

        uiDevice.wait(Until.gone(notificationTitle), 5000)
        assertFalse(uiDevice.hasObject(notificationTitle))
        uiDevice.pressBack()

        awaitText("Not connected")
    }

    @Test
    fun quickPresetButtonsWork() = activateFromSlot(1)

    @Test
    fun secondPresetWorksWithEmptyFirstSlot() = activateFromSlot(2)

    private fun activateFromSlot(slot: Int) {
        addAndConnectToDemoDevice(composeRule, translateDeviceModel("SoundcoreA3028"))
        // Create the quick preset
        awaitText(getString(R.string.quick_presets))
        composeRule.onNodeWithText(getString(R.string.quick_presets)).performClick()
        composeRule.onNodeWithContentDescription(getString(R.string.create)).performClick()
        composeRule.onNodeWithText(getString(R.string.name)).performTextInput("My Preset 1")
        composeRule.onNodeWithText(getString(R.string.create)).performClick()
        awaitText(getString(R.string.edit))
        composeRule.onNodeWithText(getString(R.string.edit)).performClick()
        composeRule.onNodeWithText("Ambient Sound Mode").performClick()
        composeRule.waitUntil(5000) {
            composeRule.onAllNodes(hasText("Ambient Sound Mode") and isOn()).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithContentDescription(getString(R.string.back)).performClick()
        composeRule.onNodeWithContentDescription(getString(R.string.back)).performClick()
        // Only populate the slot under test.
        awaitText(getString(R.string.status_notification))
        composeRule.onNodeWithText(getString(R.string.status_notification)).performClick()
        composeRule.onNodeWithTag(getString(R.string.quick_preset_slot_x, slot) + " select").performClick()
        composeRule.onNodeWithText("My Preset 1").performClick()
        composeRule.onNodeWithContentDescription(getString(R.string.back)).performClick()
        // Change the ambient sound mode away from the quick preset
        awaitText("Sound Modes")
        composeRule.onNodeWithText("Sound Modes").performClick()
        composeRule.onNodeWithText("Noise Canceling").performClick()
        composeRule.onNodeWithText("Normal").performClick()
        composeRule.onNodeWithText("Noise Canceling").assertDoesNotExist()
        composeRule.waitForIdle()

        // Activate the quick preset via the notification
        uiDevice.openNotification()
        uiDevice.wait(Until.hasObject(notificationTitle), 5000)
        expandNotification()
        val preset = By.text(Pattern.compile("My Preset 1", Pattern.CASE_INSENSITIVE))
        check(notification.wait(Until.hasObject(preset), 5000))
        notification.findObject(preset).click()
        uiDevice.waitForIdle()
        // Back can navigate away from Sound Modes if the shade already closed.
        if (uiDevice.hasObject(notificationTitle)) uiDevice.pressBack()

        awaitText("Noise Canceling")
        composeRule.onNodeWithText("Noise Canceling")
            .assertExists("ambient sound mode should change when activating quick preset")
    }
}
