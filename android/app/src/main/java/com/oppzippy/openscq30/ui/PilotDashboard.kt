@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.oppzippy.openscq30.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import com.oppzippy.openscq30.R
import com.oppzippy.openscq30.lib.bindings.translateDeviceModel
import com.oppzippy.openscq30.lib.wrapper.MultiSelectWithRemoveCommandInner
import com.oppzippy.openscq30.lib.wrapper.Setting
import com.oppzippy.openscq30.lib.wrapper.toValue
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val deviceIcons = listOf("phone", "laptop", "tablet", "pc", "tv", "music", "speaker")
private val iconLabels get() = listOf(
    tr("Handy", "Phone"),
    "Laptop",
    "Tablet",
    "PC",
    "TV",
    tr("Musik", "Music"),
    tr("Box", "Speaker"),
)

private class DragTargets {
    val bounds = mutableMapOf<String, Rect>()
    var pointer by mutableStateOf<Offset?>(null)
    var root = Offset.Zero
    val over get() = pointer?.let { point -> bounds.entries.firstOrNull { point in it.value }?.key }
    fun source(onDrop: (String) -> Unit): Modifier = Modifier.composed {
        var origin by remember { mutableStateOf(Offset.Zero) }
        val drop by rememberUpdatedState(onDrop)
        Modifier.onGloballyPositioned { origin = it.positionInRoot() }.pointerInput(this@DragTargets) {
            try {
                detectDragGestures(
                    onDragStart = { pointer = origin + it },
                    onDragCancel = { pointer = null },
                    onDragEnd = {
                        val id = over
                        pointer = null
                        if (id != null) drop(id)
                    },
                ) { change, _ ->
                    change.consume()
                    pointer = origin + change.position
                }
            } finally {
                pointer = null
            }
        }
    }
}

@Composable
internal fun Dashboard(
    audioLinked: Boolean?,
    manager: DeviceSettingsManager,
    demo: Boolean,
    showPeers: Boolean,
    onPeersOpened: () -> Unit,
    onDevices: () -> Unit,
    onOpen: (String) -> Unit,
    disconnect: () -> Unit,
) {
    val prefs = pilotPreferences()
    val address = manager.address
    val model = manager.model
    val categories by manager.categoryIdsFlow.collectAsState(emptyList())
    val info = manager.group("deviceInformation", categories)
    val multi = manager.group("dualConnections", categories)
    val peers = multi["dualConnectionsDevices"] as? Setting.MultiSelectWithRemoveSetting
    val ids = peers?.setting?.options.orEmpty()
    val active = peers?.values.orEmpty()
    val enabled = (multi["dualConnections"] as? Setting.ToggleSetting)?.value == true
    val switching by manager.switching.collectAsState()
    val waiting = switching?.result == null && switching != null
    var revision by remember { mutableIntStateOf(0) }
    var fixed by remember { mutableStateOf(prefs.getString("pin-$address", null)) }
    val pin = fixed?.takeIf { it in active } ?: if (demo && fixed == null) active.firstOrNull() else null
    val keep = pin ?: active.singleOrNull()
    val second = active.firstOrNull { it != keep }
    val drag = remember(ids) { DragTargets() }
    val scope = rememberCoroutineScope()
    val progress = remember { Animatable(1f) }
    var path by remember { mutableStateOf<Pair<Offset, Offset>?>(null) }
    var flight by remember { mutableStateOf<String?>(null) }
    var panel by remember { mutableStateOf("") }
    LaunchedEffect(showPeers) {
        if (showPeers) {
            panel = "peers"
            onPeersOpened()
        }
    }
    var editing by remember { mutableStateOf<String?>(null) }
    var deleting by remember { mutableStateOf<String?>(null) }
    val deviceName = translateDeviceModel(model).removePrefix("Soundcore ")
    val title = remember(revision) { prefs.getString("name-$address", null) ?: deviceName }
    fun source(id: String): String {
        val raw = peers?.setting?.localizedOptions?.getOrNull(ids.indexOf(id)).orEmpty()
        val name = if (demo) {
            when (raw) {
                "Phone" -> tr("Handy", "Phone")
                "Computer" -> "Laptop"
                else -> raw
            }
        } else {
            raw
        }
        return prefs.getString("name-$address-$id", null)
            ?: name.ifBlank { tr("Gerät ", "Device ") + (ids.indexOf(id) + 1) }
    }
    fun symbol(id: String): String {
        val name = source(id).lowercase()
        val fallback = when {
            "phone" in name || "handy" in name || "pixel" in name || "poco" in name -> "phone"
            "tablet" in name || "ipad" in name || "galaxy tab" in name -> "tablet"
            "laptop" in name || "book" in name || "fujitsu" in name -> "laptop"
            "tv" in name -> "tv"
            "pc" in name || "computer" in name -> "pc"
            else -> "music"
        }
        return prefs.getString("icon-$address-$id", null)?.takeIf { it in deviceIcons } ?: fallback
    }
    fun route(id: String) {
        if (waiting || flight != null || !enabled) return
        if (id in active || keep == null) {
            panel = "peers"
            return
        }
        if (id !in ids) return
        panel = ""
        flight = id
        manager.switchTo(id, keep, second, prefs.getBoolean("recover", true))
        val from = second?.let { drag.bounds[it]?.center }
        val endPoint = drag.bounds[id]?.center
        scope.launch {
            if (from != null && endPoint != null) {
                path = from to endPoint
                progress.snapTo(0f)
                progress.animateTo(1f, tween(320))
                path = null
            } else {
                delay(320)
            }
            flight = null
        }
    }
    var savedOrder by remember(address) {
        mutableStateOf(prefs.getString("order-$address", null).orEmpty().split(",").filter(String::isNotEmpty))
    }
    val ordered = remember(ids, pin, savedOrder) { orderedPeers(savedOrder, ids, pin) }
    var arranging by remember { mutableStateOf(false) }
    fun move(id: String, delta: Int) {
        val reordered = movePeer(ordered, pin, id, delta)
        savedOrder = reordered + (savedOrder - reordered.toSet())
        prefs.edit { putString("order-$address", savedOrder.joinToString(",")) }
    }
    LaunchedEffect(ordered) {
        // Partial reports during a handoff must not erase the user's ordering.
        val additions = ordered - savedOrder.toSet()
        if (additions.isNotEmpty()) {
            savedOrder += additions
            prefs.edit { putString("order-$address", savedOrder.joinToString(",")) }
        }
        drag.bounds.keys.retainAll(ordered.toSet())
    }
    val failure by manager.lastFailure.collectAsState()
    fun fix(id: String) {
        if (!waiting && id in active) {
            fixed = id
            prefs.edit { putString("pin-$address", id) }
        }
    }
    val restoring = switching?.restoring == true
    val destination = if (restoring) switching?.previous else flight ?: switching?.target
    val hovering by remember(drag) { androidx.compose.runtime.derivedStateOf { drag.over } }
    val dragging by remember(drag) { androidx.compose.runtime.derivedStateOf { drag.pointer != null } }
    val profiles by manager.quickPresetsFlow.collectAsState()
    val dark = paper.luminance() < .5f
    Box(Modifier.fillMaxSize().onGloballyPositioned { drag.root = it.positionInRoot() }) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                Modifier.fillMaxWidth().background(
                    Brush.linearGradient(
                        if (dark) {
                            listOf(base, Color(0xff174878), base)
                        } else {
                            listOf(Color(0xffecf4ff), Color(0xffd5ecff), Color(0xffc6faf0))
                        },
                    ),
                ).padding(horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(Modifier.fillMaxWidth().padding(top = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).clickable(onClick = onDevices)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                title,
                                Modifier.weight(1f, false),
                                fontSize = 27.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Glyph("down", dim)
                        }
                        Text(
                            when {
                                demo -> "●  Demo"

                                audioLinked == true -> tr(
                                    "●  Audio und Steuerung verbunden",
                                    "●  Audio and controls connected",
                                )

                                audioLinked == false -> tr(
                                    "Nur Steuerung · Kein Audio vom Handy",
                                    "Controls only · No phone audio",
                                )

                                else -> tr("Steuerung verbunden", "Controls connected")
                            },
                            color = if (!demo && audioLinked == false) blue else mint,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(
                        onClick = {
                            panel = "device"
                        },
                        modifier = Modifier.background(paper.copy(alpha = .74f), CircleShape).semantics {
                            contentDescription =
                                tr("Geräteeinstellungen", "Device settings")
                        },
                    ) { Glyph("gear") }
                }
                Box(Modifier.fillMaxWidth().height(153.dp), contentAlignment = Alignment.Center) {
                    val rings = prefs.getBoolean("rings", true)
                    val glow = blue
                    val haloOpacity = if (dark) .32f else .92f
                    Canvas(Modifier.fillMaxSize()) {
                        val w = size.width
                        val h = size.height
                        if (rings) {
                            val radius = h * 1.12f
                            drawCircle(
                                androidx.compose.ui.graphics.Brush.radialGradient(
                                    listOf(
                                        Color.White.copy(alpha = if (dark) .13f else .86f),
                                        glow.copy(alpha = .09f),
                                        Color.Transparent,
                                    ),
                                    center,
                                    radius,
                                ),
                                radius,
                            )
                            rotate(-14f) {
                                repeat(4) { i ->
                                    val x = h * (.81f + .18f * i)
                                    val y = h * (.26f + .095f * i)
                                    drawOval(
                                        Color.White.copy(alpha = haloOpacity / (1 + i * .42f)),
                                        topLeft = center - Offset(x, y),
                                        size = androidx.compose.ui.geometry.Size(
                                            x * 2,
                                            y * 2,
                                        ),
                                        style = Stroke((1.6f - i * .28f).dp.toPx()),
                                    )
                                }
                            }
                        } else {
                            repeat(16) { i ->
                                val f = i / 16f
                                val line = Path().apply {
                                    moveTo(-80f, h * (.2f + .5f * f))
                                    cubicTo(
                                        w * .3f,
                                        h * (1.9f - f),
                                        w * .62f,
                                        h * (f - 1f),
                                        w + 80f,
                                        h * (.35f + .5f * f),
                                    )
                                }
                                drawPath(
                                    line,
                                    Color.White.copy(alpha = if (dark) .2f else .68f),
                                    style = Stroke(1.dp.toPx()),
                                )
                            }
                        }
                    }
                    val product = Modifier.fillMaxHeight().padding(
                        vertical = 9.dp,
                    ).testTag("product").then(if (enabled) drag.source(::route) else Modifier)
                    if (model == "SoundcoreA3968") {
                        Image(painterResource(R.drawable.sport_x20), title, product)
                    } else {
                        Box(product.width(170.dp), contentAlignment = Alignment.Center) {
                            Glyph(
                                if ("A3116" in
                                    model
                                ) {
                                    "speaker"
                                } else {
                                    "phones"
                                },
                                ink,
                                108,
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    listOf(
                        "batteryLevelLeft" to "L",
                        "batteryLevelRight" to "R",
                        "caseBatteryLevel" to "Case",
                        "batteryLevel" to tr("Akku", "Battery"),
                    ).forEach { (key, name) ->
                        val v = info[key] as? Setting.InformationSetting
                        val pct = batteryPercent(key, v?.value, demo && model == "SoundcoreA3968")
                        if (v != null || pct != null) {
                            Row(
                                Modifier.clip(CircleShape).background(paper.copy(alpha = .8f)).clickable {
                                    onOpen("deviceInformation")
                                }.padding(horizontal = 9.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                if (name == "Case") Glyph("case", ink, 16) else Text(name, fontSize = 12.sp)
                                if (pct != null) {
                                    Box(
                                        Modifier.size(
                                            18.dp,
                                            10.dp,
                                        ).border(1.dp, dim, RoundedCornerShape(3.dp)).padding(2.dp),
                                    ) {
                                        Box(
                                            Modifier.fillMaxHeight().fillMaxWidth(
                                                (pct / 100f).coerceIn(0f, 1f),
                                            ).background(Color(0xff16bb95)),
                                        )
                                    }
                                }
                                Text(
                                    pct?.let {
                                        "$it %"
                                    } ?: v?.translatedValue.orEmpty(),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                    }
                }
            }
            if ("dualConnections" in categories) {
                Block(Modifier.padding(horizontal = 15.dp)) {
                    Heading("Multipoint", if (enabled) "${active.size} / 2" else tr("Aus", "Off")) { panel = "peers" }
                    if (enabled && ids.isNotEmpty()) {
                        BoxWithConstraints(Modifier.fillMaxWidth()) {
                            val cell = maxWidth / ordered.size.coerceIn(1, 4)

                            @Composable fun SourceTile(id: String) {
                                val pinned = id == pin
                                val live = id in active && !pinned
                                val pending = id == destination
                                val over = hovering == id && id !in active
                                val color = when {
                                    !waiting && id !in active && failure?.target == id ->
                                        MaterialTheme.colorScheme.error

                                    pinned -> mint

                                    live -> blue

                                    else -> dim
                                }
                                Column(
                                    Modifier.width(cell).semantics {
                                        selected = id in active
                                    }.testTag("source-" + ids.indexOf(id)).onGloballyPositioned {
                                        drag.bounds[id] = it.boundsInRoot()
                                    }
                                        .then(if (live) drag.source(::route) else Modifier).combinedClickable(
                                            onClick = { route(id) },
                                            onLongClickLabel = if (live) {
                                                tr(
                                                    "Fixieren",
                                                    "Pin",
                                                )
                                            } else {
                                                tr("Bearbeiten", "Edit")
                                            },
                                            onLongClick = { if (live) fix(id) else editing = id },
                                            role = Role.Button,
                                        ).padding(vertical = 5.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Box(Modifier.size(52.dp)) {
                                        Box(
                                            Modifier.fillMaxSize().background(
                                                when {
                                                    pinned -> mint.copy(alpha = .14f)

                                                    live -> blue

                                                    over ||

                                                        pending -> tint

                                                    else -> base
                                                },
                                                RoundedCornerShape(17.dp),
                                            ).then(
                                                if (over) {
                                                    Modifier.border(2.dp, blue, RoundedCornerShape(17.dp))
                                                } else {
                                                    Modifier
                                                },
                                            ),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Glyph(
                                                symbol(id),
                                                if (live) MaterialTheme.colorScheme.onPrimary else color,
                                                26,
                                            )
                                            if (pending) {
                                                CircularProgressIndicator(
                                                    Modifier.size(48.dp),
                                                    strokeWidth = 2.dp,
                                                )
                                            }
                                        }
                                        if (pinned ||
                                            live
                                        ) {
                                            Box(
                                                Modifier.align(
                                                    Alignment.TopEnd,
                                                ).offset(
                                                    5.dp,
                                                    (-6).dp,
                                                ).size(
                                                    23.dp,
                                                ).background(
                                                    if (pinned) mint else ink,
                                                    CircleShape,
                                                ).border(2.dp, paper, CircleShape),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Glyph(if (pinned) "pin" else "phones", paper, 14)
                                            }
                                        }
                                    }
                                    Text(
                                        source(id),
                                        fontSize = 12.sp,
                                        color = color,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        fontWeight = FontWeight.Medium,
                                    )
                                }
                            }
                            Row(Modifier.fillMaxWidth()) {
                                if (pin != null && pin in ids) SourceTile(pin)
                                Row(Modifier.weight(1f).horizontalScroll(rememberScrollState())) {
                                    ordered.filterNot { it == pin }.forEach { id -> key(id) { SourceTile(id) } }
                                }
                            }
                        }
                        val target = destination
                        failure?.takeIf { !waiting }?.let { problem ->
                            val error = MaterialTheme.colorScheme.error
                            Row(
                                Modifier.fillMaxWidth().background(
                                    error.copy(alpha = .09f),
                                    RoundedCornerShape(15.dp),
                                ).padding(start = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f).padding(vertical = 9.dp)) {
                                    Text(
                                        source(problem.target) +
                                            tr(" · Wechsel nicht bestätigt", " · Switch unconfirmed"),
                                        color = error,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    val old = problem.previous
                                    val note = when {
                                        problem.target in active -> tr("Inzwischen verbunden", "Now connected")

                                        old != null && old in active -> source(old) +
                                            tr(" ist verbunden", " is connected")

                                        switching == null && active.size == 1 -> tr(
                                            "Nur eine Verbindung aktiv",
                                            "Only one connection active",
                                        )

                                        else -> tr("Verbindungen prüfen", "Check connections")
                                    }
                                    Text(note, fontSize = 12.sp, color = dim)
                                }
                                if (problem.target in ids && problem.target !in active && keep != null) {
                                    PeerAction("reset", tr("Erneut versuchen", "Try again"), true) {
                                        route(problem.target)
                                    }
                                }
                                PeerAction("close", tr("Hinweis schließen", "Dismiss"), true) {
                                    manager.dismissFailure()
                                }
                            }
                        }
                        Row(
                            Modifier.align(Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Glyph("move", dim, 16)
                            Text(
                                when {
                                    restoring && target != null -> tr("Zurück zu ", "Returning to ") + source(target) +
                                        " …"

                                    target != null -> tr("Verbinde mit ", "Connecting to ") + source(target) + " …"

                                    keep == null -> tr("Hauptgerät auswählen", "Select a device to pin")

                                    else -> tr(
                                        "Kopfhörer ziehen oder Ziel antippen",
                                        "Drag the headphones or tap a device",
                                    )
                                },
                                Modifier.clickable {
                                    panel =
                                        "peers"
                                },
                                fontSize = 12.sp,
                                color = dim,
                            )
                        }
                    } else {
                        TextButton(onClick = {
                            panel = "peers"
                        }) {
                            Text(
                                if (enabled) {
                                    tr(
                                        "Audioquellen anzeigen",
                                        "Show audio sources",
                                    )
                                } else {
                                    tr("Zweites Gerät aktivieren", "Connect a second device")
                                },
                            )
                        }
                    }
                }
            }
            if ("soundModes" in categories) ModeCard(manager) { onOpen("soundModes") }
            Column(Modifier.padding(horizontal = 17.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        tr("Schnellprofile", "Quick presets"),
                        Modifier.weight(1f),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    TextButton(onClick = { onOpen("profiles") }) { Text(tr("Bearbeiten", "Edit")) }
                }
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    profiles.forEach { p ->
                        Chip(p.name, if (canActivate(p)) "star" else "edit") {
                            if (canActivate(p)) manager.activateQuickPreset(p.name) else onOpen("profiles")
                        }
                    }
                    if (profiles.isEmpty() && demo && model == "SoundcoreA3968") {
                        listOf(tr("Fokus", "Focus"), "Sport", tr("Abends", "Evening")).forEachIndexed { i, name ->
                            Chip(name, listOf("focus", "run", "moon")[i]) { manager.demoPreset(i) }
                        }
                    }
                    Chip(
                        if (profiles.isEmpty() &&
                            !demo
                        ) {
                            tr("Profil erstellen", "Create preset")
                        } else {
                            ""
                        },
                        "plus",
                    ) { onOpen("profiles") }
                }
            }
            if ("buttonConfiguration" in categories) {
                Block(Modifier.padding(horizontal = 15.dp)) {
                    ActionRow("tap", tr("Tastenbelegung", "Button controls")) {
                        onOpen("buttonConfiguration")
                    }
                }
            }
        }
        path?.let { (start, end) ->
            // Read the animation only in placement, leaving the rest of the dashboard untouched.
            Box(
                Modifier.offset {
                    val f = progress.value
                    val point = start + (end - start) * f - drag.root
                    IntOffset(
                        point.x.roundToInt() - 19.dp.roundToPx(),
                        (point.y - 19.dp.toPx() - 4 * f * (1f - f) * 46.dp.toPx()).roundToInt(),
                    )
                }.size(38.dp).background(ink, CircleShape).border(2.dp, paper, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Glyph("phones", paper)
            }
        }
        if (dragging) {
            Box(
                Modifier.offset {
                    val local = (drag.pointer ?: Offset.Zero) - drag.root
                    IntOffset(local.x.roundToInt() - 25.dp.roundToPx(), local.y.roundToInt() - 35.dp.roundToPx())
                }.size(50.dp).background(blue, CircleShape).border(2.dp, paper, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Glyph("phones", MaterialTheme.colorScheme.onPrimary)
            }
        }
    }

    if (panel.isNotEmpty()) {
        ModalBottomSheet(
            onDismissRequest = { panel = "" },
            containerColor = paper,
            sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (panel == "device") {
                    Text(title, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    ActionRow("edit", tr("Gerätename", "Device name"), title) { editing = "device" }
                    if ("deviceInformation" in
                        categories
                    ) {
                        ActionRow("list", tr("Akku & Gerät", "Battery & device")) { onOpen("deviceInformation") }
                    }
                    if ("miscellaneous" in categories) {
                        ActionRow("power", tr("Energie & Verhalten", "Power & behavior")) {
                            onOpen("miscellaneous")
                        }
                    }

                    TextButton(onClick = disconnect) {
                        Text(if (demo) tr("Demo beenden", "Exit demo") else tr("Trennen", "Disconnect"))
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Multipoint", Modifier.weight(1f), fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        if (enabled && ordered.size > 1) {
                            TextButton(onClick = { arranging = !arranging }) {
                                Text(if (arranging) tr("Fertig", "Done") else tr("Sortieren", "Reorder"))
                            }
                        }
                    }
                    if (!waiting && multi["dualConnections"] is Setting.ToggleSetting) {
                        PilotToggle(tr("Zwei Verbindungen", "Dual connections"), enabled) {
                            manager.setSettingValues(listOf("dualConnections" to it.toValue()))
                        }
                    }
                    if (enabled) {
                        Text(
                            if (active.isEmpty()) {
                                tr(
                                    "Tippe auf Bluetooth, um die erste Quelle zu verbinden.",
                                    "Tap Bluetooth to connect your first source.",
                                )
                            } else if (keep == null) {
                                tr(
                                    "Wähle die Verbindung, die beim Wechsel bleiben soll.",
                                    "Select the device to keep connected.",
                                )
                            } else {
                                tr("Bleibt verbunden: ", "Stays connected: ") + source(keep)
                            },
                            color = dim,
                        )
                        ordered.forEachIndexed { index, id ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                val live = id in active
                                val label = source(id)
                                Glyph(
                                    symbol(id),
                                    if (id == pin) {
                                        mint
                                    } else if (live) {
                                        blue
                                    } else {
                                        dim
                                    },
                                )
                                Column(Modifier.weight(1f).clickable { editing = id }.padding(10.dp)) {
                                    Text(label, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        if (id == pin) {
                                            tr("Hauptgerät", "Pinned")
                                        } else if (live) {
                                            tr("Verbunden", "Connected")
                                        } else {
                                            tr("Gespeichert", "Saved")
                                        },
                                        color = dim,
                                        fontSize = 12.sp,
                                    )
                                }
                                if (arranging) {
                                    PeerAction(
                                        "up",
                                        tr("$label nach oben", "Move $label up"),
                                        index > (if (pin == null) 0 else 1),
                                    ) { move(id, -1) }
                                    PeerAction(
                                        "down",
                                        tr("$label nach unten", "Move $label down"),
                                        id != pin && index < ordered.lastIndex,
                                    ) { move(id, 1) }
                                    return@Row
                                }
                                PeerAction(
                                    "pin",
                                    tr("$label fixieren", "Pin $label"),
                                    live && !waiting && id != pin,
                                    id == pin,
                                ) {
                                    fix(id)
                                }
                                if (live) {
                                    PeerAction(
                                        "unlink",
                                        tr("$label trennen", "Disconnect $label"),
                                        !waiting && active.size == 2 && id != pin,
                                    ) {
                                        manager.setSettingValues(
                                            listOf("dualConnectionsDevices" to active.filterNot { it == id }.toValue()),
                                        )
                                    }
                                } else {
                                    PeerAction(
                                        "bt",
                                        tr("$label verbinden", "Connect $label"),
                                        !waiting && (keep != null || active.isEmpty()),
                                    ) {
                                        if (active.isEmpty()) {
                                            manager.setSettingValues(
                                                listOf("dualConnectionsDevices" to listOf(id).toValue()),
                                            )
                                        } else {
                                            route(id)
                                        }
                                    }
                                }
                                PeerAction("trash", tr("$label entfernen", "Remove $label"), !live && !waiting) {
                                    deleting =
                                        id
                                }
                            }
                        }
                    }
                    FeedbackSettings()
                }
            }
        }
    }
    editing?.let { id ->
        var name by remember(id) { mutableStateOf(if (id == "device") title else source(id)) }
        var icon by remember(id) { mutableStateOf(symbol(id)) }
        AlertDialog(onDismissRequest = { editing = null }, title = { Text(tr("Anzeigename", "Display name")) }, text = {
            Column {
                OutlinedTextField(name, { name = it.take(36) }, singleLine = true)
                if (id != "device") {
                    deviceIcons.chunked(4).forEach { icons ->
                        Row {
                            icons.forEach { item ->
                                IconButton(
                                    onClick = { icon = item },
                                    modifier = Modifier.semantics {
                                        contentDescription =
                                            iconLabels[deviceIcons.indexOf(item)]
                                        selected = icon == item
                                    },
                                ) {
                                    Glyph(item, if (icon == item) blue else dim)
                                }
                            }
                        }
                    }
                }
            }
        }, confirmButton = {
            TextButton(enabled = name.isNotBlank(), onClick = {
                prefs.edit {
                    if (id == "device") {
                        putString("name-$address", name.trim())
                    } else {
                        putString("name-$address-$id", name.trim())
                        putString("icon-$address-$id", icon)
                    }
                }
                revision++
                editing = null
            }) { Text(tr("Speichern", "Save")) }
        }, dismissButton = { TextButton(onClick = { editing = null }) { Text(tr("Abbrechen", "Cancel")) } })
    }
    deleting?.let { id ->
        AlertDialog(
            onDismissRequest = {
                deleting = null
            },
            title = { Text(source(id) + tr(" aus dem Kopfhörer entfernen?", " from your headphones?")) },
            text = {
                Text(
                    tr(
                        "Für die nächste Verbindung musst du das Gerät erneut koppeln.",
                        "You will need to pair this device again to reconnect.",
                    ),
                )
            },
            confirmButton = {
                TextButton(enabled = id in ids && id !in active && !waiting, onClick = {
                    manager.setSettingValues(
                        listOf("dualConnectionsDevices" to MultiSelectWithRemoveCommandInner.Remove(id).toValue()),
                    )
                    deleting = null
                }) { Text(tr("Entfernen", "Remove")) }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text(tr("Abbrechen", "Cancel")) } },
        )
    }
}

@Composable
private fun Chip(name: String, icon: String, action: () -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(17.dp)).background(paper).clickable(onClick = action).padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Glyph(icon, blue, 20)
        if (name.isNotEmpty()) Text(name, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
    }
}

@Composable
internal fun DeviceSettingsManager.group(id: String, categories: List<String>): Map<String, Setting> {
    if (id !in categories) return emptyMap()
    val items by getSettingsInCategoryFlow(id).collectAsState(emptyList())
    return remember(items) { items.toMap() }
}

private fun DeviceSettingsManager.demoPreset(index: Int) {
    setSettingValues(
        listOf(
            "ambientSoundMode" to listOf("NoiseCanceling", "Transparency", "Normal")[index].toValue(),
            "presetEqualizerProfile" to listOf("SoundcoreSignature", "BassBooster", "Classical")[index].toValue(),
        ),
    )
}

@Composable
private fun PeerAction(icon: String, label: String, enabled: Boolean, pinned: Boolean = false, action: () -> Unit) {
    IconButton(
        onClick = action,
        enabled = enabled,
        modifier = Modifier.size(48.dp).semantics {
            contentDescription = label
        },
    ) {
        Glyph(
            icon,
            when {
                pinned -> mint
                enabled -> blue
                else -> dim.copy(alpha = .28f)
            },
            21,
        )
    }
}

@Composable
internal fun FeedbackSettings() {
    val prefs = pilotPreferences()
    var recover by remember { mutableStateOf(prefs.getBoolean("recover", true)) }
    var tones by remember { mutableStateOf(prefs.getBoolean("tones", true)) }
    PilotToggle(tr("Bei Fehler zurückverbinden", "Reconnect on failure"), recover) {
        recover = it
        prefs.edit { putBoolean("recover", it) }
    }
    PilotToggle(tr("Dezenter Fehlerton", "Soft error sound"), tones) {
        tones = it
        prefs.edit { putBoolean("tones", it) }
    }
    Text(
        tr(
            "Der Fehlerton braucht eine aktive Audioausgabe. Der Verbindungston kommt vom Kopfhörer.",
            "Error feedback requires Bluetooth audio. Your headphones provide the connection tone.",
        ),
        fontSize = 12.sp,
        color = dim,
    )
}
