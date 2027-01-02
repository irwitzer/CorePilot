@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.oppzippy.openscq30.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.oppzippy.openscq30.features.soundcoredevice.service.ConnectionStatus
import kotlinx.coroutines.launch

// Keep the actions within the visible half sheet, including when display text is enlarged.
internal fun sheetArtHeight(visibleDp: Int, fontScale: Float, speakerActions: Boolean): Int {
    val controls = 286 + (110 * (fontScale - 1f).coerceAtLeast(0f)).toInt()
    val room = visibleDp - controls - if (speakerActions) 120 else 0
    return if (room >= 64) room.coerceAtMost(152) else 0
}

@Composable
internal fun DeviceInfoSheet(
    manager: DeviceSettingsManager,
    connection: ConnectionStatus.Connected,
    expandable: Boolean,
    demo: Boolean,
    dismiss: () -> Unit,
    menu: @Composable (() -> Unit) -> Unit,
) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = !expandable)
    val scope = rememberCoroutineScope()
    val expanded = expandable && state.targetValue == SheetValue.Expanded
    ModalBottomSheet(onDismissRequest = dismiss, containerColor = paper, sheetState = state) {
        val size = if (expandable) Modifier.fillMaxHeight(.94f) else Modifier
        Box(size.fillMaxWidth()) {
            androidx.compose.animation.Crossfade(
                targetState = expanded,
                animationSpec = androidx.compose.animation.core.tween(150),
                label = "Device information",
            ) { full ->
                if (full) {
                    CompositionLocalProvider(LocalDemoX20 provides (demo && manager.model == "SoundcoreA3968")) {
                        DeviceDetails(manager, connection, "deviceInformation") {
                            scope.launch {
                                if (state.hasPartiallyExpandedState) state.partialExpand() else dismiss()
                            }
                        }
                    }
                } else {
                    val config = androidx.compose.ui.platform.LocalConfiguration.current
                    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                    // Material's drag handle occupies 48 dp before this content.
                    val visible = (config.screenHeightDp.dp / 2 - bottom - 48.dp).coerceAtLeast(96.dp)
                    val limit = if (expandable) Modifier.heightIn(max = visible) else Modifier
                    val height = sheetArtHeight(
                        visible.value.toInt(),
                        config.fontScale,
                        !demo && manager.model.isPilotSpeaker(),
                    )
                    Column(
                        limit.fillMaxWidth().verticalScroll(rememberScrollState())
                            .padding(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (expandable && height > 0) {
                            productImage(manager.model)?.let {
                                ProductArt(it, Modifier.fillMaxWidth().height(height.dp))
                            }
                        }
                        menu { scope.launch { state.expand() } }
                        if (expandable && height > 0) {
                            androidx.compose.material3.Text(
                                tr("Für Akku & Gerät nach oben ziehen", "Swipe up for battery & device"),
                                modifier = Modifier.fillMaxWidth(),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                                color = dim,
                            )
                        }
                    }
                }
            }
        }
    }
}
