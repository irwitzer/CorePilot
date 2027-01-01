package com.oppzippy.openscq30.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay

internal class PeerDrag {
    val areas = mutableMapOf<String, Rect>()
    var held by mutableStateOf<String?>(null)
    var finger by mutableStateOf(Offset.Zero)
    var start by mutableStateOf(Offset.Zero)
    var scrollStart = 0

    fun handle(id: String, scroll: ScrollState, immediate: Boolean, begin: () -> Unit, drop: (String) -> Unit) =
        Modifier.composed {
            val currentBegin by rememberUpdatedState(begin)
            val currentDrop by rememberUpdatedState(drop)
            val quick by rememberUpdatedState(immediate)
            var layout by remember { mutableStateOf<LayoutCoordinates?>(null) }
            Modifier.onGloballyPositioned { layout = it }.pointerInput(id, scroll) {
                try {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val first = if (quick) {
                            awaitTouchSlopOrCancellation(down.id) { change, _ -> change.consume() }
                        } else {
                            awaitLongPressOrCancellation(down.id)
                        }
                        if (first == null) return@awaitEachGesture
                        val node = layout?.takeIf { it.isAttached } ?: return@awaitEachGesture
                        start = node.localToRoot(first.position)
                        finger = start
                        scrollStart = scroll.value
                        held = id
                        currentBegin()
                        val complete = drag(first.id) { change ->
                            change.consume()
                            if (node.isAttached) finger = node.localToRoot(change.position)
                        }
                        if (complete) currentEvent.changes.filter { it.changedToUp() }.forEach { it.consume() }
                        val target = areas.entries.firstOrNull { finger in it.value }?.key
                        held = null
                        if (complete && target != null) currentDrop(target)
                    }
                } finally {
                    if (held == id) held = null
                }
            }
        }

    fun item(
        id: String,
        scroll: ScrollState,
        horizontal: Boolean,
        shake: Boolean = false,
        order: List<String> = emptyList(),
    ) = Modifier.composed {
        val from = held?.let { order.indexOf(it) } ?: -1
        val to = if (from >= 0) order.indexOfFirst { areas[it]?.contains(finger) == true } else -1
        val index = order.indexOf(id)
        val shift = when {
            from < 0 || to < 0 -> 0f
            index in (from + 1)..to -> -1f
            index in to until from -> 1f
            else -> 0f
        }
        val slide by animateFloatAsState(shift, tween(140), label = "source displacement")
        val angle = if (shake) {
            rememberInfiniteTransition(label = "edit").animateFloat(
                -1.6f,
                1.6f,
                infiniteRepeatable(tween(110), RepeatMode.Reverse),
                label = "tilt",
            ).value
        } else {
            0f
        }
        val moving = held == id
        DisposableEffect(id) { onDispose { areas.remove(id) } }
        Modifier.onGloballyPositioned { areas[id] = it.boundsInRoot() }.zIndex(if (moving) 1f else 0f)
            .graphicsLayer {
                rotationZ = angle
                translationX = slide * size.width
                if (moving && horizontal) {
                    alpha = 0f
                } else if (moving) {
                    val delta = finger - start
                    translationX = delta.x + if (horizontal) scroll.value - scrollStart else 0
                    translationY = delta.y + if (horizontal) 0 else scroll.value - scrollStart
                    alpha = .78f
                }
            }
    }

    fun edge(scroll: ScrollState, horizontal: Boolean) = Modifier.composed {
        var box by remember { mutableStateOf(Rect.Zero) }
        LaunchedEffect(held, scroll) {
            if (held != null) {
                while (true) {
                    val p = if (horizontal) finger.x else finger.y
                    val lo = if (horizontal) box.left else box.top
                    val hi = if (horizontal) box.right else box.bottom
                    if (p in lo..hi && (!horizontal || finger.y in box.top..box.bottom)) {
                        if (p < lo + 64) {
                            scroll.scrollBy(-12f)
                        } else if (p > hi - 64) {
                            scroll.scrollBy(12f)
                        }
                    }
                    delay(16)
                }
            }
        }
        Modifier.onGloballyPositioned { box = it.boundsInRoot() }
    }
}

internal fun reorderSubset(order: List<String>, movable: List<String>, from: String, to: String): List<String> {
    if (from !in movable || to !in movable || from == to) return order
    val sorted = movable.toMutableList()
    sorted.add(movable.indexOf(to), sorted.removeAt(movable.indexOf(from)))
    val iter = sorted.iterator()
    return order.map { if (it in movable) iter.next() else it }
}
