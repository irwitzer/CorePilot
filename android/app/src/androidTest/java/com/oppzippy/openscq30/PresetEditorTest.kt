package com.oppzippy.openscq30

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.oppzippy.openscq30.lib.wrapper.QuickPreset
import com.oppzippy.openscq30.lib.wrapper.Setting
import com.oppzippy.openscq30.lib.wrapper.Value
import com.oppzippy.openscq30.ui.asPreset
import com.oppzippy.openscq30.ui.devicesettings.screens.EditQuickPresetPage
import com.oppzippy.openscq30.ui.tr
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class PresetEditorTest {
    @get:Rule val compose = createComposeRule()

    @Test fun delayedOriginalUndoAndFailedSaveKeepTheExplicitSelection() {
        val original = mutableStateOf(QuickPreset("Test", emptyList()))
        val stored = mapOf("voicePrompt" to Value.BoolValue(false)).asPreset("Test")
        var attempted: QuickPreset? = null
        compose.setContent {
            EditQuickPresetPage(
                settings = mapOf("voicePrompt" to Setting.ToggleSetting(true), "volume" to Setting.ToggleSetting(true)),
                quickPreset = original.value,
                onSave = {
                    attempted = it
                    false
                },
                close = { error("Failed save must not close the editor") },
            )
        }
        fun tap(label: String) = compose.onNodeWithText(label).performScrollTo().performClick()
        val save = tr("Profil speichern", "Save preset")
        val load = tr("Aktuelle Werte übernehmen", "Load current values")
        val undo = tr("Rückgängig", "Undo")
        compose.onNodeWithText(save).assertIsNotEnabled()
        compose.runOnIdle { original.value = stored }
        compose.onNodeWithText(save).assertIsEnabled()
        tap(load)
        compose.onNodeWithText(tr("1 übernommen", "1 loaded"), substring = true).assertExists()
        tap(undo)
        compose.onNodeWithText(tr("Aus", "Off")).assertExists()
        tap(load)
        tap(tr("Ein", "On"))
        compose.onNodeWithText(tr("Aus", "Off")).performClick()
        compose.onNodeWithText(undo).assertDoesNotExist()
        tap(save)
        compose.onNodeWithText(tr("Speichern fehlgeschlagen", "Could not save")).assertExists()
        compose.runOnIdle { assertEquals(stored, attempted) }
    }
}
