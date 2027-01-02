package com.oppzippy.openscq30.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oppzippy.openscq30.ui.deviceselection.AudioEntry
import com.oppzippy.openscq30.ui.deviceselection.BasicDetails
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/** Only the photograph collapses. The shared fraction is independent of battery rows and device type. */
internal class ControlsScroll : NestedScrollConnection {
    var fraction by mutableFloatStateOf(0f)
        private set
    var range = 1f
    val offsets = mutableMapOf<String, Int>()
    var header: HeaderTarget? = null

    fun move(delta: Float): Float {
        val old = fraction
        fraction = (old - delta / range).coerceIn(0f, 1f)
        return (old - fraction) * range
    }

    // Collapse before the cards scroll up. On the way back, only consume the
    // distance the cards could not use after reaching their first item.
    override fun onPreScroll(available: Offset, source: NestedScrollSource) =
        if (available.y < 0f) Offset(0f, move(available.y)) else Offset.Zero

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource) =
        if (available.y > 0f) Offset(0f, move(available.y)) else Offset.Zero
}

internal class HeaderTarget {
    var coordinates: LayoutCoordinates? = null
    var carousel: DeviceCarousel? = null
}

/** Keep pointer input above the replaceable preview and model dashboard. */
@Composable
internal fun Modifier.swipeHost(scroll: ControlsScroll): Modifier {
    var host by remember { mutableStateOf<LayoutCoordinates?>(null) }
    return onGloballyPositioned { host = it }.cycleWithin { down ->
        val header = scroll.header ?: return@cycleWithin null
        if (down != null) {
            val viewport = host?.takeIf { it.isAttached } ?: return@cycleWithin null
            val area = header.coordinates?.takeIf { it.isAttached } ?: return@cycleWithin null
            if (!viewport.localBoundingBoxOf(area).contains(down)) return@cycleWithin null
        }
        header.carousel
    }
}

internal val LocalControlsScroll = staticCompositionLocalOf { ControlsScroll() }

@Composable
private fun ControlsScroll.cards(address: String): ScrollState {
    val target = remember(address) { offsets[address] ?: 0 }
    val state = remember(address) { ScrollState(target) }
    // A device reports its settings asynchronously. The first, still empty list can
    // clamp a restored offset to zero. Never move a list after the user takes over.
    LaunchedEffect(address, state) {
        if (target > 0) {
            withTimeoutOrNull(2500) {
                snapshotFlow { state.isScrollInProgress || state.maxValue in target until Int.MAX_VALUE }.first { it }
                if (!state.isScrollInProgress) state.scrollTo(target)
            }
        }
    }
    DisposableEffect(address, state) {
        onDispose { offsets[address] = state.value }
    }
    return state
}

@Composable
internal fun ControlsLayout(
    address: String,
    title: String,
    status: String,
    picture: Int?,
    carousel: DeviceCarousel?,
    info: () -> Unit,
    linked: Boolean,
    demo: Boolean = false,
    inactive: Boolean = false,
    opening: Boolean = false,
    modelReady: Boolean = false,
    retrying: Boolean = false,
    retryFailed: Boolean = false,
    toggleControls: (() -> Unit)? = null,
    battery: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    val prefs = pilotPreferences()
    val dark = paper.luminance() < .5f
    val sky = prefs.option("sky", Sky.Ocean)
    val preview = LocalPreview.current
    if (modelReady && linked) SideEffect { preview.titles[address] = title }
    val scroll = LocalControlsScroll.current
    val target = remember { HeaderTarget() }
    SideEffect { target.carousel = carousel }
    DisposableEffect(scroll, target) {
        scroll.header = target
        onDispose { if (scroll.header === target) scroll.header = null }
    }
    val cards = if (opening || inactive) remember { ScrollState(0) } else scroll.cards(address)
    val height = 144.dp
    scroll.range = with(LocalDensity.current) { height.toPx() }
    val message = LocalBluetooth.current.message(address)
    val drag = rememberDraggableState { delta ->
        val rest = delta - scroll.move(delta)
        if (rest != 0f) cards.dispatchRawDelta(-rest)
    }
    Column(Modifier.fillMaxSize().nestedScroll(scroll)) {
        Box(
            Modifier.fillMaxWidth().background(sky.gradient(dark))
                .drawWithContent {
                    drawContent()
                    preview.drawn(address, modelReady, opening)
                }
                .testTag("controls-header")
                .onGloballyPositioned { target.coordinates = it }
                .draggable(drag, Orientation.Vertical),
        ) {
            Box(Modifier.matchParentSize().clipToBounds().artwork(prefs.graphic(), dark, sky))
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        title,
                        Modifier.weight(1f).testTag("device-title"),
                        fontSize = 23.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (carousel?.enabled == true) {
                        Box(Modifier.padding(start = 10.dp)) { DeviceDots(carousel) }
                    }
                }
                Text(
                    message ?: status,
                    Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 5.dp).testTag("controls-status"),
                    color = if (message == null && !linked && !demo) dim else linkColor(address),
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Box(
                    Modifier.fillMaxWidth().clipToBounds().layout { measurable, constraints ->
                        val photo = measurable.measure(constraints)
                        val offset = (photo.height * scroll.fraction).roundToInt()
                        layout(photo.width, photo.height - offset) { photo.place(0, -offset) }
                    }.height(height).graphicsLayer {
                        alpha = (1f - scroll.fraction) * if (inactive) .4f else 1f
                    }.padding(vertical = 6.dp).testTag("product"),
                    contentAlignment = Alignment.Center,
                ) {
                    if (picture != null) {
                        val photo = preview.photos[picture]
                        if (photo != null) {
                            Image(photo, title, Modifier.fillMaxSize())
                        } else {
                            ProductArt(picture, Modifier.fillMaxSize(), title)
                        }
                    } else {
                        Glyph("phones", ink, 100)
                    }
                }
                battery()
                Row(
                    Modifier.widthIn(max = 420.dp).fillMaxWidth().padding(bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        IconButton(
                            onClick = info,
                            modifier = Modifier.semantics { contentDescription = tr("Geräteinfo", "Device info") },
                        ) { Glyph("info", ink, 23) }
                    }
                    if (!demo) {
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            if (linked) AudioCodec(address, compact = true) else Text("–", color = dim)
                        }
                        if (toggleControls != null || opening) {
                            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                ControlLink(modelReady, linked, opening, retrying, retryFailed, toggleControls)
                            }
                        }
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            LinkButton(address, linked, dashboard = true, opening = opening || retrying)
                        }
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            OutputButton(address.takeIf { linked })
                        }
                    }
                }
            }
        }
        Column(
            Modifier.weight(1f).fillMaxWidth().testTag("controls-cards").verticalScroll(cards)
                .padding(top = 12.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

@Composable
internal fun LimitedControls(
    entry: AudioEntry,
    carousel: DeviceCarousel,
    live: Boolean,
    retry: (() -> Unit)?,
    opening: Boolean = false,
    released: Boolean = false,
    retrying: Boolean = false,
    retryFailed: Boolean = false,
    back: () -> Unit,
) {
    var details by remember(LocalDeviceTab.current.revision) { mutableStateOf(false) }
    val address = entry.address
    BackHandler(enabled = !details, onBack = back)
    val prefs = pilotPreferences()
    var title by remember(address, entry.alias) {
        mutableStateOf(prefs.getString("name-$address", null) ?: entry.alias)
    }
    var editing by remember(address) { mutableStateOf(false) }
    var boom by remember(address) { mutableStateOf<BoomReading?>(null) }
    val hasMedia = address.uppercase() in LocalProfiles.current.media.orEmpty()
    val level = if (isBoomTwo(entry.name)) {
        boom?.battery
    } else if (live) {
        systemBattery(address)
    } else {
        null
    }
    if (details) {
        ProductInfoSheet(true, entry.artwork(), false, { details = false }, menu = { expand ->
            if (level != null) Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { SingleCharge(level) }
            Text(
                title,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
            ActionRow("edit", tr("Gerätename", "Device name"), title) { editing = true }
            expand()
        }) {
            BasicDetails(entry.copy(alias = title), live, {
                details = false
            }, registered = entry.model != null, embedded = true, known = boom)
        }
    }
    if (editing) {
        DisplayNameDialog(
            address = address,
            peer = null,
            initialName = title,
            initialIcon = "bt",
            demo = false,
            dismiss = { editing = false },
            changed = { title = prefs.getString("name-$address", null) ?: entry.alias },
        )
    }
    ControlsLayout(
        address,
        title,
        status = when {
            opening -> tr("Steuerung wird verbunden …", "Connecting controls …")
            isBoomTwo(entry.name) && live -> tr("Bluetooth verbunden", "Bluetooth connected")
            !live -> tr("Getrennt", "Disconnected")
            released -> tr("Steuerung freigegeben", "Controls released")
            !hasMedia -> tr("Nur für Anrufe verbunden", "Connected for calls only")
            retry != null -> tr("Audio verbunden · Steuerung nicht verfügbar", "Audio connected · Controls unavailable")
            else -> tr("Audio verbunden · Basismodus", "Audio connected · Basic mode")
        },
        picture = entry.artwork(),
        carousel = carousel,
        info = { details = true },
        linked = live,
        inactive = !live && !opening,
        opening = opening,
        toggleControls = retry,
        retrying = retrying,
        retryFailed = retryFailed,
        battery = {
            if (opening) {
                ChargeBadges(LocalPreview.current.readings[address].orEmpty())
            } else if (live) {
                SingleCharge(level)
            }
        },
    ) {
        if (live && !opening && retry != null) {
            val recent = SourceBook(pilotPreferences(), false).recentLinks(address)
            if (recent != null) {
                val stamp = java.text.DateFormat.getDateTimeInstance(
                    java.text.DateFormat.SHORT,
                    java.text.DateFormat.SHORT,
                ).format(java.util.Date(recent.first))
                Block(Modifier.padding(horizontal = 15.dp)) {
                    Text(tr("Quellen zuletzt gesehen", "Last known sources") + " · " + stamp)
                    Text(recent.second.joinToString(" · "), color = mint)
                    Text(
                        tr(
                            "Aktuelle Verbindungen und Steuerung unbekannt.",
                            "Current connections and controller unknown.",
                        ),
                        color = dim,
                    )
                }
            }
        }
        if (live && released && retry != null) {
            Block(Modifier.padding(horizontal = 15.dp)) {
                Button(enabled = !retrying && LocalBluetooth.current.pending == null, onClick = retry) {
                    Text(tr("Steuerung übernehmen", "Take control"))
                }
            }
        } else if (live && !opening && retry != null) {
            Block(Modifier.padding(horizontal = 15.dp)) {
                Text(
                    tr(
                        "Falls ein anderes Gerät die Steuerung nutzt, trenne sie zuerst dort.",
                        "If another device controls this product, disconnect its controls first.",
                    ),
                )
                Button(enabled = !retrying && LocalBluetooth.current.pending == null, onClick = retry) {
                    Text(tr("Steuerung erneut versuchen", "Retry controls"))
                }
            }
        }
        if (isBoomTwo(entry.name)) {
            BoomTwoPanel(address, live) { boom = it }
        } else if (live && !opening && retry == null) {
            Block(Modifier.padding(horizontal = 15.dp)) {
                ActionRow("info", tr("Geräteinfo", "Device info")) { details = true }
            }
        }
    }
}

internal val LocalCardControls = androidx.compose.runtime.compositionLocalOf<@Composable (String) -> Unit> { {} }

@Composable
internal fun ControlLink(
    modelReady: Boolean,
    canRequest: Boolean,
    opening: Boolean,
    retrying: Boolean,
    retryFailed: Boolean,
    toggleControls: (() -> Unit)?,
    enabled: Boolean = true,
) {
    val action = when {
        retryFailed -> tr("Steuerung nicht verfügbar", "Controls unavailable")
        opening || retrying -> tr("Steuerung wird verbunden", "Connecting controls")
        modelReady -> tr("Steuerung freigeben", "Release controls")
        else -> tr("Steuerung übernehmen", "Take control")
    }
    IconButton(
        onClick = { toggleControls?.invoke() },
        enabled =
            enabled && !opening && !retrying && (modelReady || canRequest) &&
                LocalBluetooth.current.pending == null,
        modifier = Modifier.testTag("control-link").semantics {
            contentDescription = action
        },
    ) {
        Box(contentAlignment = Alignment.Center) {
            val tint = when {
                retryFailed -> androidx.compose.material3.MaterialTheme.colorScheme.error
                modelReady -> mint
                else -> ink
            }
            Glyph("control", tint, 23)
            if (opening || retrying) {
                androidx.compose.material3.CircularProgressIndicator(
                    Modifier.size(35.dp).testTag("control-progress"),
                    color = mint,
                    strokeWidth = 2.dp,
                )
            }
        }
    }
}
