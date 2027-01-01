package com.oppzippy.openscq30.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.core.content.edit
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.first

internal fun anchorPosition(ids: List<String>, saved: String?, fraction: Float, width: Int, limit: Int): Int {
    if (saved == "end") return limit
    val index = ids.indexOf(saved)
    if (index < 0) return 0
    return ((index + fraction.coerceIn(0f, 1f)) * width).roundToInt().coerceIn(0, limit)
}

@Composable
internal fun peerScroll(address: String, ids: List<String>, cell: Dp, narrow: Boolean): ScrollState {
    val prefs = pilotPreferences()
    val key = "peer-scroll-$address"
    val width = with(LocalDensity.current) { cell.roundToPx().coerceAtLeast(1) }
    val state = remember(address, width, narrow) { ScrollState(0) }
    if (narrow && ids.isNotEmpty()) {
        LaunchedEffect(state, ids) {
            val max = snapshotFlow { state.maxValue }.first { it in 1 until Int.MAX_VALUE }
            state.scrollTo(
                anchorPosition(ids, prefs.getString(key, null), prefs.getFloat("$key-offset", 0f), width, max),
            )
            var moved = false
            snapshotFlow { state.value to state.isScrollInProgress }.collect { (x, scrolling) ->
                if (scrolling) moved = true
                if (!scrolling && moved && state.maxValue == max) {
                    moved = false
                    prefs.edit {
                        putString(key, if (x == max) "end" else ids.getOrNull(x / width))
                        putFloat("$key-offset", (x % width).toFloat() / width)
                    }
                }
            }
        }
    }
    return state
}
