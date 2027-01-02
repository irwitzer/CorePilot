package com.oppzippy.openscq30.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleStartEffect

internal fun isCarouselMember(address: String, media: Set<String>?, controls: Set<String>) =
    address.uppercase() in media.orEmpty() || address in controls

internal fun orderedDevices(addresses: List<String>, order: String?): List<String> {
    val saved = order.orEmpty().split(",").filter { it in addresses }
    return (saved + addresses).distinct()
}

internal class DeviceCarousel(val items: List<String>, val current: String, private val select: (String) -> Unit) {
    val index = items.indexOf(current)
    val enabled = items.size > 1 && index >= 0
    fun step(direction: Int) {
        if (enabled) select(items[(index + direction + items.size) % items.size])
    }
}

@Composable
internal fun Modifier.cycle(carousel: DeviceCarousel?): Modifier {
    if (carousel == null || !carousel.enabled) return this
    val current by rememberUpdatedState(carousel)
    return cycleWithin { current }
}

// The initial down must be inside the header. Check the latest destination again
// on release, since the connection can finish while the finger is moving.
@Composable
internal fun Modifier.cycleWithin(target: (Offset?) -> DeviceCarousel?): Modifier {
    val hitTest by rememberUpdatedState(target)
    return pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val start = hitTest(down.position)?.takeIf { it.enabled } ?: return@awaitEachGesture
            var distance = 0f
            val drag = awaitHorizontalTouchSlopOrCancellation(down.id) { change, over ->
                distance = over
                change.consume()
            } ?: return@awaitEachGesture
            val finished = horizontalDrag(drag.id) { change ->
                distance += change.positionChange().x
                change.consume()
            }
            if (finished && kotlin.math.abs(distance) >= 48.dp.toPx()) {
                hitTest(null)?.takeIf { it.current == start.current }?.step(if (distance < 0) 1 else -1)
            }
        }
    }
}

@Composable
internal fun DeviceDots(carousel: DeviceCarousel?) {
    if (carousel == null || !carousel.enabled) return
    Row(
        Modifier.testTag("device-dots"),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        carousel.items.indices.forEach {
            val active = it == carousel.index
            Box(
                Modifier.size(
                    if (active) 9.dp else 6.dp,
                ).background(blue.copy(alpha = if (active) 1f else .45f), CircleShape),
            )
        }
    }
}

internal val LocalOutput = compositionLocalOf<String?> { null }

@Composable
internal fun rememberOutput(addresses: Set<String>): String? {
    if (addresses.isEmpty()) return null
    val context = LocalContext.current
    var active by remember { mutableStateOf<String?>(null) }
    LifecycleStartEffect(context) {
        val stop = MediaOutputs.observe(context) { active = it.address }
        onStopOrDispose { stop() }
    }
    return addresses.singleOrNull { it.equals(active, true) }
}

private fun String?.matchesOutput(address: String?) = address != null && equals(address, true)

@Composable
internal fun OutputLabel(address: String) {
    if (LocalOutput.current.matchesOutput(address)) {
        OutputButton(address)
    }
}

@Composable
internal fun OutputButton(address: String? = null) {
    val context = LocalContext.current
    val active = LocalOutput.current.matchesOutput(address)
    val label = if (active) {
        tr("Audioausgabe wechseln, aktuell ausgewählt", "Switch output, currently selected")
    } else {
        tr("Audioausgabe wechseln", "Switch audio output")
    }
    IconButton(
        modifier = Modifier.testTag("audio-output").semantics { contentDescription = label },
        onClick = { openOutput(context) },
    ) {
        Box(Modifier.size(38.dp), contentAlignment = Alignment.Center) {
            Glyph("output", if (active) mint else ink, 24)
            if (active) Box(Modifier.align(Alignment.BottomEnd)) { Glyph("check", mint, 13) }
        }
    }
}
