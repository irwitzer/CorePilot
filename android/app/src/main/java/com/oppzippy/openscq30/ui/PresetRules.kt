package com.oppzippy.openscq30.ui

import com.oppzippy.openscq30.lib.wrapper.QuickPreset
import com.oppzippy.openscq30.lib.wrapper.Value

// Presets store a snapshot. Enabled means "apply this value", including false.
// Evaluate dependencies against the snapshot, never the current device state.
internal fun eligibleFields(preset: QuickPreset): Set<String> {
    val fields = preset.fields.associateBy { it.settingId }
    fun selected(id: String) = (fields[id]?.takeIf { it.isEnabled }?.value as? Value.StringValue)?.value
    val mode = selected("ambientSoundMode")
    val anc = selected("noiseCancelingMode")
    val equalizer = setOf("boomPreset", "presetEqualizerProfile", "customEqualizerProfile", "volumeAdjustments")
    val activeEq = equalizer.filter { fields[it]?.isEnabled == true }
    return fields.keys.filterTo(mutableSetOf()) { id ->
        if (id in equalizer && activeEq.any { it != id }) return@filterTo false
        when (id) {
            "volume", "dualConnections", "dualConnectionsDevices", "autoPowerOff", "powerOff",
            "boomPlayback", "boomRefresh",
            -> false

            "transparencyMode" -> mode == "Transparency"

            "noiseCancelingMode" -> mode == "NoiseCanceling"

            "manualNoiseCanceling" -> mode == "NoiseCanceling" && anc == "Manual"

            "adaptiveNoiseCanceling" -> mode == "NoiseCanceling" && anc == "Adaptive"

            "presetEqualizerProfile", "customEqualizerProfile" -> {
                val value = fields[id]?.value
                value !is Value.OptionalStringValue || value.value != null
            }

            else -> !id.endsWith("InCycle") && !id.endsWith("Volume")
        }
    }
}

internal fun canActivate(preset: QuickPreset): Boolean {
    val allowed = eligibleFields(preset)
    val selected = preset.fields.filter { it.isEnabled }
    return selected.isNotEmpty() && selected.all { it.settingId in allowed }
}
