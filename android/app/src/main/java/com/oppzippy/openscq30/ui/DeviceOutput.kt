package com.oppzippy.openscq30.ui

import android.content.Context
import android.media.AudioManager
import android.media.MediaRouter2
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleStartEffect
import com.oppzippy.openscq30.ui.deviceselection.isOutput
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal fun orderedDevices(addresses: List<String>, order: String?): List<String> {
    val saved = order.orEmpty().split(",").filter { it in addresses }
    return (saved + addresses).distinct()
}

internal class DeviceCarousel(val items: List<String>, current: String, private val select: (String) -> Unit) {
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
    return pointerInput(carousel.items, carousel.index) {
        var distance = 0f
        detectHorizontalDragGestures(
            onDragStart = { distance = 0f },
            onDragEnd = {
                if (kotlin.math.abs(distance) >= 48.dp.toPx()) current.step(if (distance < 0) 1 else -1)
            },
        ) { change, dx ->
            change.consume()
            distance += dx
        }
    }
}

@Composable
internal fun DeviceDots(carousel: DeviceCarousel?) {
    if (carousel == null || !carousel.enabled) return
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
        carousel.items.indices.forEach {
            val active = it == carousel.index
            Box(
                Modifier.size(
                    if (active) 9.dp else 6.dp,
                ).background(mint.copy(alpha = if (active) 1f else .45f), CircleShape),
            )
        }
    }
}

// System routes may be redacted. A Bluetooth alias is never a device identifier.
// Only use an advertised transfer with a verifiable address, otherwise let Android choose.
internal suspend fun requestOutput(context: Context, address: String) {
    val audio = context.getSystemService(AudioManager::class.java) ?: return
    if (audio.mode != AudioManager.MODE_NORMAL || audio.isOutput(address, context)) return
    if (Build.VERSION.SDK_INT >= 35 && runCatching {
            val router = MediaRouter2.getInstance(context)
            val route = router.systemController.transferableRoutes.singleOrNull { it.id.contains(address, true) }
                ?: return@runCatching false
            router.transferTo(route)
            true
        }.getOrDefault(false)
    ) {
        repeat(8) {
            delay(150)
            if (audio.isOutput(address, context)) return
        }
    }
    chooseOutput(context)
}

@Composable
internal fun OutputButton(address: String) {
    val context = LocalContext.current
    val audio = remember(context) { context.getSystemService(AudioManager::class.java) } ?: return
    val scope = rememberCoroutineScope()
    var active by remember(address) { mutableStateOf(false) }
    var busy by remember(address) { mutableStateOf(false) }
    LifecycleStartEffect(address) {
        val job = scope.launch {
            while (true) {
                active = audio.isOutput(address, context)
                delay(2400)
            }
        }
        onStopOrDispose { job.cancel() }
    }
    TextButton(onClick = {
        if (!busy) {
            busy = true
            scope.launch {
                try {
                    if (active) chooseOutput(context) else requestOutput(context, address)
                } finally {
                    busy = false
                }
            }
        }
    }) {
        Text(
            if (active) tr("✓ Ausgabe", "✓ Output") else tr("Ausgabe", "Output"),
            color = if (active) mint else blue,
            fontSize = 13.sp,
        )
    }
}
