package com.oppzippy.openscq30.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oppzippy.openscq30.BuildConfig
import com.oppzippy.openscq30.features.soundcoredevice.ConnectionTrace
import com.oppzippy.openscq30.features.soundcoredevice.ConnectionTrace.Event
import com.oppzippy.openscq30.lib.wrapper.Setting
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class Charge(val name: String, val percent: Int?, val label: String)

/** Only presentation data is shared across swipes. Never reuse controls or open
 * another product's Bluetooth socket speculatively. Drop readings on link loss.
 */
internal class ControlsPreview {
    val photos = mutableStateMapOf<Int, ImageBitmap>()
    val titles = mutableMapOf<String, String>()
    val readings = mutableMapOf<String, List<Charge>>()
    private var target: String? = null
    private var trace: ConnectionTrace? = null
    private var drewHeader = false

    fun start(address: String) {
        if (!BuildConfig.DEBUG) return
        target = address
        drewHeader = false
        trace = ConnectionTrace().apply { mark(Event.BROWSE) }
    }

    fun drawn(address: String, controls: Boolean, opening: Boolean) {
        val timing = trace ?: return
        if (target != address) return
        if (!drewHeader) {
            timing.mark(Event.HEADER_DRAWN)
            drewHeader = true
        }
        if (controls) timing.mark(Event.CONTROLS_DRAWN)
        // Do not attribute a later manual retry in basic mode to the original swipe.
        if (!opening) trace = null
    }
}

internal val LocalPreview = staticCompositionLocalOf { ControlsPreview() }

@Composable
internal fun rememberPreview(addresses: List<String>, images: List<Int>): ControlsPreview {
    val resources = LocalResources.current
    val preview = remember(resources) { ControlsPreview() }
    LaunchedEffect(addresses, images) {
        val live = addresses.toSet()
        preview.titles.keys.retainAll(live)
        preview.readings.keys.retainAll(live)
        val visible = images.distinct().take(4)
        preview.photos.keys.retainAll(visible.toSet())
        for (id in visible) {
            if (id in preview.photos) continue
            val bitmap = withContext(Dispatchers.IO) {
                BitmapFactory.decodeResource(resources, id)?.asImageBitmap()
            }
            if (bitmap != null) preview.photos[id] = bitmap
        }
    }
    return preview
}

@Composable
internal fun BatteryRow(address: String, model: String, demo: Boolean, linked: Boolean, info: Map<String, Setting>) {
    val preview = LocalPreview.current
    val speaker = model.isPilotSpeaker()
    val system = if (speaker && !demo && linked) systemBattery(address) else null
    val badges = listOf(
        "batteryLevelLeft" to "L",
        "batteryLevelRight" to "R",
        "caseBatteryLevel" to "Case",
        "batteryLevel" to tr("Akku", "Battery"),
    ).mapNotNull { (key, name) ->
        val v = info[key] as? Setting.InformationSetting
        val pct = batteryPercent(key, v?.value, demo && model == "SoundcoreA3968")
            ?: system?.takeIf { key == "batteryLevel" }
        if (pct == null && (v == null || speaker)) return@mapNotNull null
        Charge(name, pct, pct?.let { "$it %" } ?: v?.translatedValue.orEmpty())
    }
    if (!demo && linked && badges.isNotEmpty()) SideEffect { preview.readings[address] = badges }
    ChargeBadges(if (linked && badges.isEmpty() && info.isEmpty()) preview.readings[address].orEmpty() else badges)
}

@Composable
internal fun ChargeBadges(charges: List<Charge>) {
    if (charges.isEmpty()) return
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        for (charge in charges) {
            Row(
                Modifier.background(paper.copy(alpha = if (paper.luminance() < .5f) .62f else .78f), CircleShape)
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                if (charge.name == "Case") Glyph("case", ink, 16) else Text(charge.name, fontSize = 12.sp)
                charge.percent?.let { percent ->
                    Box(Modifier.size(18.dp, 10.dp).border(1.dp, dim, RoundedCornerShape(3.dp)).padding(2.dp)) {
                        Box(
                            Modifier.fillMaxHeight().fillMaxWidth((percent / 100f).coerceIn(0f, 1f))
                                .background(Color(0xff16bb95)),
                        )
                    }
                }
                Text(charge.label, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}
