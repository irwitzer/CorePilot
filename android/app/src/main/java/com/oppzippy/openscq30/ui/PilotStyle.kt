@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.oppzippy.openscq30.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oppzippy.openscq30.BuildConfig

internal val owlSwitchLabel = "OwlSwitch " + BuildConfig.VERSION_NAME

// The same 24-unit paths are used in the offline interaction prototype.
internal val glyphs = mapOf(
    "bug" to
        "M7 10a5 5 0 0 1 10 0v5a5 5 0 0 1-10 0ZM7 10h10M12 10v10M9 6 6 3M15 6l3-3" +
        "M7 11 3 8M7 14H2M7 17l-4 3M17 11l4-3M17 14h5M17 17l4 3",
    "code" to "M7 7 2 12l5 5M17 7l5 5-5 5M14 4l-4 16",
    "save" to "M12 3v12m-5-5 5 5 5-5M4 16v4h16v-4",
    "eye" to "M2 12Q12 -2 22 12Q12 26 2 12ZM15 12a3 3 0 1 1-6 0 3 3 0 1 1 6 0",
    "hidden" to "M3 3l18 18M2 12Q6 6 8 7M11 5Q17 5 22 12L19 15M3 13Q9 21 16 18",
    "unlinked" to
        "M6 11l-2 2a5 5 0 0 0 7 7l2-2M18 13l2-2a5 5 0 0 0-7-7l-2 2M4 4l3 3M20 20l-3-3",
    "play" to "M8 5v14l11-7z",
    "home" to "M3 10 12 3l9 7v10a1 1 0 0 1-1 1h-5v-7H9v7H4a1 1 0 0 1-1-1Z",
    "sound" to "M3 10v4m4-8v12m5-15v18m5-15v12m4-8v4",
    "gear" to
        "M10 3V1.8h4V4l3 1.6 2-1 2.2 3.6-2 1.6v4.4l2 1.6-2.2 3.6-2-1L14 20v2h-4v-2l-3-1.6-2 1-2.2-3.6 2-1.6V9.8l-2-1.6L5 4.6l2 1L10 4ZM15.5 12a3.5 3.5 0 1 1-7 0 3.5 3.5 0 1 1 7 0",
    "devices" to "M12 17H4a2 2 0 0 1-2-2V5a1 1 0 0 1 1-1h15v3M5 20h6M15 9h7v12h-7z",
    "phone" to "M7 2h10q1 0 1 2v16q0 2-1 2H7q-1 0-1-2V4q0-2 1-2M11 19h2",
    "laptop" to "M4 16V5h16v11M2 17h20l-1 2H3Z",
    "tablet" to "M5 2h14q1 0 1 2v16q0 2-1 2H5q-1 0-1-2V4q0-2 1-2M11 19h2",
    "pc" to "M2 4h20v13H2ZM12 17v4M8 21h8",
    "tv" to "M2 5h20v13H2ZM7 18l-2 3m12-3 2 3",
    "phones" to "M3 13v-2a9 9 0 0 1 18 0v2M3 13h4v8H5a2 2 0 0 1-2-2Zm18 0h-4v8h2a2 2 0 0 0 2-2Z",
    "speaker" to "M5 3h14v18H5zM16 14a4 4 0 1 0-8 0 4 4 0 1 0 8 0M11 7h2",
    "pin" to "M14 3l7 7M15 4l-6 5-4 1 9 9 1-4 5-6M9.5 14.5 3 21",
    "chain" to "M10 13a5 5 0 0 0 7.5.5l3-3a5 5 0 0 0-7-7L12 5M14 11a5 5 0 0 0-7.5-.5l-3 3a5 5 0 0 0 7 7L12 19",
    "output" to "M3 9h4l5-4v14l-5-4H3zM16 8a6 6 0 0 1 0 8M19 5a10 10 0 0 1 0 14",
    "unlink" to "M3 3l18 18M9 6l1-1a6 6 0 0 1 9 8M15 18l-1 1a6 6 0 0 1-9-8",
    "up" to "m6 15 6-6 6 6",
    "down" to "m6 9 6 6 6-6",
    "next" to "m9 6 6 6-6 6",
    "back" to "m15 6-6 6 6 6",
    "close" to "M6 6l12 12M6 18 18 6",
    "plus" to "M4 12h16M12 4v16",
    "check" to "m4 12 5 5L20 6",
    "anc" to "M3 10v4m4-7v10m5-14v18m5-14v10m4-7v4M3 21 21 3",
    "normal" to "M2 12h3l3-6 5 12 3-6h6",
    "clear" to "M3 6q6 6 0 12m4-14q7 8 0 16M21 6q-6 6 0 12m-4-14q-7 8 0 16",
    "wind" to "M2 9h12a3 3 0 1 0-3-3M2 13h17a2.5 2.5 0 1 0-2.5-2.5M4 17h8a2 2 0 1 1-2 2",
    "control" to "M9 3h6v6h6v6h-6v6H9v-6H3V9h6z M11.4 12h1.2",
    "tune" to "M3 6h5m5 0h8M3 12h11m5 0h2M3 18h3m5 0h10M8 4h5v4H8zM14 10h5v4h-5zM6 16h5v4H6z",
    "grip" to "M9 5h1M14 5h1M9 12h1M14 12h1M9 19h1M14 19h1",
    "move" to "M2 12h20M6 8l-4 4 4 4m12-8 4 4-4 4",
    "moon" to "M20 15A9 9 0 0 1 9 3a9 9 0 1 0 11 12",
    "sun" to "M17 12a5 5 0 1 1-10 0 5 5 0 1 1 10 0M12 1v2m0 18v2M1 12h2m18 0h2M4 4l1 1m14 14 1 1M4 20l1-1M19 5l1-1",
    "reset" to "M4 9a9 9 0 1 1 1 9M4 4v5h5",
    "clock" to "M21 12a9 9 0 1 1-18 0 9 9 0 1 1 18 0M12 7v5l3 2",
    "info" to "M21 12a9 9 0 1 1-18 0 9 9 0 1 1 18 0M12 11v5m0-9v.5",
    "edit" to "M4 16 17 3l4 4L8 20l-5 1ZM14 6l4 4",
    "trash" to "M3 6h18M6 6l1 15h10l1-15M9 6V3h6v3m-5 4v7m4-7v7",
    "focus" to "M3 8V3h5m8 0h5v5M3 16v5h5m8 0h5v-5M9 12l2 2 4-4",
    "run" to "m4 14 4-1 3-5 4 4 5 1m-9-3-1 5 6 2 1 4M9 17l-5 4M16 5a2 2 0 1 1-4 0 2 2 0 1 1 4 0",
    "bell" to "M4 18h16l-2-4V9a6 6 0 0 0-12 0v5ZM10 21h4",
    "transfer" to "M7 3v17m-4-4 4 4 4-4M17 21V4m-4 4 4-4 4 4",
    "bt" to "m6 6 12 12-6 4V2l6 4L6 18",
    "tap" to "M9 13V5a2 2 0 0 1 4 0v6q8-1 7 5l-2 5H9l-5-7q0-3 5-1ZM6 7a6 6 0 0 1 10-5",
    "music" to "M9 18V5l11-2v13M9 18a3 2.5 0 1 1-6 0 3 2.5 0 1 1 6 0m11-2a3 2.5 0 1 1-6 0 3 2.5 0 1 1 6 0",
    "power" to "M12 2v9M6 5a9 9 0 1 0 12 0",
    "case" to "M3 7q0-2 3-2h12q3 0 3 2v8q0 4-5 4H8q-5 0-5-4ZM3 10h18m-10 4h2",
    "list" to "M4 6h16M4 12h16M4 18h16",
    "star" to "m12 2 3 6 7 1-5 5 1 7-6-3-6 3 1-7-5-5 7-1Z",
)
internal val ink: Color @Composable get() = MaterialTheme.colorScheme.onSurface
internal val blue: Color @Composable get() = MaterialTheme.colorScheme.primary
internal val paper: Color @Composable get() = MaterialTheme.colorScheme.surface
internal val base: Color @Composable get() = MaterialTheme.colorScheme.background
internal val tint: Color @Composable get() = MaterialTheme.colorScheme.primaryContainer
internal val dim: Color @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant
internal val mint: Color @Composable get() = MaterialTheme.colorScheme.tertiary

@Composable
internal fun PilotColors(dark: Boolean, accent: Accent, content: @Composable () -> Unit) {
    val palette = if (dark) {
        darkColorScheme(
            primary = Color(accent.night),
            primaryContainer = Color(accent.deep),
            onPrimary = Color(0xff10223d),
            onSurface = Color(0xfff2f6ff),
            onSurfaceVariant = Color(0xffa6bad3),
            surface = Color(0xff1b283c),
            background = Color(0xff101928),
            tertiary = Color(0xff66e8c2),
        )
    } else {
        lightColorScheme(
            primary = Color(accent.day),
            primaryContainer = Color(accent.pale),
            onPrimary = Color.White,
            onSurface = Color(0xff10223d),
            onSurfaceVariant = Color(0xff536682),
            background = Color(0xfff1f5fb),
            surface = Color.White,
            tertiary = Color(0xff008369),
        )
    }
    val colors = if (com.oppzippy.openscq30.features.preferences.prefersDynamicColor()) {
        palette.copy(
            secondaryContainer = MaterialTheme.colorScheme.secondaryContainer,
            onSecondaryContainer = MaterialTheme.colorScheme.onSecondaryContainer,
            secondary = MaterialTheme.colorScheme.secondary,
            onSecondary = MaterialTheme.colorScheme.onSecondary,
        )
    } else {
        palette
    }
    MaterialTheme(colorScheme = colors, content = content)
}

@Composable
internal fun Glyph(id: String, color: Color = ink, size: Int = 22) {
    val path = remember(id) {
        androidx.core.graphics.PathParser.createPathFromPathData(glyphs.getValue(id)).asComposePath()
    }
    Canvas(Modifier.size(size.dp)) {
        scale(this.size.width / 24f, pivot = Offset.Zero) {
            drawPath(path, color, style = Stroke(width = 1.8f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

@Composable
internal fun Block(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(paper).padding(15.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        content = content,
    )
}

@Composable
internal fun Heading(text: String, suffix: String = "", go: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 36.dp).clickable(onClick = go),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 18.sp, color = ink)
        if (suffix.isNotEmpty()) {
            Text(
                suffix,
                Modifier.clip(CircleShape).background(tint).padding(horizontal = 9.dp, vertical = 3.dp),
                color = blue,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Glyph("next", dim, 17)
    }
}

@Composable
internal fun ActionRow(icon: String, title: String, value: String = "", go: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = go).heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.size(36.dp).background(tint, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
            Glyph(icon, blue, 20)
        }
        Text(title, Modifier.weight(1f), fontWeight = FontWeight.SemiBold, color = ink, fontSize = 15.sp)
        if (value.isNotEmpty()) {
            Text(
                value,
                Modifier.weight(.85f),
                textAlign = TextAlign.End,
                color = dim,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Glyph("next", dim, 16)
    }
}

@Composable
internal fun Strip(labels: List<String>, selected: Int, icons: List<String> = emptyList(), onChoose: (Int) -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(base, RoundedCornerShape(16.dp)).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        labels.forEachIndexed { index, label ->
            val active = selected == index
            val color = if (active) MaterialTheme.colorScheme.onPrimary else dim
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(13.dp)).background(if (active) blue else Color.Transparent)
                    .selectable(active, onClick = {
                        onChoose(index)
                    }).heightIn(min = if (icons.isEmpty()) 42.dp else 62.dp).padding(vertical = 5.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
            ) {
                icons.getOrNull(index)?.let { Glyph(it, color, 22) }
                Text(
                    label,
                    color = color,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

internal enum class PilotTab(val icon: String) {
    Home("tune"),
    Sound("sound"),
    Devices("devices"),
    More("list"),
    ;

    val title: String get() = when (this) {
        Home -> tr("Steuerung", "Controls")
        Sound -> tr("Klang", "Sound")
        Devices -> tr("Geräte", "Devices")
        More -> tr("Mehr", "More")
    }
}
internal val startTabs = PilotTab.entries.take(3)
internal fun startTab(value: String?) = startTabs.find { it.name == value } ?: PilotTab.Home

@Composable
internal fun TabBar(current: PilotTab, onSelect: (PilotTab) -> Unit) {
    Row(Modifier.fillMaxWidth().background(paper).padding(vertical = 8.dp)) {
        PilotTab.entries.forEach { tab ->
            val active = tab == current
            val color = if (active) blue else dim
            Column(
                Modifier.weight(1f).selectable(active, role = Role.Tab, onClick = {
                    onSelect(tab)
                }).testTag("tab-" + tab.name),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier.size(54.dp, 31.dp).background(if (active) tint else Color.Transparent, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Glyph(tab.icon, color)
                }
                Text(
                    tab.title,
                    color = color,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
