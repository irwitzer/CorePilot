package com.oppzippy.openscq30.ui

import com.oppzippy.openscq30.lib.wrapper.QuickPreset
import com.oppzippy.openscq30.lib.wrapper.QuickPresetField
import com.oppzippy.openscq30.lib.wrapper.Select
import com.oppzippy.openscq30.lib.wrapper.Setting
import com.oppzippy.openscq30.lib.wrapper.Value

internal val soundFields = listOf("boomPreset", "presetEqualizerProfile", "customEqualizerProfile", "volumeAdjustments")

// Allow only reversible audio settings. An arbitrary writable setting may be a command or a data import.
internal val presetFields = listOf(
    "ambientSoundMode", "noiseCancelingMode", "transparencyMode", "manualNoiseCanceling",
    "adaptiveNoiseCanceling", "windNoiseSuppression", "noiseCanceling", "surroundSound",
    "spatialAudio", "wearingDetection", "autoPlayPause", "sideTone", "touchTone", "voicePrompt",
) + soundFields + "bassUp"

internal fun Setting.options(): Select? = when (this) {
    is Setting.SelectSetting -> setting
    is Setting.OptionalSelectSetting -> setting
    is Setting.PresetEqualizerProfileSelect -> select
    is Setting.ModifiableSelectSetting -> setting
    else -> null
}

internal fun Value?.choice(): String? = when (this) {
    is Value.StringValue -> value
    is Value.OptionalStringValue -> value
    else -> null
}

private fun Setting?.accepts(value: Value): Boolean = when (this) {
    is Setting.ToggleSetting -> value is Value.BoolValue

    is Setting.I32RangeSetting ->
        value is Value.I32Value && value.value in setting.start..setting.end &&
            setting.step > 0 && (value.value - setting.start) % setting.step == 0

    is Setting.EqualizerSetting -> !readOnly && value is Value.I16VecValue && value.value.isNotEmpty() &&
        value.value.size == setting.bandHz.size && value.value.all { it in setting.min..setting.max }

    is Setting.SelectSetting -> value is Value.StringValue && value.value in setting.options

    else ->
        value is Value.OptionalStringValue && value.value != null &&
            value.value in this?.options()?.options.orEmpty()
}

internal fun fieldAvailable(id: String, draft: Map<String, Value>): Boolean = when (id) {
    "transparencyMode" -> draft["ambientSoundMode"].choice() == "Transparency"
    "noiseCancelingMode" -> draft["ambientSoundMode"].choice() == "NoiseCanceling"
    "manualNoiseCanceling" -> draft["noiseCancelingMode"].choice() == "Manual"
    "adaptiveNoiseCanceling" -> draft["noiseCancelingMode"].choice() == "Adaptive"
    "bassUp" -> "volumeAdjustments" !in draft
    else -> id in presetFields
}

internal fun Map<String, Setting>.editablePresets() = presetFields.mapNotNull { id ->
    val setting = get(id) ?: return@mapNotNull null
    if (setting.accepts(setting.toValue()) || setting.options()?.options?.isNotEmpty() == true) {
        id to setting
    } else {
        null
    }
}.toMap()

// Parents precede children and named EQs precede raw gains. Never send both or infer a missing parent.
internal fun Map<String, Setting>.presetValues(values: Map<String, Value>): Map<String, Value> {
    val result = linkedMapOf<String, Value>()
    for (id in presetFields) {
        val value = values[id] ?: continue
        if (!get(id).accepts(value) || !fieldAvailable(id, result)) continue
        if (id == "boomPreset" && value.choice() == "Custom") continue
        if (id in soundFields && result.keys.any { it in soundFields }) continue
        result[id] = value
    }
    return result
}

internal fun QuickPreset.selection() = fields.filter { it.isEnabled }.associate { it.settingId to it.value }

internal fun Map<String, Value>.asPreset(name: String) = QuickPreset(
    name,
    map { (id, value) -> QuickPresetField(id, value, true) },
)

internal fun canActivate(preset: QuickPreset, settings: Map<String, Setting>? = null): Boolean {
    val draft = preset.selection()
    if (draft.isEmpty() || draft.size != preset.fields.count { it.isEnabled }) return false
    if (draft.keys.count { it in soundFields } > 1 || draft.keys.any { !fieldAvailable(it, draft) }) return false
    return settings == null || settings.presetValues(draft) == draft
}
