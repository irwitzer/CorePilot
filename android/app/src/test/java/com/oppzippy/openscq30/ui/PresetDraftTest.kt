package com.oppzippy.openscq30.ui

import com.oppzippy.openscq30.lib.wrapper.Equalizer
import com.oppzippy.openscq30.lib.wrapper.Select
import com.oppzippy.openscq30.lib.wrapper.Setting
import com.oppzippy.openscq30.lib.wrapper.Value
import com.oppzippy.openscq30.lib.wrapper.toValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PresetDraftTest {
    private val values = mapOf(
        "ambientSoundMode" to Setting.SelectSetting(Select(noiseChoices, noiseChoices), "Normal"),
        "windNoiseSuppression" to Setting.ToggleSetting(true),
        "voicePrompt" to Setting.ToggleSetting(true),
        "volume" to Setting.ToggleSetting(true),
        "volumeAdjustments" to Setting.EqualizerSetting(
            Equalizer(listOf(100u, 200u), 1, -60, 60),
            false,
            listOf(0, 0),
        ),
        "powerOff" to Setting.Action(),
    )

    @Test
    fun onlyExplicitlySelectedValuesAreStoredIncludingFalse() {
        val x20 = mapOf("ambientSoundMode" to "NoiseCanceling".toValue(), "windNoiseSuppression" to false.toValue())
        val go = mapOf("voicePrompt" to false.toValue())
        listOf(x20, go).forEach {
            assertEquals(it, values.presetValues(it).asPreset("test").selection())
            assertTrue(canActivate(it.asPreset("test"), values))
        }
        assertFalse(canActivate(x20.asPreset("test"), values - "windNoiseSuppression"))
        assertTrue("volume" !in values.editablePresets())
        assertTrue("powerOff" !in values.editablePresets())
    }

    @Test
    fun invalidEqualizerOrLegacyOutputAndUnavailableModeAreRejected() {
        listOf(
            mapOf("volumeAdjustments" to Value.I16VecValue(listOf(0))),
            mapOf("volumeAdjustments" to Value.I16VecValue(listOf(62, 1))),
            mapOf("volume" to true.toValue()),
            mapOf("ambientSoundMode" to "Unsupported".toValue()),
        ).forEach { assertFalse(canActivate(it.asPreset("legacy"), values)) }
    }
}
