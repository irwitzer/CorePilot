package com.oppzippy.openscq30.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oppzippy.openscq30.R
import com.oppzippy.openscq30.lib.wrapper.Setting
import kotlinx.coroutines.launch

internal data class CellReading(
    val id: String,
    val percent: Int?,
    val label: String,
    val charging: String?,
    val segments: Int? = null,
)

private val batteries = mapOf(
    "batteryLevelLeft" to "isChargingLeft",
    "batteryLevelRight" to "isChargingRight",
    "batteryLevel" to "isCharging",
    "caseBatteryLevel" to "isChargingCase",
)

internal data class DeviceReadings(val cells: List<CellReading>, val facts: List<Pair<String, String>>)

internal fun deviceReadings(
    settings: List<Pair<String, Setting>>,
    demo: Boolean,
    system: Int? = null,
    model: String? = null,
): DeviceReadings {
    val info = settings.mapNotNull { (key, value) ->
        (value as? Setting.InformationSetting)?.let { key to it }
    }.toMap().toMutableMap()
    val cells = batteries.mapNotNull { (id, status) ->
        val reading = info.remove(id) ?: return@mapNotNull null
        val percent = batteryPercent(id, reading.value, demo)
            ?: system?.takeIf { id == "batteryLevel" && it in 0..100 }
        // The Select 4 Go displays five segments, not a calibrated percentage.
        val step = reading.value.toIntOrNull()
        if (percent == null && model == "SoundcoreA31B1" && id == "batteryLevel" && step != null && step in 0..5) {
            return@mapNotNull CellReading(id, null, "$step / 5", info.remove(status)?.translatedValue, step)
        }
        if (percent == null && reading.translatedValue.trim().toIntOrNull() != null) return@mapNotNull null
        CellReading(
            id,
            percent,
            percent?.let { "$it %" } ?: reading.translatedValue.ifBlank { "–" },
            info.remove(status)?.translatedValue,
        )
    }
    val measured = if (cells.isEmpty() && system != null && system in 0..100) {
        listOf(CellReading("batteryLevel", system, "$system %", info.remove("isCharging")?.translatedValue))
    } else {
        cells
    }
    return DeviceReadings(measured, info.map { (id, value) -> id to value.translatedValue })
}

@Composable
internal fun ChargeSummary(model: String, cells: List<CellReading>, picture: Int? = null) {
    if (cells.isEmpty()) return
    val buds = cells.filter { it.id.endsWith("Left") || it.id.endsWith("Right") }
    val shape = RoundedCornerShape(24.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape).background(
            Brush.verticalGradient(listOf(blue.copy(alpha = .085f), blue.copy(alpha = .015f))),
        ).background(paper.copy(alpha = .48f)).padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        for (group in listOf(buds, cells.filter { it.id == "batteryLevel" })) {
            if (group.isEmpty()) continue
            Row(
                Modifier.fillMaxWidth().padding(vertical = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                group.forEach { cell ->
                    Column(
                        Modifier.weight(1f).testTag(cell.id).semantics(mergeDescendants = true) {},
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        val left = cell.id.endsWith("Left")
                        val single = cell.id == "batteryLevel"
                        val title = when {
                            single -> tr("Akku", "Battery")
                            left -> tr("Links", "Left")
                            else -> tr("Rechts", "Right")
                        }
                        ChargeDial(cell.percent ?: cell.segments?.times(20)) {
                            when {
                                single && picture != null -> ProductArt(picture, Modifier.size(65.dp))

                                single && productImage(model) != null ->
                                    ProductArt(requireNotNull(productImage(model)), Modifier.size(65.dp))

                                single -> Glyph(if (model.isPilotSpeaker()) "speaker" else "phones", blue, 36)

                                model == "SoundcoreA3968" -> SportEarbud(left)

                                else -> Text(
                                    if (left) "L" else "R",
                                    color = blue,
                                    fontSize = 26.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(title, color = dim, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        Text(
                            cell.label,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 22.sp,
                            color = ink,
                            textAlign = TextAlign.Center,
                        )
                        cell.charging?.let { Text(it, color = dim, fontSize = 12.sp, textAlign = TextAlign.Center) }
                    }
                }
            }
        }
        cells.firstOrNull { it.id == "caseBatteryLevel" }?.let { cell ->
            if (cells.size > 1) HorizontalDivider(color = dim.copy(alpha = .16f))
            Row(
                Modifier.fillMaxWidth().padding(vertical = 13.dp).semantics(mergeDescendants = true) {},
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Glyph("case", blue, 22)
                Column(Modifier.weight(1f)) {
                    Text(tr("Ladecase", "Charging case"), color = ink, fontWeight = FontWeight.Medium, fontSize = 15.sp)
                    cell.charging?.let { Text(it, color = dim, fontSize = 12.sp) }
                }
                cell.percent?.let { level ->
                    val color = if (level <= 15) MaterialTheme.colorScheme.error else mint
                    val track = dim.copy(alpha = .24f)
                    Canvas(Modifier.size(46.dp, 8.dp)) {
                        val step = size.width / 5
                        repeat(5) { i ->
                            val x = i * step
                            val width = step * .7f
                            drawRoundRect(
                                track,
                                Offset(x, 0f),
                                Size(width, size.height),
                                androidx.compose.ui.geometry.CornerRadius(2.dp.toPx()),
                            )
                            val fraction = (level / 20f - i).coerceIn(0f, 1f)
                            if (fraction > 0) {
                                drawRoundRect(
                                    color,
                                    Offset(x, 0f),
                                    Size(width * fraction, size.height),
                                    androidx.compose.ui.geometry.CornerRadius(2.dp.toPx()),
                                )
                            }
                        }
                    }
                }
                Text(cell.label, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = ink)
            }
        }
    }
}

@Composable
private fun ChargeDial(percent: Int?, art: @Composable () -> Unit) {
    val color = if (percent != null && percent <= 15) MaterialTheme.colorScheme.error else mint
    val track = dim.copy(alpha = .16f)
    Box(Modifier.size(94.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize().padding(2.dp)) {
            val stroke = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
            drawCircle(track, style = stroke)
            if (percent != null && percent > 0) drawArc(color, -90f, percent * 3.6f, false, style = stroke)
        }
        art()
    }
}

// Only this artwork has two known, disjoint halves. Draw from the shared bitmap without allocating crops.
@Composable
private fun SportEarbud(left: Boolean) {
    val resources = LocalResources.current
    val bitmap by produceState(LocalPreview.current.photos[R.drawable.sport_x20], resources) {
        if (value == null) value = productPhoto(resources, R.drawable.sport_x20)
    }
    Canvas(Modifier.size(56.dp, 63.dp)) {
        val image = bitmap ?: return@Canvas
        val half = image.width / 2
        drawImage(
            image,
            srcOffset = IntOffset(if (left) 0 else half, 0),
            srcSize = IntSize(half, image.height),
            dstSize = IntSize(size.width.toInt(), size.height.toInt()),
        )
    }
}

@Composable
internal fun DeviceFacts(facts: List<Pair<String, String>>) {
    if (facts.isEmpty()) return
    val clipboard = LocalClipboard.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(paper).padding(horizontal = 16.dp)) {
        facts.forEachIndexed { index, (id, value) ->
            if (index > 0) HorizontalDivider(color = dim.copy(alpha = .14f))
            val title = toneName(id)
            val copy = id.contains("serial", true) || id.contains("firmware", true)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.foundation.layout.FlowRow(
                    Modifier.weight(1f).padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(title, color = dim, fontSize = 13.sp, modifier = Modifier.padding(end = 12.dp))
                    Text(value, fontSize = 14.sp, color = ink, fontWeight = FontWeight.Medium)
                }
                if (copy && value.isNotBlank()) {
                    IconButton(onClick = {
                        scope.launch {
                            clipboard.setClipEntry(
                                androidx.compose.ui.platform.ClipEntry(
                                    android.content.ClipData.newPlainText(title, value),
                                ),
                            )
                        }
                    }) {
                        Icon(
                            painterResource(R.drawable.content_copy_24px),
                            stringResource(R.string.copy_x_to_clipboard, title),
                            Modifier.size(32.dp).background(tint, CircleShape).padding(7.dp),
                            tint = blue,
                        )
                    }
                }
            }
        }
    }
}
