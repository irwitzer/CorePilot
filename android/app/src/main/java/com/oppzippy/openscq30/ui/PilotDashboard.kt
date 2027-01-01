@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.oppzippy.openscq30.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import com.oppzippy.openscq30.lib.bindings.translateDeviceModel
import com.oppzippy.openscq30.lib.wrapper.MultiSelectWithRemoveCommandInner
import com.oppzippy.openscq30.lib.wrapper.Setting
import com.oppzippy.openscq30.lib.wrapper.toValue
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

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
    callsOnly: Boolean,
    carousel: DeviceCarousel?,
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
    LaunchedEffect(demo, pin) {
        if (demo && fixed == null && pin != null) fixed = pin
    }
    // A new connection is observable. Audio focus on a remote peer is not.
    var previousActive by remember(address) { mutableStateOf<Set<String>?>(null) }
    var latestLink by remember(address) { mutableStateOf<String?>(null) }
    LaunchedEffect(active, ids, enabled) {
        if (!enabled || ids.isEmpty() || active.isEmpty()) {
            previousActive = null
            latestLink = null
        } else {
            previousActive?.let { previous ->
                val joined = active.filterNot(previous::contains)
                latestLink = joined.singleOrNull() ?: latestLink?.takeIf { it in active }
            }
            previousActive = active.toSet()
        }
    }
    val keep = pin ?: active.singleOrNull()
    var ask by remember(active, pin) { mutableStateOf<String?>(null) }
    var release by remember(active) { mutableStateOf<String?>(null) }
    var pending by remember { mutableStateOf<String?>(null) }
    var unconfirmed by remember { mutableStateOf(false) }
    LaunchedEffect(active, ids, pending) {
        val id = pending ?: return@LaunchedEffect
        if (id in ids && id !in active) {
            if (fixed == id) {
                fixed = ""
                prefs.edit { putString("pin-$address", "") }
            }
        } else {
            delay(7000)
            unconfirmed = true
        }
        pending = null
    }
    fun disconnect(id: String, confirmed: Boolean = false) {
        if (waiting || pending != null || id !in active || !enabled) return
        if (!demo && !confirmed && active.size <= 1 && prefs.getBoolean("warn-last", true)) {
            release = id
            return
        }
        pending = id
        manager.setSettingValues(listOf("dualConnectionsDevices" to active.filterNot { it == id }.toValue()))
    }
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
    val androidAlias = if (!demo) com.oppzippy.openscq30.ui.deviceselection.androidName(address) else null
    val title =
        remember(revision, androidAlias) { prefs.getString("name-$address", null) ?: androidAlias ?: deviceName }
    fun source(id: String): String {
        val raw = peers?.setting?.localizedOptions?.getOrNull(ids.indexOf(id)).orEmpty()
        val name = sourceLabel(raw, demo)
        return prefs.getString("name-$address-$id", null)
            ?: name.ifBlank { tr("Gerät ", "Device ") + (ids.indexOf(id) + 1) }
    }
    fun symbol(id: String) = sourceIcon(source(id), prefs.getString("icon-$address-$id", null))
    fun connect(id: String, retained: String?) {
        if (flight != null || !enabled || pending != null || id in active || id !in ids) return
        if (active.isEmpty()) {
            manager.setSettingValues(listOf("dualConnectionsDevices" to listOf(id).toValue()))
            return
        }
        if (retained == null) {
            ask = id
            return
        }
        if (retained !in active || (pin != null && retained != pin)) return
        val second = active.firstOrNull { it != retained }
        panel = ""
        flight = id
        manager.switchTo(id, retained, second, prefs.getBoolean("recover", true))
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
    fun route(id: String) = connect(id, keep)
    var pairing by remember { mutableStateOf<Set<String>?>(null) }
    var arranging by remember(panel) { mutableStateOf(false) }
    var hidden by remember(address) { mutableStateOf(prefs.getStringSet("hidden-$address", null).orEmpty().toSet()) }
    val visible = ordered - hidden
    val strip = remember(visible) { PeerDrag() }
    val rows = remember(ordered, panel) { PeerDrag() }
    var sorting by remember(panel, visible) { mutableStateOf(false) }
    androidx.activity.compose.BackHandler(sorting) { sorting = false }
    fun place(id: String, to: String, subset: List<String> = ordered) {
        val natural = orderedPeers(savedOrder, ids, null)
        savedOrder = reorderSubset(natural, subset.filter { it != pin }, id, to) + (savedOrder - ids.toSet())
        prefs.edit { putString("order-$address", savedOrder.joinToString(",")) }
    }
    fun move(id: String, delta: Int) {
        ordered.getOrNull(ordered.indexOf(id) + delta)?.let { place(id, it) }
    }
    LaunchedEffect(ordered, visible) {
        // Partial reports during a handoff must not erase the user's ordering.
        val additions = ordered - savedOrder.toSet()
        if (additions.isNotEmpty()) {
            savedOrder += additions
            prefs.edit { putString("order-$address", savedOrder.joinToString(",")) }
        }
        drag.bounds.keys.retainAll(visible.toSet())
    }
    val failure by manager.lastFailure.collectAsState()
    fun fix(id: String) {
        if (!waiting && id in active) {
            fixed = if (pin == id) "" else id
            prefs.edit { putString("pin-$address", fixed) }
        }
    }
    val restoring = switching?.restoring == true
    val destination = if (restoring) switching?.previous else flight ?: switching?.target
    val hovering by remember(drag) { androidx.compose.runtime.derivedStateOf { drag.over } }
    val dragging by remember(drag) { androidx.compose.runtime.derivedStateOf { drag.pointer != null } }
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

                                callsOnly -> tr(
                                    "●  Telefonie und Steuerung verbunden",
                                    "●  Calls and controls connected",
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
                Box(Modifier.fillMaxWidth().height(153.dp).cycle(carousel), contentAlignment = Alignment.Center) {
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
                    ).testTag("product")
                    val picture = productImage(model)
                    if (picture != null) {
                        Image(painterResource(picture), title, product)
                    } else {
                        Box(product.width(170.dp), contentAlignment = Alignment.Center) {
                            Glyph(
                                if (model.isPilotSpeaker() || "A3116" in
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
                androidx.compose.foundation.layout.FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    val androidBattery = if (model.isPilotSpeaker() && !demo && audioLinked == true) {
                        systemBattery(address)
                    } else {
                        null
                    }
                    listOf(
                        "batteryLevelLeft" to "L",
                        "batteryLevelRight" to "R",
                        "caseBatteryLevel" to "Case",
                        "batteryLevel" to
                            tr("Akku", "Battery"),
                    ).forEach { (key, name) ->
                        val v = info[key] as? Setting.InformationSetting
                        val pct = batteryPercent(key, v?.value, demo && model == "SoundcoreA3968")
                            ?: androidBattery?.takeIf { key == "batteryLevel" }
                        if (pct != null || (v != null && !model.isPilotSpeaker())) {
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
                    DeviceDots(carousel)
                    if (!demo && audioLinked == true) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AudioCodec(address, compact = true, model = model)
                            OutputButton(address)
                        }
                    }
                    if (model.isPilotSpeaker()) {
                        androidx.compose.material3.IconButton(onClick = { onOpen("deviceInformation") }) {
                            Glyph("info")
                        }
                    }
                }
            }
            LaunchedEffect(active, failure) {
                if (failure?.target in active && failure?.keep in active) manager.dismissFailure()
            }
            val multipointCard: @Composable () -> Unit = {
                Block(Modifier.padding(horizontal = 15.dp)) {
                    // Categories arrive before their settings. An empty first emission
                    // must not offer to enable a feature that may already be active.
                    if (multi["dualConnections"] !is Setting.ToggleSetting) {
                        Text("Multipoint", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Text(tr("Status wird gelesen …", "Reading status …"), color = dim)
                        return@Block
                    }
                    val status = when {
                        !enabled -> tr("Aus", "Off")
                        ids.isEmpty() -> tr("Liste unvollständig", "Incomplete list")
                        else -> "${active.size} / 2"
                    }
                    Heading("Multipoint", status) { panel = "peers" }
                    if (enabled && ids.isNotEmpty()) {
                        BoxWithConstraints(Modifier.fillMaxWidth()) {
                            val slots = (maxWidth / 96.dp).toInt().coerceIn(4, 5)
                            val cell = maxWidth / visible.size.coerceIn(1, slots)
                            val moving = visible.filterNot { it == pin }
                            val scroll = peerScroll(address, moving, cell, visible.size > slots)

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
                                        .then(strip.item(id, scroll, true, sorting, moving))
                                        .then(
                                            if (live &&
                                                !sorting
                                            ) {
                                                drag.source { if (!sorting) route(it) }
                                            } else {
                                                Modifier
                                            },
                                        )
                                        .clickable(role = Role.Button) {
                                            if (sorting) {
                                                sorting = false
                                            } else if (id in
                                                active
                                            ) {
                                                disconnect(id)
                                            } else {
                                                route(id)
                                            }
                                        }.then(
                                            strip.handle(id, scroll, sorting, { sorting = true }) { dest ->
                                                when (dest) {
                                                    "edit" -> editing = id
                                                    "trash" -> deleting = id
                                                    else -> place(id, dest, visible)
                                                }
                                                sorting = dest == id
                                            },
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
                                if (pin != null && pin in visible) SourceTile(pin)
                                Row(
                                    Modifier.weight(
                                        1f,
                                    ).testTag("peer-strip").then(strip.edge(scroll, true)).horizontalScroll(scroll),
                                ) {
                                    moving.forEach { id -> key(id) { SourceTile(id) } }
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

                                        problem.recoveryFailed -> tr(
                                            "Rückverbindung fehlgeschlagen",
                                            "Reconnection failed",
                                        )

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
                            if (sorting) {
                                for (tool in listOf("edit", "trash")) {
                                    val hot = strip.held != null && strip.areas[tool]?.contains(strip.finger) == true
                                    val accent = if (tool == "trash") MaterialTheme.colorScheme.error else blue
                                    Box(
                                        Modifier.size(52.dp).onGloballyPositioned {
                                            strip.areas[tool] = it.boundsInRoot()
                                        }.background(
                                            if (hot) accent.copy(alpha = .2f) else Color.Transparent,
                                            CircleShape,
                                        ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Glyph(tool, accent, if (hot) 38 else 27)
                                    }
                                }
                                TextButton(onClick = { sorting = false }) { Text(tr("Fertig", "Done")) }
                            } else {
                                Glyph("move", dim, 16)
                                Text(
                                    when {
                                        restoring && target != null -> tr("Zurück zu ", "Returning to ") +
                                            source(target) +
                                            " …"

                                        target != null -> tr("Verbinde mit ", "Connecting to ") + source(target) + " …"

                                        visible.isEmpty() -> tr("Quellen einblenden", "Show sources")

                                        else -> tr(
                                            "Quelle ziehen oder Ziel antippen",
                                            "Drag a source or tap a device",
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
            val layout = remember(address) { DashboardLayout.read(prefs, address) }
            val cards = manager.cards(categories)
            layout.visible(cards).forEach { card ->
                key(card) {
                    when (card) {
                        CardId.PEERS -> multipointCard()

                        CardId.NOISE -> ModeCard(manager) { onOpen("soundModes") }

                        CardId.BASS -> BassCard(manager, categories)

                        CardId.EXPERIMENT -> BoomControls(manager, categories, demo, audioLinked == true)

                        CardId.TIMER -> PowerOffCard(manager, categories, demo) { onOpen("miscellaneous") }

                        CardId.PRESETS -> QuickProfiles(manager, demo) { onOpen("profiles") }

                        CardId.PROMPT -> PromptCard(manager, categories)

                        CardId.BUTTONS -> Block(Modifier.padding(horizontal = 15.dp)) {
                            ActionRow("tap", card.title) { onOpen("buttonConfiguration") }
                        }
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
        // The dragged source is drawn above the scroll viewport so it stays visible over the tools.
        strip.held?.let { id ->
            Column(
                Modifier.offset {
                    val point = strip.finger - drag.root
                    IntOffset(point.x.roundToInt() - 42.dp.roundToPx(), point.y.roundToInt() - 94.dp.roundToPx())
                }.width(84.dp).background(paper, RoundedCornerShape(18.dp))
                    .border(2.dp, blue, RoundedCornerShape(18.dp)).padding(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Glyph(symbol(id), blue, 32)
                Text(source(id), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
        val sheetScroll = rememberScrollState()
        ModalBottomSheet(
            onDismissRequest = { panel = "" },
            containerColor = paper,
            sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            Column(
                Modifier.fillMaxWidth().then(rows.edge(sheetScroll, false)).verticalScroll(sheetScroll).padding(18.dp),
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
                                Text(if (arranging) tr("Fertig", "Done") else tr("Reihenfolge", "Reorder"))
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
                            if (ids.isEmpty()) {
                                tr("Quellenliste unvollständig", "Incomplete source list")
                            } else if (active.isEmpty()) {
                                tr(
                                    "Tippe auf eine Quelle, um sie zu verbinden.",
                                    "Tap a source to connect.",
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
                            Column(Modifier.fillMaxWidth().then(rows.item(id, sheetScroll, false)).background(paper)) {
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
                                    Column(
                                        Modifier.weight(1f).semantics {
                                            contentDescription = if (live) {
                                                tr("$label trennen", "Disconnect $label")
                                            } else {
                                                tr("$label verbinden", "Connect $label")
                                            }
                                        }.clickable(enabled = !arranging && !waiting && pending == null) {
                                            if (live) disconnect(id) else route(id)
                                        }.then(
                                            if (id == pin) {
                                                Modifier
                                            } else {
                                                rows.handle(id, sheetScroll, false, {}) { place(id, it) }
                                            },
                                        ).padding(6.dp),
                                    ) {
                                        Text(
                                            label,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 2,
                                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                        )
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
                                    }
                                    if (!arranging) {
                                        val ready = !waiting && pending == null
                                        PeerAction(
                                            "pin",
                                            if (id ==
                                                pin
                                            ) {
                                                tr("Fixierung lösen", "Unpin $label")
                                            } else {
                                                tr("$label fixieren", "Pin $label")
                                            },
                                            live && ready,
                                            id == pin,
                                        ) { fix(id) }
                                        PeerAction("edit", tr("$label bearbeiten", "Edit $label"), true) {
                                            editing = id
                                        }
                                        PeerAction(
                                            if (id in hidden) "hidden" else "eye",
                                            if (id in
                                                hidden
                                            ) {
                                                tr("$label einblenden", "Show $label")
                                            } else {
                                                tr("$label ausblenden", "Hide $label")
                                            },
                                            true,
                                        ) {
                                            hidden = if (id in hidden) hidden - id else hidden + id
                                            prefs.edit { putStringSet("hidden-$address", hidden) }
                                        }
                                        PeerAction("trash", tr("$label entfernen", "Remove $label"), !live && ready) {
                                            deleting =
                                                id
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (enabled && !demo && ids.isNotEmpty()) {
                        ActionRow("plus", tr("Neue Quelle koppeln", "Pair a new source"), "${active.size} / 2") {
                            pairing = ids.toSet()
                        }
                    }
                    FeedbackSettings()
                }
            }
        }
    }
    pairing?.let { before ->
        val added = active.firstOrNull { it !in before }
        AlertDialog(
            onDismissRequest = { pairing = null },
            title = { Text(tr("Neue Quelle koppeln", "Pair a new source")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    when {
                        added != null -> Text(source(added) + tr(" ist verbunden.", " is connected."))

                        waiting || active.isEmpty() -> Text(
                            tr("Verbindungsstatus wird geprüft.", "Checking connection status."),
                        )

                        active.size >= 2 -> {
                            Text(
                                tr(
                                    "Beide Plätze belegt. Quelle trennen und danach am Kopfhörer die Kopplung starten.",
                                    "Both slots are full. Disconnect one source, then start pairing on the headphones.",
                                ),
                            )
                            active.filter { it != pin }.forEach { id ->
                                TextButton(enabled = pending == null, onClick = { disconnect(id) }) {
                                    Text(source(id) + tr(" trennen", " · Disconnect"))
                                }
                            }
                        }

                        else -> {
                            Text(
                                tr(
                                    "Ein Platz ist frei. Starte den Kopplungsmodus am Kopfhörer und wähle ihn auf dem neuen Gerät über Bluetooth aus.",
                                    "One slot is free. Start pairing on your headphones, then select them in Bluetooth on the new device.",
                                ),
                            )
                            Text(
                                tr(
                                    "OwlSwitch wartet auf die Bestätigung des Kopfhörers.",
                                    "Waiting for confirmation from the headphones.",
                                ),
                                color = dim,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    arranging = false
                    pairing = null
                }) {
                    Text(tr("Schließen", "Close"))
                }
            },
        )
    }
    ask?.let { targetId ->
        AlertDialog(
            onDismissRequest = { ask = null },
            title = { Text(tr("Welche Verbindung soll bleiben?", "Which connection should stay?")) },
            text = {
                Column {
                    Text(tr("Wechsel zu ", "Switch to ") + source(targetId))
                    Text(
                        tr(
                            "Bleibt dieses Android-Gerät nicht verbunden, kann die Steuerung abbrechen.",
                            "Disconnecting this Android device can interrupt control.",
                        ),
                    )
                    active.forEach { id ->
                        TextButton(onClick = {
                            ask = null
                            connect(targetId, id)
                        }) {
                            Text(
                                source(id) +
                                    if (id == latestLink) tr(" · zuletzt verbunden", " · last connected") else "",
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { ask = null }) { Text(tr("Abbrechen", "Cancel")) } },
        )
    }
    if (release != null || unconfirmed) {
        AlertDialog(
            onDismissRequest = {
                release = null
                unconfirmed = false
            },
            title = {
                Text(
                    if (unconfirmed) {
                        tr("Trennung nicht bestätigt", "Disconnect unconfirmed")
                    } else {
                        tr("Letzte Verbindung trennen?", "Disconnect last source?")
                    },
                )
            },
            text = {
                Text(
                    tr(
                        "Die Kopplung bleibt erhalten. Die Steuerung kann abbrechen.",
                        "Pairing is preserved. You may lose control of the device.",
                    ),
                )
            },
            confirmButton = {
                release?.let { id ->
                    TextButton(onClick = {
                        release = null
                        disconnect(id, true)
                    }) {
                        Text(tr("Trennen", "Disconnect"))
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    release = null
                    unconfirmed = false
                }) {
                    Text(tr("Schließen", "Close"))
                }
            },
        )
    }
    editing?.let { id ->
        DisplayNameDialog(
            address = address,
            peer = id.takeUnless { it == "device" },
            initialName = if (id == "device") title else source(id),
            initialIcon = symbol(id),
            demo = demo,
            dismiss = { editing = null },
            changed = { revision++ },
        )
    }
    deleting?.let { id ->
        AlertDialog(
            onDismissRequest = {
                deleting = null
            },
            title = {
                Text(
                    tr(
                        source(id) + " aus dem Kopfhörer entfernen?",
                        "Remove " + source(id) + " from your headphones?",
                    ),
                )
            },
            text = {
                Text(
                    if (id in active) {
                        tr("Bitte erst die Verbindung trennen.", "Disconnect this source first.")
                    } else {
                        tr(
                            "Für die nächste Verbindung musst du das Gerät erneut koppeln.",
                            "You will need to pair this device again to reconnect.",
                        )
                    },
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
internal fun DeviceSettingsManager.group(id: String, categories: List<String>): Map<String, Setting> {
    if (id !in categories) return emptyMap()
    val items by getSettingsInCategoryFlow(id).collectAsState(emptyList())
    return remember(items) { items.toMap() }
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
    PilotToggle(tr("Bei Fehler zurückverbinden", "Reconnect on failure"), recover) {
        recover = it
        prefs.edit { putBoolean("recover", it) }
    }
    var warn by remember { mutableStateOf(prefs.getBoolean("warn-last", true)) }
    PilotToggle(
        tr("Vor dem Trennen der letzten Verbindung warnen", "Warn before disconnecting the last source"),
        warn,
    ) {
        warn = it
        prefs.edit { putBoolean("warn-last", it) }
    }
}
