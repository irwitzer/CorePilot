package com.oppzippy.openscq30.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** Only the current card is composed. A loading placeholder never owns any of its buttons. */
@Composable
internal fun MultipointFrame(page: Any, loading: Boolean, dismiss: () -> Unit, content: @Composable () -> Unit) {
    val close by rememberUpdatedState(dismiss)
    var opened by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Box(Modifier.matchParentSize().pointerInput(Unit) { detectTapGestures { close() } })
        if (loading) {
            var showProgress by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) {
                delay(180)
                showProgress = true
            }
            if (showProgress) CircularProgressIndicator(color = mint)
        } else {
            key(page) {
                val entrance = remember { Animatable(0f) }
                val firstPage = remember { !opened }
                SideEffect { opened = true }
                LaunchedEffect(entrance) {
                    entrance.animateTo(1f, tween(155, easing = LinearOutSlowInEasing))
                }
                Box(
                    Modifier.safeDrawingPadding().padding(horizontal = 28.dp, vertical = 20.dp)
                        .graphicsLayer {
                            alpha = entrance.value
                            val travel = if (firstPage) size.width + 28.dp.toPx() else size.width * .22f
                            translationX = (1f - entrance.value) * travel
                        },
                ) { content() }
            }
        }
    }
}
