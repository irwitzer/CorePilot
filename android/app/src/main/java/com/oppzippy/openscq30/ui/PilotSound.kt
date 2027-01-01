@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.oppzippy.openscq30.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oppzippy.openscq30.lib.wrapper.ModifiableSelectCommandInner
import com.oppzippy.openscq30.lib.wrapper.Setting
import com.oppzippy.openscq30.lib.wrapper.toValue
import kotlin.math.pow
import kotlin.math.roundToInt

@Composable
internal fun ModeCard(manager: DeviceSettingsManager, open: () -> Unit) {
    val items by manager.getSettingsInCategoryFlow("soundModes").collectAsState(emptyList())
    val mode = items.toMap()["ambientSoundMode"] as? Setting.SelectSetting
    Block(Modifier.padding(horizontal = 15.dp)) {
        Heading(tr("Geräuschsteuerung", "Noise control"), go = open)
        if (mode != null) {
            val order = listOf("NoiseCanceling", "Normal", "Transparency")
            val options = mode.setting.options.sortedBy { order.indexOf(it) }
            val labels = options.map {
                when (it) {
                    "NoiseCanceling" -> "ANC"
                    "Normal" -> "Normal"
                    "Transparency" -> tr("Transparenz", "Transparency")
                    else -> mode.setting.localizedOptions[mode.setting.options.indexOf(it)]
                }
            }
            Strip(
                labels,
                options.indexOf(mode.value),
                options.map {
                    when (it) {
                        "NoiseCanceling" -> "anc"
                        "Transparency" -> "clear"
                        else -> "normal"
                    }
                },
            ) {
                manager.setSettingValues(listOf("ambientSoundMode" to options[it].toValue()))
            }
        }
    }
}

@Composable
internal fun PilotSound(manager: DeviceSettingsManager, onOpen: (String) -> Unit) {
    val cats by manager.categoryIdsFlow.collectAsState(emptyList())
    val settings = manager.group("equalizer", cats)
    val eq = settings["volumeAdjustments"] as? Setting.EqualizerSetting
    val presets = settings["presetEqualizerProfile"] as? Setting.PresetEqualizerProfileSelect
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 19.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(tr("Klang", "Sound"), Modifier.weight(1f), fontSize = 28.sp, fontWeight = FontWeight.Bold)
        }
        if ("soundModes" in cats) ModeCard(manager) { onOpen("soundModes") }
        if ("equalizer" in cats) {
            Block(Modifier.padding(horizontal = 15.dp)) {
                val boom = settings["boomPreset"] as? Setting.SelectSetting
                if (boom != null) {
                    BoomProfiles(manager, boom)
                    if (boom.value != "Custom") {
                        Text(
                            tr(
                                "Die Regler zeigen deine gespeicherte eigene Kurve. Eine Änderung aktiviert sie.",
                                "The sliders show your stored custom curve. Editing activates it.",
                            ),
                            color = dim,
                            fontSize = 13.sp,
                        )
                    }
                } else {
                    Heading("Equalizer", tr("Profile", "Profiles")) { onOpen("equalizer") }
                }
                if (eq != null && eq.value.size >= 2 && eq.value.size == eq.setting.bandHz.size &&
                    eq.setting.max > eq.setting.min
                ) {
                    fun update(values: List<Short>) {
                        manager.setSettingValues(listOf("volumeAdjustments" to values.toValue()))
                    }
                    val custom = settings["customEqualizerProfile"] as? Setting.ModifiableSelectSetting
                    if (boom != null && custom != null && custom.setting.options.isNotEmpty()) {
                        Row(Modifier.horizontalScroll(rememberScrollState())) {
                            custom.setting.options.forEach { profile ->
                                TextButton(onClick = {
                                    manager.setSettingValues(listOf("customEqualizerProfile" to profile.toValue()))
                                }) {
                                    Text(profile)
                                }
                            }
                        }
                    }
                    val active = presets?.select?.options?.indexOf(presets.value) ?: -1
                    val name =
                        presets?.select?.localizedOptions?.getOrNull(active) ?: custom?.value
                            ?: tr("Eigene Kurve", "Custom curve")
                    Text("$name · dB", color = dim, fontSize = 13.sp)
                    Bands(eq, ::update)
                    if (!eq.readOnly) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            if (eq.setting.min <= 0 &&
                                eq.setting.max >= 0
                            ) {
                                TextButton(onClick = { update(List(eq.value.size) { 0.toShort() }) }) {
                                    Glyph("reset", blue, 17)
                                    Text(tr(" Auf 0 dB", " Reset to 0 dB"))
                                }
                            }
                            if (custom != null) {
                                SaveCurve(custom.setting.options) {
                                    manager.setSettingValues(
                                        listOf(
                                            "customEqualizerProfile" to ModifiableSelectCommandInner.Add(it).toValue(),
                                        ),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        val misc = manager.group("miscellaneous", cats)
        val surround = misc["surroundSound"] as? Setting.ToggleSetting
        if (surround != null) {
            Block(Modifier.padding(horizontal = 15.dp)) {
                PilotToggle(tr("3D-Sound", "3D sound"), surround.value) {
                    manager.setSettingValues(listOf("surroundSound" to it.toValue()))
                }
            }
        }
        if (presets != null) {
            Text(
                tr("Klangprofile", "Sound presets"),
                Modifier.padding(horizontal = 18.dp),
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
            )
            presets.select.options.indices.chunked(2).forEach { indices ->
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 15.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    indices.forEach { i ->
                        val option = presets.select.options[i]
                        val chosen = option == presets.value
                        val shape = RoundedCornerShape(18.dp)
                        Column(
                            Modifier.weight(1f).clip(shape).background(if (chosen) tint else paper)
                                .then(if (chosen) Modifier.border(2.dp, blue, shape) else Modifier).clickable {
                                    manager.setSettingValues(listOf("presetEqualizerProfile" to option.toValue()))
                                }.padding(14.dp),
                        ) {
                            Text(
                                presets.select.localizedOptions[i],
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                            )
                            presets.presets.getOrNull(i)?.let {
                                Curve(
                                    it,
                                    presets.equalizer.min.toFloat(),
                                    presets.equalizer.max.toFloat(),
                                    Modifier.fillMaxWidth().height(46.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Curve(values: List<Short>, low: Float, high: Float, modifier: Modifier) {
    val color = blue
    Canvas(modifier) {
        if (values.size < 2 || high <= low) return@Canvas
        val w = size.width / values.size
        val path = Path()
        var last = 0f
        values.forEachIndexed { i, v ->
            val x = (i + .5f) * w
            val y = size.height * (high - v) / (high - low)
            if (i == 0) path.moveTo(x, y) else path.cubicTo(x - w / 2, last, x - w / 2, y, x, y)
            last = y
            drawCircle(color, 3.dp.toPx(), Offset(x, y))
        }
        drawPath(path, color, style = Stroke(2.dp.toPx()))
        path.lineTo(size.width - w / 2, size.height)
        path.lineTo(w / 2, size.height)
        path.close()
        drawPath(path, Brush.verticalGradient(listOf(color.copy(alpha = .28f), Color.Transparent)))
    }
}

@Composable
internal fun Bands(eq: Setting.EqualizerSetting, send: (List<Short>) -> Unit) {
    val low = eq.setting.min.toFloat()
    val high = eq.setting.max.toFloat()
    var draft by remember(eq) { mutableStateOf(eq.value) }
    Curve(draft, low, high, Modifier.fillMaxWidth().height(104.dp))
    if (eq.readOnly) return
    Row(Modifier.fillMaxWidth()) {
        draft.forEachIndexed { i, value ->
            val hz = eq.setting.bandHz[i].toInt()
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                val db = value / 10f.pow(eq.setting.fractionDigits.toInt())
                Text(db.toString().replace('.', ','), fontSize = 11.sp, color = blue)
                val state = remember(eq) { SliderState(value.toFloat(), 0, low..high) }
                Slider(
                    state = state,
                    interactionSource = remember { MutableInteractionSource() },
                    thumb = {
                        Box(Modifier.size(18.dp).background(blue, CircleShape).border(2.dp, paper, CircleShape))
                    },
                    track = {
                        val primary = blue
                        val pale = tint
                        Canvas(Modifier.fillMaxWidth().height(5.dp)) {
                            val y = size.height / 2
                            drawLine(pale, Offset(0f, y), Offset(size.width, y), size.height)
                            drawLine(
                                primary,
                                Offset(0f, y),
                                Offset(size.width * (value - low) / (high - low), y),
                                size.height,
                            )
                        }
                    },
                    onValueChange = { v ->
                        state.value = v
                        draft = draft.toMutableList().apply { set(i, v.roundToInt().toShort()) }
                    },
                    onValueChangeFinished = { send(draft) },
                    modifier = Modifier.height(128.dp).fillMaxWidth().semantics {
                        contentDescription = "$hz Hz"
                    }.layout { measurable, c ->
                        val slider = measurable.measure(Constraints.fixed(c.maxHeight, c.maxWidth))
                        layout(c.maxWidth, c.maxHeight) {
                            slider.placeWithLayer(
                                (c.maxWidth - c.maxHeight) / 2,
                                (c.maxHeight - c.maxWidth) / 2,
                            ) { rotationZ = -90f }
                        }
                    },
                )
                Text(
                    if (hz >=
                        1000
                    ) {
                        (hz / 1000f).toString().removeSuffix(".0").replace('.', ',') + "k"
                    } else {
                        "$hz"
                    },
                    fontSize = 11.sp,
                    color = dim,
                )
            }
        }
    }
}

@Composable
private fun SaveCurve(existing: List<String>, save: (String) -> Unit) {
    var editing by remember { mutableStateOf(false) }
    TextButton(onClick = { editing = true }) { Text(tr("Kurve speichern", "Save curve")) }
    if (editing) {
        var name by remember { mutableStateOf("") }
        AlertDialog(onDismissRequest = {
            editing = false
        }, title = { Text(tr("Kurve speichern", "Save curve")) }, text = {
            OutlinedTextField(
                name,
                { name = it.take(36) },
                singleLine = true,
                label = { Text(tr("Profilname", "Preset name")) },
                isError =
                    name.trim() in existing,
            )
        }, confirmButton = {
            TextButton(enabled = name.isNotBlank() && name.trim() !in existing, onClick = {
                save(name.trim())
                editing = false
            }) { Text(tr("Speichern", "Save")) }
        }, dismissButton = { TextButton(onClick = { editing = false }) { Text(tr("Abbrechen", "Cancel")) } })
    }
}
