package com.oppzippy.openscq30.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds

internal fun pageEnter(direction: Int = 1) =
    slideInHorizontally(tween(190)) { direction * it / 10 } + fadeIn(tween(145))

internal fun pageExit(direction: Int = 1) =
    slideOutHorizontally(tween(145)) { -direction * it / 16 } + fadeOut(tween(115))

@Composable
internal fun PageMotion(tab: PilotTab, page: String?, content: @Composable (PilotTab, String?) -> Unit) {
    val state = rememberSaveableStateHolder()
    AnimatedContent(
        targetState = tab to page,
        modifier = Modifier.fillMaxSize().clipToBounds(),
        transitionSpec = {
            val (oldTab, oldPage) = initialState
            val (newTab, newPage) = targetState
            val direction = when {
                oldTab != newTab -> newTab.ordinal.compareTo(oldTab.ordinal)
                newPage == null || oldPage == "archive" -> -1
                else -> 1
            }
            if (oldPage == null && newPage == null) {
                // Keep the outgoing tab visible as the new surface settles.
                (
                    (slideInHorizontally(tween(165)) { direction * it / 22 } + fadeIn(tween(135))) togetherWith
                        (
                            slideOutHorizontally(tween(145)) {
                                -direction * it / 28
                            } + fadeOut(tween(125, delayMillis = 20))
                            )
                    ).using(null)
            } else {
                (pageEnter(direction) togetherWith pageExit(direction)).using(null)
            }
        },
        label = "OwlSwitch page",
    ) { (screen, detail) ->
        if (detail == "app" || detail == "archive" || (screen == PilotTab.More && detail == null)) {
            state.SaveableStateProvider(screen.name + "/" + detail) { content(screen, detail) }
        } else {
            content(screen, detail)
        }
    }
}

@Composable
internal fun <T : Any> DetailMotion(detail: T?, content: @Composable (T?) -> Unit) {
    AnimatedContent(
        targetState = detail,
        modifier = Modifier.fillMaxSize().clipToBounds(),
        transitionSpec = {
            val direction = if (targetState == null) -1 else 1
            (pageEnter(direction) togetherWith pageExit(direction)).using(null)
        },
        label = "Device detail",
    ) { content(it) }
}
