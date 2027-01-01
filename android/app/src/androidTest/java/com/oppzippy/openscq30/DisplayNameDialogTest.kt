package com.oppzippy.openscq30

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.oppzippy.openscq30.ui.Accent
import com.oppzippy.openscq30.ui.DisplayNameDialog
import com.oppzippy.openscq30.ui.PilotColors
import com.oppzippy.openscq30.ui.tr
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@HiltAndroidTest
class DisplayNameDialogTest : EmptyActivityTestBase() {
    @Test
    fun localDeviceOffersAndroidRenameAndCancelDoesNotSave() {
        var dismissed = false
        var saved = false
        composeRule.setContent {
            PilotColors(true, Accent.Petrol) {
                DisplayNameDialog("11:22:33:44:55:66", null, "Philips TAT1209", "bt", false, { dismissed = true }, {
                    saved =
                        true
                })
            }
        }
        composeRule.onNodeWithText(tr("Android-Namen verwenden", "Use Android name")).assertExists()
        val action = if (android.os.Build.VERSION.SDK_INT >= 31) {
            tr("Android-Namen ändern", "Rename in Android")
        } else {
            tr("In Bluetooth-Einstellungen ändern", "Rename in Bluetooth settings")
        }
        composeRule.onNodeWithText(action).assertExists()
        composeRule.onNodeWithText(tr("Abbrechen", "Cancel")).performClick()
        assertTrue(dismissed)
        assertFalse(saved)
    }

    @Test
    fun demosAndSecondarySourcesNeverChangeAndroidNames() {
        val demo = mutableStateOf(true)
        composeRule.setContent {
            PilotColors(false, Accent.Petrol) {
                DisplayNameDialog(
                    "11:22:33:44:55:66",
                    if (demo.value) null else "22:33:44:55:66:77",
                    "Tablet",
                    "bt",
                    demo.value,
                    {},
                    {},
                )
            }
        }
        repeat(2) {
            composeRule.onNodeWithText(tr("Originalnamen verwenden", "Use original name")).assertExists()
            composeRule.onNodeWithText(tr("Android-Namen ändern", "Rename in Android")).assertDoesNotExist()
            composeRule.runOnIdle { demo.value = false }
        }
    }
}
