@file:OptIn(ExperimentalMaterial3Api::class)

package com.oppzippy.openscq30.ui.devicesettings.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.text.format.DateFormat
import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDialog
import androidx.compose.material3.TimePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.getSystemService
import com.oppzippy.openscq30.R
import com.oppzippy.openscq30.features.soundcoredevice.service.DeviceConnectionManager
import com.oppzippy.openscq30.lib.bindings.translateSettingId
import com.oppzippy.openscq30.lib.wrapper.ModifiableSelectCommandInner
import com.oppzippy.openscq30.lib.wrapper.MultiSelectWithRemoveCommandInner
import com.oppzippy.openscq30.lib.wrapper.Range
import com.oppzippy.openscq30.lib.wrapper.Setting
import com.oppzippy.openscq30.lib.wrapper.Value
import com.oppzippy.openscq30.lib.wrapper.toValue
import com.oppzippy.openscq30.ui.Block
import com.oppzippy.openscq30.ui.ChargeSummary
import com.oppzippy.openscq30.ui.DeviceFacts
import com.oppzippy.openscq30.ui.Glyph
import com.oppzippy.openscq30.ui.LocalDemoX20
import com.oppzippy.openscq30.ui.LocalProfiles
import com.oppzippy.openscq30.ui.Strip
import com.oppzippy.openscq30.ui.batteryPercent
import com.oppzippy.openscq30.ui.blue
import com.oppzippy.openscq30.ui.deviceReadings
import com.oppzippy.openscq30.ui.devicesettings.composables.Equalizer
import com.oppzippy.openscq30.ui.devicesettings.composables.ReadOnlyEqualizer
import com.oppzippy.openscq30.ui.devicesettings.screens.categoryoverrides.categoryScreenOverrides
import com.oppzippy.openscq30.ui.dim
import com.oppzippy.openscq30.ui.isPilotSpeaker
import com.oppzippy.openscq30.ui.mint
import com.oppzippy.openscq30.ui.systemBattery
import com.oppzippy.openscq30.ui.tint
import com.oppzippy.openscq30.ui.tr
import com.oppzippy.openscq30.ui.utils.LabeledSwitch
import com.oppzippy.openscq30.ui.utils.ModifiableSelect
import com.oppzippy.openscq30.ui.utils.MultiSelect
import com.oppzippy.openscq30.ui.utils.OptionalSelect
import com.oppzippy.openscq30.ui.utils.Select
import com.oppzippy.openscq30.ui.utils.throttledState
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.roundToInt

@Composable
fun SettingCategoryScreen(
    manager: DeviceConnectionManager,
    deviceModel: String,
    categoryId: String,
    settings: List<Pair<String, Setting>>,
    setSettings: (List<Pair<String, Value>>) -> Unit,
) {
    val override = categoryScreenOverrides[categoryId]?.find { it.shouldOverride(deviceModel, settings) }
    if (override != null) {
        override.Screen(settings, setSettings)
    } else {
        FallbackSettingCategoryScreen(manager, deviceModel, categoryId, settings, setSettings)
    }
}

@Composable
private fun FallbackSettingCategoryScreen(
    manager: DeviceConnectionManager,
    deviceModel: String,
    category: String,
    settings: List<Pair<String, Setting>>,
    setSettings: (List<Pair<String, Value>>) -> Unit,
) {
    var selectedTab by remember { mutableStateOf(0) }
    val values = settings.toMap()
    val both = settings.any { (id, setting) ->
        id.startsWith("left") && setting is Setting.OptionalSelectSetting &&
            values[id.replaceFirst("left", "right")] is Setting.OptionalSelectSetting
    }
    val side = if (both) (selectedTab + 2) % 3 else selectedTab
    fun setSetting(settingId: String, value: Value) {
        setSettings(listOf(Pair(settingId, value)))
    }
    val sided = category == "buttonConfiguration" && settings.any { it.first.startsWith("left") } &&
        settings.any { it.first.startsWith("right") }
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (category == "deviceInformation") {
            val demo = LocalDemoX20.current
            val system = if (!manager.demo && deviceModel.isPilotSpeaker() &&
                manager.address.uppercase() in LocalProfiles.current.reachable.orEmpty()
            ) {
                systemBattery(manager.address)
            } else {
                null
            }
            val readings =
                remember(settings, demo, system, deviceModel) { deviceReadings(settings, demo, system, deviceModel) }
            ChargeSummary(deviceModel, readings.cells)
            com.oppzippy.openscq30.ui.deviceselection.ConnectedInspection(manager, deviceModel)
            DeviceFacts(readings.facts)
        }
        if (category == "buttonConfiguration") {
            Block {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Glyph("tap", blue, 28)
                    Text(tr("Gesten & Aktionen", "Gestures & actions"), fontWeight = FontWeight.Bold, fontSize = 18.sp)
                }
                if (sided) {
                    Strip(
                        if (both) {
                            listOf(
                                tr("Beide", "Both"),
                                tr("Links", "Left"),
                                tr("Rechts", "Right"),
                            )
                        } else {
                            listOf(tr("Links", "Left"), tr("Rechts", "Right"))
                        },
                        selectedTab,
                    ) {
                        selectedTab = it
                    }
                    if (side ==
                        2
                    ) {
                        Text(
                            tr(
                                "Eine Auswahl gilt für beide Hörer. Andere Gesten bleiben unverändert.",
                                "Your selection applies to both earbuds. Other gestures stay unchanged.",
                            ),
                            color = dim,
                            fontSize = 13.sp,
                        )
                    }
                } else {
                    Text(tr("Wähle für jede Geste eine Aktion aus.", "Choose an action for each gesture."), color = dim)
                }
            }
        }

        val charging = mapOf(
            "batteryLevelLeft" to "isChargingLeft",
            "batteryLevelRight" to "isChargingRight",
            "batteryLevel" to "isCharging",
        )
        val merged = charging.filter { (battery, status) ->
            values[battery] is Setting.InformationSetting && values[status] is Setting.InformationSetting &&
                batteryPercent(battery, (values[battery] as Setting.InformationSetting).value, false) != null
        }.values
        settings.sortedBy {
            if (it.first == "autoPowerOff" ||
                it.first.contains("batteryLevel", true)
            ) {
                0
            } else {
                1
            }
        }.forEach { (settingId, setting) ->
            if (category == "deviceInformation" && setting is Setting.InformationSetting) return@forEach
            if (settingId in merged || settingId == "boomPlayback" || settingId == "boomRefresh") return@forEach
            if (category == "miscellaneous" && settingId == "surroundSound") return@forEach
            if (sided && settingId.startsWith(if (side == 1) "left" else "right")) return@forEach
            if (category == "buttonConfiguration" && settingId.endsWith("ModeInCycle") &&
                setting is Setting.ToggleSetting
            ) {
                return@forEach
            }
            if (sided && settingId.startsWith(if (side == 1) "right" else "left") &&
                setting is Setting.OptionalSelectSetting
            ) {
                val pairId = settingId.replaceFirst("left", "right")
                val pair = values[pairId] as? Setting.OptionalSelectSetting
                if (side == 2 && pair == null) return@forEach
                key(settingId, side) {
                    val options = setting.setting.options.indices.filter {
                        side != 2 ||
                            setting.setting.options[it] in pair!!.setting.options
                    }
                    val name = when (settingId.removePrefix("left").removePrefix("right")) {
                        "SinglePress" -> tr("Einmal drücken", "Single press")
                        "DoublePress" -> tr("Zweimal drücken", "Double press")
                        "TriplePress" -> tr("Dreimal drücken", "Triple press")
                        "LongPress" -> tr("Gedrückt halten", "Long press")
                        else -> com.oppzippy.openscq30.ui.toneName(settingId)
                    }
                    val mixed = side == 2 && pair?.value != setting.value
                    val index = setting.setting.options.indexOf(setting.value)
                    var open by remember { mutableStateOf(false) }
                    Block {
                        Row(
                            Modifier.fillMaxWidth().clickable {
                                open = true
                            },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(name, color = dim, fontSize = 13.sp)
                                Text(
                                    if (mixed) {
                                        tr("Unterschiedlich", "Mixed")
                                    } else {
                                        setting.setting.localizedOptions.getOrNull(index)
                                            ?: tr("Keine Aktion", "No action")
                                    },
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 16.sp,
                                )
                            }
                            Glyph("down", blue, 18)
                        }
                    }
                    if (open) {
                        AlertDialog(
                            onDismissRequest = { open = false },
                            title = { Text(name) },
                            confirmButton = {},
                            text = {
                                Column(Modifier.verticalScroll(rememberScrollState())) {
                                    (listOf(-1) + options).forEach { i ->
                                        val action = setting.setting.options.getOrNull(i)
                                        val selected = !mixed && action == setting.value
                                        Text(
                                            (if (selected) "✓  " else "") +
                                                (
                                                    setting.setting.localizedOptions.getOrNull(i)
                                                        ?: tr("Keine Aktion", "No action")
                                                    ),
                                            Modifier.fillMaxWidth().clickable {
                                                val changes =
                                                    mutableListOf<Pair<String, Value>>(settingId to action.toValue())
                                                if (side == 2) changes.add(pairId to action.toValue())
                                                setSettings(changes)
                                                open = false
                                            }.padding(vertical = 14.dp),
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                        )
                                    }
                                }
                            },
                        )
                    }
                }
                return@forEach
            }
            androidx.compose.runtime.key(settingId) {
                Block {
                    val name = if (sided) {
                        when (settingId.removePrefix("left").removePrefix("right")) {
                            "SinglePress" -> tr("Einmal drücken", "Single press")
                            "DoublePress" -> tr("Zweimal drücken", "Double press")
                            "TriplePress" -> tr("Dreimal drücken", "Triple press")
                            "LongPress" -> tr("Gedrückt halten", "Long press")
                            else -> com.oppzippy.openscq30.ui.toneName(settingId)
                        }
                    } else {
                        com.oppzippy.openscq30.ui.toneName(settingId)
                    }
                    when (setting) {
                        is Setting.ToggleSetting -> Toggle(
                            name = name,
                            isEnabled = setting.value,
                            onChange = { setSetting(settingId, it.toValue()) },
                        )

                        is Setting.EqualizerSetting -> Equalizer(
                            name = name,
                            setting = setting,
                            onChange = { setSetting(settingId, it.toValue()) },
                        )

                        is Setting.I32RangeSetting -> I32Range(
                            name = name,
                            range = setting.setting,
                            value = setting.value,
                            onChange = { setSetting(settingId, it.toValue()) },
                        )

                        is Setting.InformationSetting -> {
                            val percent = batteryPercent(settingId, setting.value, LocalDemoX20.current)
                            if (settingId.contains("batteryLevel", true) && percent != null) {
                                val ratio = percent / 100f
                                val label = when (settingId) {
                                    "batteryLevelLeft" -> tr("Links", "Left")
                                    "batteryLevelRight" -> tr("Rechts", "Right")
                                    "caseBatteryLevel" -> tr("Ladecase", "Charging case")
                                    else -> name
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Glyph(if (settingId.startsWith("case")) "case" else "phones", blue)
                                    Column(Modifier.weight(1f)) {
                                        Text(label, fontWeight = FontWeight.SemiBold)
                                        val status =
                                            values[charging[settingId].orEmpty()] as? Setting.InformationSetting
                                        if (status != null) Text(status.translatedValue, color = dim, fontSize = 12.sp)
                                    }
                                    Text(
                                        (ratio * 100).roundToInt().toString() + " %",
                                        fontSize = 22.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { ratio },
                                    modifier = Modifier.fillMaxWidth().height(8.dp),
                                    color = if (ratio <= .15f) MaterialTheme.colorScheme.error else mint,
                                    trackColor = tint,
                                )
                            } else {
                                InformationSetting(
                                    name,
                                    setting.translatedValue,
                                    settingId.contains("serial", true) || settingId.contains("firmware", true),
                                )
                            }
                        }

                        is Setting.SelectSetting -> if (settingId == "autoPowerOff" &&
                            setting.setting.options.size in 2..5
                        ) {
                            Text(tr("Automatisch ausschalten", "Power off timer"), fontWeight = FontWeight.Bold)
                            val options = setting.setting.options
                            val labels = setting.setting.localizedOptions
                            val selected = options.indexOf(setting.value)
                            labels.indices.chunked(3).forEach { group ->
                                Strip(
                                    group.map {
                                        com.oppzippy.openscq30.ui.timerLabel(labels[it])
                                    },
                                    group.indexOf(selected),
                                ) {
                                    setSetting(settingId, options[group[it]].toValue())
                                }
                            }
                        } else {
                            StandardSelect(
                                name = name,
                                setting = setting,
                                onChange = { setSetting(settingId, it.toValue()) },
                            )
                        }

                        is Setting.OptionalSelectSetting -> OptionalSelect(
                            name = name,
                            setting = setting,
                            onChange = { setSetting(settingId, it.toValue()) },
                        )

                        is Setting.PresetEqualizerProfileSelect -> OptionalSelect(
                            name = name,
                            setting = Setting.OptionalSelectSetting(setting = setting.select, value = setting.value),
                            onChange = { setSetting(settingId, it.toValue()) },
                        )

                        is Setting.ModifiableSelectSetting -> ModifiableSelect(
                            name = name,
                            setting = setting,
                            onChange = { setSetting(settingId, it) },
                        )

                        is Setting.MultiSelectSetting -> MultiSelect(
                            name = name,
                            setting = setting,
                            onChange = { setSetting(settingId, it) },
                        )

                        is Setting.HueColorPicker -> HueColorPicker(
                            name = name,
                            hue = setting.hue,
                            onChange = { setSetting(settingId, it.toValue()) },
                        )

                        is Setting.MultiSelectWithRemoveSetting -> MultiSelectWithRemove(
                            name = name,
                            setting = setting,
                            onChange = { setSetting(settingId, it) },
                        )

                        is Setting.ImportStringSetting -> ImportString(
                            name = name,
                            confirmationMessage = setting.confirmationMessage,
                            onImport = { setSetting(settingId, it.toValue()) },
                        )

                        is Setting.Action -> if (settingId == "powerOff" && "boomRefresh" in values) {
                            com.oppzippy.openscq30.ui.ConfirmSpeakerOff { setSetting(settingId, true.toValue()) }
                        } else {
                            Action(
                                name = name,
                                onExecute = { setSetting(settingId, true.toValue()) },
                            )
                        }

                        is Setting.TimeOfDay -> TimeOfDay(
                            name = name,
                            time = setting.getLocalTime(),
                            onChange = { setSetting(settingId, (it.hour * 60 + it.minute).toValue()) },
                        )
                    }
                }
            }
        }
        if (category == "buttonConfiguration") {
            val modes = listOf(
                "normalModeInCycle" to "Normal",
                "transparencyModeInCycle" to tr("Transparenz", "Transparency"),
                "noiseCancelingModeInCycle" to "ANC",
            ).filter { values[it.first] is Setting.ToggleSetting }
            if (modes.isNotEmpty()) {
                Block {
                    Text(tr("Moduswechsel", "Cycle through modes"), fontWeight = FontWeight.Bold)
                    Text(
                        tr(
                            "Welche Modi soll die Taste beim Durchschalten verwenden? Wähle mindestens zwei.",
                            "Which modes should the button cycle through? Select at least two.",
                        ),
                        color = dim,
                        fontSize = 13.sp,
                    )
                    val count = modes.count { (values[it.first] as Setting.ToggleSetting).value }
                    modes.forEach { (id, title) ->
                        val checked = (values[id] as Setting.ToggleSetting).value
                        val enabled = !checked || count > 2
                        Row(
                            Modifier.fillMaxWidth().clickable(enabled) { setSetting(id, (!checked).toValue()) },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(title, Modifier.weight(1f))
                            androidx.compose.material3.Checkbox(
                                checked,
                                null,
                                enabled = enabled,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Toggle(name: String, isEnabled: Boolean, onChange: (Boolean) -> Unit) {
    LabeledSwitch(name, isEnabled, onChange)
}

@Composable
private fun InformationSetting(name: String, text: String, copyable: Boolean) {
    val context = LocalContext.current
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(name, color = dim, fontSize = 13.sp)
                Text(text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            }
            if (copyable) {
                IconButton(
                    onClick = {
                        val clipboardManager = context.getSystemService<ClipboardManager>()
                        if (clipboardManager != null) {
                            clipboardManager.setPrimaryClip(ClipData.newPlainText(name, text))
                        } else {
                            Log.w("InformationSetting", "failed to acquire ClipboardManager")
                        }
                    },
                ) {
                    Icon(
                        painter = painterResource(R.drawable.content_copy_24px),
                        contentDescription = stringResource(
                            R.string.copy_x_to_clipboard,
                            name,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun I32Range(name: String, range: Range<Int>, value: Int, onChange: (Int) -> Unit) {
    val (displayedValue, setDisplayedValue) = throttledState(
        value = value,
        duration = 250,
        onValueChange = { onChange(it) },
    )
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(text = name)
            Text(displayedValue.toString())
        }

        Slider(
            modifier = Modifier.testTag("$name slider"),
            value = displayedValue.toFloat(),
            steps = (range.end - range.start) / range.step - 1,
            valueRange = range.start.toFloat()..range.end.toFloat(),
            onValueChange = { setDisplayedValue(it.roundToInt()) },
        )
    }
}

@Composable
private fun Equalizer(name: String, setting: Setting.EqualizerSetting, onChange: (List<Short>) -> Unit) {
    if (!setting.readOnly) {
        Equalizer(
            bands = setting.setting.bandHz,
            values = setting.value,
            minValue = setting.setting.min,
            maxValue = setting.setting.max,
            fractionDigits = setting.setting.fractionDigits,
            onValueChange = { changedIndex, newValue ->
                onChange(
                    setting.value.mapIndexed { index, oldValue ->
                        if (index == changedIndex) {
                            newValue
                        } else {
                            oldValue
                        }
                    },
                )
            },
        )
    } else {
        Surface {
            ReadOnlyEqualizer(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(80.dp),
                color = MaterialTheme.colorScheme.onSurface,
                bands = setting.setting.bandHz,
                values = setting.value,
                minValue = setting.setting.min,
                maxValue = setting.setting.max,
                fractionDigits = setting.setting.fractionDigits,
            )
        }
    }
}

@Composable
private fun StandardSelect(name: String, setting: Setting.SelectSetting, onChange: (String) -> Unit) {
    Select(
        name = name,
        options = setting.setting.localizedOptions,
        selectedIndex = setting.setting.options.indexOf(setting.value),
        onSelect = { onChange(setting.setting.options[it]) },
    )
}

@Composable
private fun OptionalSelect(name: String, setting: Setting.OptionalSelectSetting, onChange: (String?) -> Unit) {
    OptionalSelect(
        name = name,
        options = setting.setting.localizedOptions,
        selectedIndex = setting.value?.let { setting.setting.options.indexOf(it) },
        onSelect = { onChange(it?.let { setting.setting.options[it] }) },
    )
}

@Composable
private fun ModifiableSelect(name: String, setting: Setting.ModifiableSelectSetting, onChange: (Value) -> Unit) {
    ModifiableSelect(
        name = name,
        options = setting.setting.localizedOptions,
        selectedIndex = setting.value?.let { setting.setting.options.indexOf(it) },
        onSelect = { onChange(setting.setting.options[it].toValue()) },
        onAddOption = { onChange(ModifiableSelectCommandInner.Add(it).toValue()) },
        onRemoveOption = { onChange(ModifiableSelectCommandInner.Remove(setting.setting.options[it]).toValue()) },
    )
}

@Composable
private fun MultiSelect(name: String, setting: Setting.MultiSelectSetting, onChange: (Value) -> Unit) {
    val values = setting.values.toSet()
    MultiSelect(
        name = name,
        options = setting.setting.localizedOptions,
        selectedOptions = setting.setting.options.mapIndexed { index, option ->
            if (values.contains(option)) index else null
        }.filterNotNull().toSet(),
        onChange = { onChange(it.map { index -> setting.setting.options[index] }.toValue()) },
    )
}

@Composable
private fun MultiSelectWithRemove(
    name: String,
    setting: Setting.MultiSelectWithRemoveSetting,
    onChange: (Value) -> Unit,
) {
    val values = setting.values.toSet()
    // A remove dialog stores a row index. Recreate it when the identities
    // change, even if two rows happen to have the same display name.
    key(setting.setting.options) {
        MultiSelect(
            name = name,
            options = setting.setting.localizedOptions,
            selectedOptions = setting.setting.options.mapIndexed { index, option ->
                if (values.contains(option)) index else null
            }.filterNotNull().toSet(),
            onChange = { onChange(it.map { index -> setting.setting.options[index] }.toValue()) },
            onRemove = { index ->
                onChange(MultiSelectWithRemoveCommandInner.Remove(setting.setting.options[index]).toValue())
            },
        )
    }
}

@Composable
private fun HueColorPicker(name: String, hue: Float, onChange: (Float) -> Unit) {
    val (displayedHue, setDisplayedHue) = throttledState(
        value = hue,
        duration = 250,
        onValueChange = { onChange(it) },
    )
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(text = name)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(displayedHue.roundToInt().toString())
                Spacer(
                    Modifier
                        .background(Color.hsv(displayedHue, 1f, 1f), CircleShape)
                        .size(24.dp),
                )
            }
        }

        Slider(
            modifier = Modifier.testTag("$name hue slider"),
            value = displayedHue,
            valueRange = 0f..360f,
            onValueChange = { setDisplayedHue(it) },
        )
    }
}

@Composable
private fun ImportString(name: String, confirmationMessage: String?, onImport: (String) -> Unit) {
    var isDialogOpen by remember { mutableStateOf(false) }
    var text by remember { mutableStateOf("") }
    if (isDialogOpen && confirmationMessage != null) {
        AlertDialog(
            onDismissRequest = { isDialogOpen = false },
            title = { Text(name) },
            text = { Text(confirmationMessage) },
            confirmButton = {
                Button(
                    onClick = {
                        onImport(text)
                        isDialogOpen = false
                        text = ""
                    },
                ) {
                    Text(stringResource(R.string.confirm))
                }
            },
            dismissButton = {
                Button(onClick = { isDialogOpen = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
    Row {
        TextField(
            modifier = Modifier.fillMaxWidth(),
            label = { Text(name) },
            value = text,
            onValueChange = { text = it },
            trailingIcon = {
                IconButton(
                    onClick = {
                        if (confirmationMessage != null) {
                            isDialogOpen = true
                        } else {
                            onImport(text)
                            text = ""
                        }
                    },
                ) {
                    Icon(
                        painter = painterResource(R.drawable.check_24px),
                        contentDescription = stringResource(R.string.import_),
                    )
                }
            },
        )
    }
}

@Composable
private fun Action(name: String, onExecute: () -> Unit) {
    Button(modifier = Modifier.fillMaxWidth(), onClick = onExecute) { Text(name) }
}

@Composable
private fun TimeOfDay(name: String, time: LocalTime, onChange: (LocalTime) -> Unit) {
    var timePickerState by remember { mutableStateOf<TimePickerState?>(null) }

    val userPrefers24HourTime = DateFormat.is24HourFormat(LocalContext.current)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(name)
        rememberTimePickerState()
        Button(
            onClick = {
                timePickerState = TimePickerState(
                    initialHour = time.hour,
                    initialMinute = time.minute,
                    is24Hour = userPrefers24HourTime,
                )
            },
        ) {
            val formatter = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
            val formattedTime = time.format(formatter)
            Text(formattedTime)
        }

        timePickerState?.let { currentTimePickerState ->
            TimePickerDialog(
                onDismissRequest = { timePickerState = null },
                confirmButton = {
                    Button(
                        onClick = {
                            onChange(LocalTime.of(currentTimePickerState.hour, currentTimePickerState.minute))
                            timePickerState = null
                        },
                    ) {
                        Text(stringResource(R.string.confirm))
                    }
                },
                title = { Text(name) },
            ) {
                TimePicker(currentTimePickerState)
            }
        }
    }
}
