@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.oppzippy.openscq30.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oppzippy.openscq30.features.soundcoredevice.service.ConnectionStatus
import com.oppzippy.openscq30.lib.wrapper.Setting
import com.oppzippy.openscq30.ui.devicesettings.screens.SettingCategoryScreen
import kotlinx.coroutines.launch

// Keep the actions within the visible half sheet, including when display text is enlarged.
internal fun sheetArtHeight(visibleDp: Int, fontScale: Float, speakerActions: Boolean): Int {
    val controls = 286 + (110 * (fontScale - 1f).coerceAtLeast(0f)).toInt()
    val room = visibleDp - controls - if (speakerActions) 120 else 0
    return if (room >= 64) room.coerceAtMost(152) else 0
}

// The Material sheet settles at half the dialog height and at the top of its measured surface.
// Track both directions, including a drag that reverses before a snap point.
internal fun infoExpansion(offset: Float, window: Int, surface: Int): Float {
    val half = window / 2f
    val top = (window - surface).coerceAtLeast(0)
    if (half <= top || !offset.isFinite()) return 0f
    return ((half - offset) / (half - top)).coerceIn(0f, 1f)
}

private data class SheetGeometry(val windowHeight: Int, val sheetHeight: Int)

private fun Float.phase(start: Float, end: Float) = ((this - start) / (end - start)).coerceIn(0f, 1f)

@Composable
internal fun DeviceInfoSheet(
    manager: DeviceSettingsManager,
    connection: ConnectionStatus.Connected,
    information: Map<String, Setting>?,
    demo: Boolean,
    dismiss: () -> Unit,
    menu: @Composable (@Composable () -> Unit) -> Unit,
) {
    ProductInfoSheet(
        information != null,
        productImage(manager.model),
        !demo && manager.model.isPilotSpeaker(),
        dismiss,
        menu,
    ) {
        val settings = remember(information) { information.orEmpty().toList() }
        CompositionLocalProvider(LocalDemoX20 provides (demo && manager.model == "SoundcoreA3968")) {
            SettingCategoryScreen(
                connection.deviceManager,
                manager.model,
                "deviceInformation",
                settings,
                manager::setSettingValues,
            )
        }
    }
}

@Composable
internal fun ProductInfoSheet(
    expandable: Boolean,
    artwork: Int?,
    speakerActions: Boolean,
    dismiss: () -> Unit,
    menu: @Composable (@Composable () -> Unit) -> Unit,
    details: @Composable () -> Unit,
) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = !expandable)
    val scope = rememberCoroutineScope()
    var geometry by remember { mutableStateOf(SheetGeometry(0, 0)) }
    val progress = remember(state, expandable) {
        derivedStateOf {
            if (!expandable || geometry.windowHeight == 0) {
                0f
            } else {
                infoExpansion(state.requireOffset(), geometry.windowHeight, geometry.sheetHeight)
            }
        }
    }
    ModalBottomSheet(
        onDismissRequest = dismiss,
        containerColor = paper,
        sheetState = state,
        modifier = Modifier.onGloballyPositioned {
            geometry = SheetGeometry(it.findRootCoordinates().size.height, it.size.height)
        },
    ) {
        val sheetSize = if (expandable) Modifier.fillMaxHeight(.94f) else Modifier
        val backLabel = tr("Zurück", "Back")
        val title = tr("Akku & Details", "Battery & details")
        var parent by remember { mutableStateOf<LayoutCoordinates?>(null) }
        var anchor by remember { mutableStateOf<Offset?>(null) }
        val showing by remember(progress) { derivedStateOf { progress.value > .01f } }
        val compact by remember(progress) { derivedStateOf { progress.value < .34f } }
        // Measure the menu label relative to the sheet centre. Both the title and
        // the content below it follow the same vertical path, even on a reversed drag.
        val headerTravel = remember(progress) {
            derivedStateOf { 1f - progress.value.phase(.22f, .94f) }
        }
        Box(sheetSize.fillMaxWidth().onGloballyPositioned { parent = it }) {
            if (showing) {
                Column(
                    Modifier.fillMaxWidth().graphicsLayer {
                        val reveal = progress.value.phase(.24f, .88f)
                        alpha = reveal
                        translationY = ((anchor?.y ?: 24.dp.toPx()) - 24.dp.toPx()) * headerTravel.value
                    },
                ) {
                    Box(Modifier.fillMaxWidth().height(48.dp)) {
                        IconButton(
                            onClick = {
                                scope.launch {
                                    if (state.hasPartiallyExpandedState) state.partialExpand() else dismiss()
                                }
                            },
                            modifier = Modifier.semantics {
                                contentDescription = backLabel
                            },
                        ) { Glyph("back") }
                    }
                    Box(Modifier.fillMaxSize().background(base).padding(horizontal = 10.dp, vertical = 10.dp)) {
                        details()
                    }
                }
            }
            if (compact) {
                val config = androidx.compose.ui.platform.LocalConfiguration.current
                val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                val visible = (config.screenHeightDp.dp / 2 - bottom - 48.dp).coerceAtLeast(96.dp)
                val limit = if (expandable) Modifier.heightIn(max = visible) else Modifier
                val height = sheetArtHeight(
                    visible.value.toInt(),
                    config.fontScale,
                    speakerActions,
                )
                Column(
                    limit.fillMaxWidth().graphicsLayer { alpha = 1f - progress.value.phase(0f, .34f) }
                        .verticalScroll(
                            rememberScrollState(),
                        ).padding(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (expandable && height > 0) {
                        artwork?.let { ProductArt(it, Modifier.fillMaxWidth().height(height.dp)) }
                    }
                    menu {
                        Row(
                            Modifier.fillMaxWidth().clickable { scope.launch { state.expand() } }.heightIn(min = 48.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                Modifier.size(36.dp).background(tint, RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Glyph("list", blue, 20)
                            }
                            Text(
                                title,
                                Modifier.weight(1f)
                                    .onGloballyPositioned { child ->
                                        parent?.takeIf { it.isAttached }?.let {
                                            anchor = it.localPositionOf(child, Offset(0f, child.size.height / 2f)) -
                                                Offset(it.size.width / 2f, 0f)
                                        }
                                    }.graphicsLayer { alpha = if (anchor == null || progress.value == 0f) 1f else 0f },
                                fontWeight = FontWeight.SemiBold,
                                color = ink,
                                fontSize = 15.sp,
                            )
                            Glyph("next", dim, 16)
                        }
                    }
                    if (expandable && height > 0) {
                        Text(
                            tr("Für Akku & Details nach oben ziehen", "Swipe up for battery & details"),
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                            color = dim,
                        )
                    }
                }
            }
            if (expandable) {
                // One moving label bridges the action and the expanded header. No navigation
                // transaction or independent time-based animation during a drag.
                val semantics = if (compact) Modifier.clearAndSetSemantics {} else Modifier
                Text(
                    title,
                    Modifier.align(Alignment.TopCenter).then(semantics).padding(horizontal = 48.dp)
                        .graphicsLayer {
                            val from = anchor
                            val remaining = 1f - progress.value.phase(.02f, .76f)
                            val initialScale = 15f / 19f
                            val scale = 1f - (1f - initialScale) * remaining
                            scaleX = scale
                            scaleY = scale
                            translationX = ((from?.x ?: 0f) + size.width * initialScale / 2f) * remaining
                            translationY =
                                ((from?.y ?: 24.dp.toPx()) - 24.dp.toPx()) * headerTravel.value + 24.dp.toPx() -
                                size.height / 2
                            alpha = if (progress.value == 0f || (from == null && compact)) 0f else 1f
                        },
                    color = ink,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
            }
        }
    }
}
