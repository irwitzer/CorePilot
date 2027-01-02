@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.oppzippy.openscq30.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oppzippy.openscq30.lib.wrapper.ModifiableSelectCommandInner
import com.oppzippy.openscq30.lib.wrapper.Setting
import com.oppzippy.openscq30.lib.wrapper.toValue
import com.oppzippy.openscq30.ui.deviceselection.AudioEntry
import kotlin.math.pow
import kotlin.math.roundToInt

@Composable
internal fun ModeCard(manager: DeviceSettingsManager, open: () -> Unit) {
    val items by manager.getSettingsInCategoryFlow("soundModes").collectSettings()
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
            val icons = options.map {
                when (it) {
                    "NoiseCanceling" -> "anc"
                    "Transparency" -> "clear"
                    else -> "normal"
                }
            }
            fun choose(index: Int) {
                manager.setSettingValues(listOf("ambientSoundMode" to options[index].toValue()))
            }
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                if (maxWidth / options.size.coerceAtLeast(1) < 82.dp * LocalDensity.current.fontScale) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        labels.forEachIndexed { index, label ->
                            val active = options[index] == mode.value
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                                    .background(if (active) tint else base)
                                    .clickable(role = androidx.compose.ui.semantics.Role.RadioButton) { choose(index) }
                                    .semantics { selected = active }.heightIn(min = 48.dp).padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Glyph(icons[index], if (active) blue else dim)
                                Text(label, Modifier.weight(1f), fontSize = 14.sp)
                                if (active) Glyph("check", blue, 16)
                            }
                        }
                    }
                } else {
                    Strip(labels, options.indexOf(mode.value), icons, ::choose)
                }
            }
        }
    }
}

@Composable
internal fun SoundPage(
    entry: AudioEntry,
    manager: DeviceSettingsManager?,
    carousel: DeviceCarousel?,
    demo: Boolean,
    media: Boolean,
    connecting: Boolean,
    released: Boolean,
    retry: (() -> Unit)?,
    onOpen: (String) -> Unit,
) {
    val scroll = key(entry.address) { rememberScrollState() }
    Column(
        Modifier.fillMaxSize().verticalScroll(scroll).padding(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(tr("Klang", "Sound"), Modifier.padding(horizontal = 16.dp), fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Block(Modifier.padding(horizontal = 15.dp)) {
            SelectedProduct(entry, carousel, productStatus(demo, media, manager != null), "sound-device")
        }
        key(entry.address, manager) {
            when {
                manager != null -> ModelSound(manager, onOpen)

                connecting -> SoundMessage(tr("Steuerung wird verbunden …", "Connecting controls …"))

                isBoomTwo(entry.name) && media -> BoomSound(entry.address)

                retry != null -> SoundMessage(
                    if (released) {
                        tr("Steuerung freigegeben", "Controls released")
                    } else {
                        tr("Gerätesteuerung nicht verfügbar", "Device controls unavailable")
                    },
                    tr("Für die Klangeinstellungen die Steuerung übernehmen.", "Take control to adjust the sound."),
                    retry,
                )

                else -> SoundMessage(
                    tr("Keine Klangsteuerung verfügbar", "Sound controls unavailable"),
                    tr(
                        "OwlSwitch kann den Klang dieses Geräts derzeit nicht verändern.",
                        "OwlSwitch cannot adjust the sound of this device yet.",
                    ),
                )
            }
        }
    }
}

@Composable
private fun SoundMessage(title: String, body: String? = null, retry: (() -> Unit)? = null) {
    Block(Modifier.padding(horizontal = 15.dp).testTag("sound-message")) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Glyph("sound", blue, 24)
            Text(title, fontWeight = FontWeight.SemiBold)
        }
        if (body != null) Text(body, color = dim, fontSize = 14.sp)
        if (retry != null) TextButton(onClick = retry) { Text(tr("Steuerung übernehmen", "Take control")) }
    }
}

// Read only the preset. Opening Sound must not query or change the speaker alarm or power.
@Composable
private fun BoomSound(address: String) {
    val context = LocalContext.current
    val speaker = remember(address) { BoomTwo(context, address) }
    var selected by remember { mutableStateOf<Int?>(null) }
    var target by remember { mutableStateOf<Int?>(null) }
    var pending by remember { mutableStateOf(true) }
    LaunchedEffect(pending) {
        if (pending) {
            selected = speaker.preset(target)
            target = null
            pending = false
        }
    }
    Column(Modifier.padding(horizontal = 15.dp)) {
        BoomProfileCard(selected, pending, pending, retry = { pending = true }) {
            target = it
            pending = true
        }
    }
}

@Composable
internal fun BoomProfileCard(preset: Int?, busy: Boolean, locked: Boolean, retry: () -> Unit, choose: (Int) -> Unit) {
    Block(Modifier.testTag("boom-profiles")) {
        SectionTitle(tr("Klangprofile", "Sound presets"))
        val titles = listOf(
            "Signature",
            tr("Podcast / Gesang", "Podcast / Vocals"),
            tr("Intim", "Intimate"),
            tr("Bassverstärkung", "Bass boost"),
        )
        ProfileTiles(titles, preset ?: -1, enabled = !locked && preset != null, select = choose)
        if (busy) {
            Text(tr("Profil wird geprüft …", "Checking preset …"), color = dim, fontSize = 13.sp)
        } else if (preset == null) {
            Text(
                tr(
                    "Klangprofil nicht bestätigt. Andere Steuer-App schließen und aktualisieren.",
                    "Sound profile unconfirmed. Close other control apps and refresh.",
                ),
                color = dim,
            )
            TextButton(onClick = retry) { Text(tr("Aktualisieren", "Refresh")) }
        }
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(title, fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
}

@Composable
private fun ModelSound(manager: DeviceSettingsManager, onOpen: (String) -> Unit) {
    val cats by manager.categoryIdsFlow.collectSettings()
    val settings = manager.group("equalizer", cats)
    val misc = manager.group("miscellaneous", cats)
    val eq = (settings["volumeAdjustments"] as? Setting.EqualizerSetting)?.takeIf {
        it.value.size >= 2 && it.value.size == it.setting.bandHz.size && it.setting.max > it.setting.min
    }
    val factory = settings["presetEqualizerProfile"] as? Setting.PresetEqualizerProfileSelect
    val boom = settings["boomPreset"] as? Setting.SelectSetting
    val custom = settings["customEqualizerProfile"] as? Setting.ModifiableSelectSetting
    val toggles = listOf(
        "bassUp" to "BassUp",
        "surroundSound" to tr("3D-Sound", "3D sound"),
        "spatialAudio" to tr("Räumliches Audio", "Spatial audio"),
        "dolbyAudio" to "Dolby Audio",
        "soundLeakCompensation" to tr("Klangverlust ausgleichen", "Sound leakage compensation"),
    ).mapNotNull { (id, name) ->
        val toggle = (if (id == "bassUp") settings else misc)[id] as? Setting.ToggleSetting
        toggle?.let { Triple(id, name, it.value) }
    }
    val noise = "soundModes" in cats && manager.group("soundModes", cats).isNotEmpty()
    val padded = Modifier.padding(horizontal = 15.dp)
    if (noise) ModeCard(manager) { onOpen("soundModes") }
    if (toggles.isNotEmpty()) {
        Block(padded.testTag("sound-effects")) {
            for ((id, name, value) in toggles) {
                PilotToggle(name, value) { manager.setSettingValues(listOf(id to it.toValue())) }
            }
        }
    }
    val factoryNames = if (boom !=
        null
    ) {
        speakerProfiles(manager.model, boom)
    } else {
        factory?.select?.localizedOptions.orEmpty()
    }
    val active =
        boom?.let { it.setting.options.indexOf(it.value) } ?: factory?.select?.options?.indexOf(factory.value) ?: -1
    val own = custom?.setting?.options.orEmpty()
    if (factoryNames.isNotEmpty() || own.isNotEmpty()) {
        Block(padded.testTag("sound-profiles")) {
            SectionTitle(tr("Klangprofile", "Sound presets"))
            if (factoryNames.isNotEmpty()) {
                ProfileTiles(factoryNames, active, factory) { index ->
                    val choice = if (boom != null) {
                        "boomPreset" to boom.setting.options[index].toValue()
                    } else {
                        "presetEqualizerProfile" to requireNotNull(factory).select.options[index].toValue()
                    }
                    manager.setSettingValues(listOf(choice))
                }
            }
            if (own.isNotEmpty()) {
                Text(tr("Gespeicherte Kurven", "Saved curves"), color = dim, fontSize = 14.sp)
                ProfileTiles(own, own.indexOf(custom?.value)) {
                    manager.setSettingValues(listOf("customEqualizerProfile" to own[it].toValue()))
                }
            }
        }
    }
    if (eq == null) {
        if (!noise && toggles.isEmpty() && factoryNames.isEmpty() && own.isEmpty()) {
            SoundMessage(tr("Keine Klangsteuerung verfügbar", "Sound controls unavailable"))
        }
        return
    }
    Block(padded.testTag("sound-equalizer")) {
        if (boom == null) {
            Heading("Equalizer", tr("Profile", "Profiles")) { onOpen("equalizer") }
        } else {
            SectionTitle("Equalizer")
        }
        val name = custom?.value ?: factoryNames.getOrNull(active) ?: tr("Eigene Kurve", "Custom curve")
        if (boom != null && boom.value != "Custom") {
            Text(
                tr(
                    "Die Regler zeigen deine eigene Kurve. Eine Änderung aktiviert sie.",
                    "The sliders show your custom curve. Editing activates it.",
                ),
                color = dim,
                fontSize = 13.sp,
            )
        } else {
            Text("$name · dB", color = dim, fontSize = 13.sp)
        }
        fun update(values: List<Short>) {
            manager.setSettingValues(listOf("volumeAdjustments" to values.toValue()))
        }
        Bands(eq, ::update)
        if (!eq.readOnly) {
            androidx.compose.foundation.layout.FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                if (eq.setting.min <= 0 && eq.setting.max >= 0) {
                    TextButton(onClick = { update(List(eq.value.size) { 0.toShort() }) }) {
                        Glyph("reset", blue, 17)
                        Text(tr(" Auf 0 dB", " Reset to 0 dB"))
                    }
                }
                if (custom != null) CurveActions(manager, custom)
            }
        }
    }
}

@Composable
private fun ProfileTiles(
    labels: List<String>,
    active: Int,
    factory: Setting.PresetEqualizerProfileSelect? = null,
    enabled: Boolean = true,
    select: (Int) -> Unit,
) {
    var expanded by remember(labels) { mutableStateOf(false) }
    val compact = labels.size > 6 && !expanded
    val indices = if (compact &&
        active >= 4
    ) {
        listOf(0, 1, 2, active)
    } else {
        labels.indices.take(if (compact) 4 else labels.size)
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val scale = LocalDensity.current.fontScale
        val columns = when {
            maxWidth < 235.dp * scale -> 1
            maxWidth >= 600.dp * scale && indices.size == 4 -> 4
            maxWidth >= 600.dp * scale && indices.size > 4 -> 3
            else -> 2
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            indices.chunked(columns).forEach { group ->
                Row(
                    Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    for (index in group) {
                        val chosen = active == index
                        val background by animateColorAsState(if (chosen) tint else base.copy(alpha = .64f), tween(135))
                        val shape = RoundedCornerShape(15.dp)
                        Column(
                            Modifier.weight(1f).fillMaxHeight().clip(shape).background(background)
                                .border(1.dp, if (chosen) blue else dim.copy(alpha = .15f), shape)
                                .clickable(enabled = enabled, role = androidx.compose.ui.semantics.Role.RadioButton) {
                                    select(index)
                                }
                                .semantics {
                                    selected = chosen
                                }.heightIn(min = 50.dp).padding(horizontal = 11.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Text(
                                    labels[index],
                                    Modifier.weight(1f),
                                    color = if (enabled || chosen) ink else dim,
                                    fontSize = 14.sp,
                                    fontWeight = if (chosen) FontWeight.Bold else FontWeight.Medium,
                                )
                                if (chosen) Glyph("check", blue, 16)
                            }
                            factory?.presets?.getOrNull(index)?.let {
                                Curve(
                                    it,
                                    factory.equalizer.min.toFloat(),
                                    factory.equalizer.max.toFloat(),
                                    Modifier.fillMaxWidth().padding(top = 8.dp).height(32.dp),
                                )
                            }
                        }
                    }
                    repeat(columns - group.size) { Box(Modifier.weight(1f)) }
                }
            }
        }
    }
    if (labels.size > 6) {
        TextButton(onClick = { expanded = !expanded }) {
            Text(
                if (expanded) {
                    tr("Weniger anzeigen", "Show less")
                } else {
                    tr("Alle Profile anzeigen", "Show all presets") + " (" + labels.size + ")"
                },
            )
        }
    }
}

@Composable
private fun Curve(values: List<Short>, low: Float, high: Float, modifier: Modifier, editor: Boolean = false) {
    val color = blue
    val grid = dim.copy(alpha = .16f)
    Canvas(modifier) {
        if (values.size < 2 || high <= low) return@Canvas
        val w = size.width / values.size
        if (editor) {
            for (step in 0..4) {
                val y = size.height * step / 4f
                drawLine(grid, Offset(0f, y), Offset(size.width, y), if (step == 2) 1.dp.toPx() else .5.dp.toPx())
            }
        }
        val path = Path()
        var last = 0f
        values.forEachIndexed { i, v ->
            val x = (i + .5f) * w
            val y = size.height * (high - v) / (high - low)
            if (i == 0) path.moveTo(x, y) else path.cubicTo(x - w / 2, last, x - w / 2, y, x, y)
            last = y
            if (editor) drawCircle(color, 3.dp.toPx(), Offset(x, y))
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
    if (draft.size < 2 || draft.size != eq.setting.bandHz.size || high <= low) return
    val scale = LocalDensity.current.fontScale
    val barWidth = 32.dp * scale.coerceAtLeast(1f)
    androidx.compose.animation.Crossfade(
        targetState = eq.value,
        animationSpec = tween(140),
        label = "EQ preset",
    ) { original ->
        Curve(
            if (original ==
                eq.value
            ) {
                draft
            } else {
                original
            },
            low,
            high,
            Modifier.fillMaxWidth().height(94.dp).padding(vertical = 5.dp),
            true,
        )
    }
    if (eq.readOnly) return
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val availableWidth = maxWidth
        val overflow = barWidth * draft.size > availableWidth
        val scroll = rememberScrollState()
        Column {
            Row(if (overflow) Modifier.horizontalScroll(scroll) else Modifier.fillMaxWidth()) {
                draft.forEachIndexed { i, value ->
                    val hz = eq.setting.bandHz[i].toInt()
                    Column(
                        if (overflow) Modifier.width(barWidth) else Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        val db = value / 10f.pow(eq.setting.fractionDigits.toInt())
                        Text(
                            if (db % 1f ==
                                0f
                            ) {
                                db.toInt().toString()
                            } else {
                                db.toString().replace('.', ',')
                            },
                            fontSize = 11.sp,
                            color = blue,
                            maxLines = 1,
                        )
                        val state = remember(eq) { SliderState(value.toFloat(), 0, low..high) }
                        Slider(
                            state = state,
                            interactionSource = remember { MutableInteractionSource() },
                            thumb = {
                                Box(Modifier.size(16.dp).background(blue, CircleShape).border(2.dp, paper, CircleShape))
                            },
                            track = {
                                val primary = blue
                                val pale = tint
                                Canvas(Modifier.fillMaxWidth().height(4.dp)) {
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
                            modifier = Modifier.height(128.dp).fillMaxWidth().testTag("band-$hz").semantics {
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
            if (overflow) {
                val thumb = blue
                val track = dim.copy(alpha = .18f)
                Canvas(Modifier.fillMaxWidth().padding(top = 8.dp).height(3.dp)) {
                    val visible = size.width / (size.width + scroll.maxValue)
                    val left = scroll.value * visible
                    drawLine(track, Offset.Zero, Offset(size.width, 0f), size.height)
                    drawLine(thumb, Offset(left, 0f), Offset(left + size.width * visible, 0f), size.height)
                }
            }
        }
    }
}

private enum class CurveAction { Save, Rename, Delete }

@Composable
private fun CurveActions(manager: DeviceSettingsManager, custom: Setting.ModifiableSelectSetting) {
    val existing = custom.setting.options
    val current = custom.value?.takeIf { it in existing }
    var action by remember(current) { mutableStateOf<CurveAction?>(null) }
    val save = tr("Kurve speichern", "Save curve")
    val rename = tr("Umbenennen", "Rename")
    val delete = tr("Löschen", "Delete")
    TextButton(onClick = { action = CurveAction.Save }) { Text(save) }
    if (current != null) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = { action = CurveAction.Rename }) {
                Glyph("edit", blue, 16)
                Text(" $rename")
            }
            TextButton(onClick = { action = CurveAction.Delete }) {
                Glyph("trash", blue, 16)
                Text(" $delete")
            }
        }
    }
    val operation = action ?: return
    var name by remember(operation) { mutableStateOf(if (operation == CurveAction.Rename) current.orEmpty() else "") }
    val removing = operation == CurveAction.Delete
    val duplicate = name.trim() in existing
    val title = when (operation) {
        CurveAction.Save -> save
        CurveAction.Rename -> rename
        CurveAction.Delete -> tr("Kurve löschen?", "Delete curve?")
    }
    AlertDialog(
        onDismissRequest = { action = null },
        title = { Text(title) },
        text = {
            if (removing) {
                Text(current.orEmpty())
            } else {
                OutlinedTextField(
                    name,
                    { name = it.take(36) },
                    singleLine = true,
                    label = { Text(tr("Profilname", "Preset name")) },
                    isError = duplicate && name.trim() != current,
                )
            }
        },
        confirmButton = {
            TextButton(enabled = removing || (name.isNotBlank() && !duplicate), onClick = {
                when (operation) {
                    CurveAction.Rename -> manager.renameCurve(requireNotNull(current), name.trim())

                    else -> {
                        val change = if (removing) {
                            ModifiableSelectCommandInner.Remove(requireNotNull(current))
                        } else {
                            ModifiableSelectCommandInner.Add(name.trim())
                        }
                        manager.setSettingValues(listOf("customEqualizerProfile" to change.toValue()))
                    }
                }
                action = null
            }) { Text(if (removing) delete else tr("Speichern", "Save")) }
        },
        dismissButton = { TextButton(onClick = { action = null }) { Text(tr("Abbrechen", "Cancel")) } },
    )
}
