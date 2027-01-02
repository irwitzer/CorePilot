package com.oppzippy.openscq30.ui

import android.content.SharedPreferences
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

internal enum class Accent(val label: String, val night: Long, val day: Long, val deep: Long, val pale: Long) {
    Petrol("Petrol", 0xff61e2cd, 0xff006c65, 0xff154841, 0xffc7f7ee),
    Violet("Violet", 0xffc9a8ff, 0xff7950d2, 0xff40305f, 0xffece6ff),
    Amber("Amber", 0xffffce83, 0xff865108, 0xff513817, 0xffffebcd),
}

internal enum class Sky(val label: String, val middle: Long, val edge: Long, val light: Long) {
    Ocean("Ocean", 0xff174878, 0xff101928, 0xffd5ecff),
    Fjord("Fjord", 0xff085858, 0xff101f36, 0xffb5f3ee),
    Iris("Iris", 0xff473470, 0xff172546, 0xffded8ff),
    Ember("Ember", 0xff733746, 0xff301e38, 0xffffdbc3),
    Graphite("Graphite", 0xff3c4a59, 0xff11181e, 0xffcedce6),
    ;

    fun gradient(dark: Boolean) = Brush.linearGradient(
        if (dark) {
            listOf(Color(edge), Color(middle), Color(edge))
        } else {
            listOf(Color(0xffecf4ff), Color(light), if (this == Ocean) Color(0xffc6faf0) else Color.White)
        },
    )
}

internal enum class Artwork {
    Halo,
    Wave,
    Aurora,
    Echo,
    Stars,
    Spectrum,
    None,
}

internal inline fun <reified T : Enum<T>> SharedPreferences.option(key: String, default: T) =
    enumValues<T>().find { it.name == getString(key, null) } ?: default

internal fun SharedPreferences.accent() =
    option("accent", if (getBoolean("violet", false)) Accent.Violet else Accent.Petrol)
internal fun SharedPreferences.graphic() =
    option("graphic", if (getBoolean("rings", true)) Artwork.Halo else Artwork.Wave)

@Composable
internal fun Appearance(dark: Boolean, accent: Accent, preview: @Composable () -> Unit, onAccent: (Accent) -> Unit) {
    val prefs = pilotPreferences()
    var sky by remember { mutableStateOf(prefs.option("sky", Sky.Ocean)) }
    var art by remember { mutableStateOf(prefs.graphic()) }
    Box(
        Modifier.fillMaxWidth().height(166.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(18.dp))
            .background(sky.gradient(dark)).artwork(art, dark, sky),
        contentAlignment = androidx.compose.ui.Alignment.Center,
    ) { preview() }
    Picker(
        tr("Akzentfarbe", "Accent"),
        listOf("Petrol", tr("Violett", "Violet"), tr("Bernstein", "Amber")),
        accent.ordinal,
    ) {
        onAccent(Accent.entries[it])
    }
    Picker(tr("Hintergrund", "Background"), Sky.entries.map { it.label }, sky.ordinal) {
        sky = Sky.entries[it]
        prefs.edit().putString("sky", sky.name).apply()
    }
    Picker(
        tr("Grafik", "Artwork"),
        listOf(
            tr("Lichtringe", "Halo"),
            tr("Welle", "Wave"),
            "Aurora",
            "Echo",
            tr("Sterne", "Stars"),
            tr("Spektrum", "Spectrum"),
            tr("Keine", "None"),
        ),
        art.ordinal,
    ) {
        art = Artwork.entries[it]
        prefs.edit().putString("graphic", art.name).apply()
    }
    androidx.compose.material3.TextButton(onClick = {
        sky = Sky.Ember
        art = Artwork.Stars
        prefs.edit().putString("sky", sky.name).putString("graphic", art.name).apply()
        onAccent(Accent.Petrol)
    }) {
        Text(tr("Farben und Grafik zurücksetzen", "Reset colors and artwork"))
    }
}

@Composable
private fun Picker(title: String, labels: List<String>, index: Int, select: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        ActionRow("edit", title, labels[index]) { open = true }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            labels.forEachIndexed { n, name ->
                DropdownMenuItem(text = { Text(if (n == index) "✓  $name" else name) }, onClick = {
                    select(n)
                    open = false
                })
            }
        }
    }
}

// Cache geometry across changes in codec, battery and connection state.
internal fun Modifier.artwork(style: Artwork, dark: Boolean, sky: Sky) = drawWithCache {
    val w = size.width
    val h = size.height
    val stroke = Stroke(1.dp.toPx())
    val pigment = if (dark) Color.White else Color(sky.middle)
    val line = pigment.copy(alpha = if (dark) .20f else .16f)
    val wave = if (style == Artwork.Wave || style == Artwork.Aurora) {
        List(16) {
            val f = it / 16f
            Path().apply {
                moveTo(-80f, h * (.2f + .5f * f))
                if (style == Artwork.Wave) {
                    cubicTo(w * .3f, h * (1.9f - f), w * .62f, h * (f - 1f), w + 80f, h * (.35f + .5f * f))
                } else {
                    cubicTo(w * .17f, -h * f, w * .7f, h * (2f - .8f * f), w + 80f, h * (f - .25f))
                }
            }
        }
    } else {
        emptyList()
    }
    val light = Brush.radialGradient(
        listOf(
            Color.White.copy(alpha = if (dark) .13f else .86f),
            Color.Transparent,
        ),
        center = Offset(w / 2, h / 2),
        radius = (h * 1.12f).coerceAtLeast(1f),
    )
    onDrawBehind {
        if (style != Artwork.None) drawRect(light)
        when (style) {
            Artwork.None -> Unit

            Artwork.Wave, Artwork.Aurora -> wave.forEach { drawPath(it, line, style = stroke) }

            Artwork.Halo -> rotate(-14f) {
                repeat(4) { i ->
                    val x = h * (.81f + .18f * i)
                    val y = h * (.26f + .095f * i)
                    drawOval(
                        pigment.copy(alpha = (if (dark) .32f else .26f) / (1 + i * .42f)),
                        center - Offset(x, y),
                        androidx.compose.ui.geometry.Size(x * 2, y * 2),
                        style = Stroke((1.6f - i * .28f).dp.toPx()),
                    )
                }
            }

            Artwork.Echo -> repeat(12) {
                drawCircle(line, h * (.21f + it * .119f), center = center, style = stroke)
            }

            Artwork.Stars -> repeat(106) { n ->
                val x = w * ((n * 67) % 107) / 107f
                val y = h * (.48f + .18f * sin(n * .42f) + .21f * cos(n * 2.34f))
                drawCircle(line, (1 + n % 3).dp.toPx() * .64f, Offset(x, y))
            }

            Artwork.Spectrum -> repeat(57) {
                val x = (it + .5f) * w / 57f
                val dy = h * (.04f + .3f * kotlin.math.abs(sin(it * .28f) * cos(it * .54f)))
                drawLine(line, Offset(x, center.y - dy), Offset(x, center.y + dy), 2.dp.toPx(), StrokeCap.Round)
            }
        }
    }
}
