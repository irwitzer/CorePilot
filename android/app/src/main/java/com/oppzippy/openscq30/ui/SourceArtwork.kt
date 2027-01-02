package com.oppzippy.openscq30.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.oppzippy.openscq30.R

/** Source thumbnails share the metallic frame and teal display of LocalOutputArtwork. */
@Composable
internal fun SourceArtwork(icon: String) {
    if (icon == "speaker") {
        ProductArt(R.drawable.generic_speaker, Modifier.size(44.dp), thumbnail = true)
        return
    }
    Canvas(Modifier.size(44.dp).testTag("source-$icon")) {
        scale(size.minDimension / 100f, pivot = Offset.Zero) {
            val metal = Brush.horizontalGradient(
                listOf(Color(0xFF768BA4), Color(0xFFF0F7FF), Color(0xFFA8B9CD), Color(0xFF62788F)),
                4f,
                96f,
            )
            when (icon) {
                "laptop", "pc", "tv" -> computer(icon, metal)
                else -> audioPlayer(metal)
            }
        }
    }
}

private fun DrawScope.display(rect: Rect, radius: Float) {
    val mask = Path().apply { addRoundRect(RoundRect(rect, CornerRadius(radius))) }
    clipPath(mask) {
        drawRect(
            Brush.linearGradient(
                listOf(Color(0xFF11244E), Color(0xFF0AA6AB), Color(0xFF9FFCDD)),
                rect.topLeft,
                rect.bottomRight,
            ),
            size = Size(100f, 100f),
        )
        val wave = Path().apply {
            moveTo(rect.left, rect.bottom - 6f)
            cubicTo(48f, rect.bottom - 8f, 56f, rect.top + 6f, rect.right, rect.top + 8f)
            lineTo(rect.right, rect.bottom)
            lineTo(rect.left, rect.bottom)
            close()
        }
        drawPath(
            wave,
            Brush.linearGradient(
                listOf(Color(0xFF87F3DC), Color(0xFF186B95), Color(0xFF171E50)),
                Offset(45f, rect.top + 9f),
                rect.bottomRight,
            ),
        )
        drawCircle(Color(0x88304485), 40f, Offset(rect.right, rect.bottom + 27f))
    }
}

private fun DrawScope.computer(icon: String, metal: Brush) {
    val laptop = icon == "laptop"
    val x = if (laptop) 10f else 3f
    val bottom = if (laptop) 68f else 73f
    drawOval(Color(0x40081830), Offset(5f, 81f), Size(90f, 8f))
    when (icon) {
        "pc" -> {
            drawRect(metal, Offset(43f, 70f), Size(14f, 14f))
            drawRoundRect(metal, Offset(29f, 82f), Size(42f, 4f), CornerRadius(2f))
        }

        "tv" -> {
            for (x1 in listOf(18f, 82f)) {
                drawLine(metal, Offset(x1, 70f), Offset(if (x1 < 50) 10f else 90f, 83f), 5f, StrokeCap.Round)
            }
        }
    }
    drawRoundRect(metal, Offset(x, 12f), Size(100f - 2 * x, bottom - 12f), CornerRadius(5f))
    drawRoundRect(Color(0xFF0A1422), Offset(x + 1f, 13f), Size(98f - 2 * x, bottom - 15f), CornerRadius(4f))
    display(Rect(x + 4f, 16f, 96f - x, bottom - 6f), 2f)
    if (!laptop) return
    val deck = Path().apply {
        moveTo(10f, 68f)
        lineTo(90f, 68f)
        lineTo(99f, 83f)
        lineTo(1f, 83f)
        close()
    }
    drawPath(deck, metal)
    for (row in 0..2) {
        drawLine(Color(0xFF344359), Offset(16f - row, 70f + 3 * row), Offset(84f + row, 70f + 3 * row), 2f)
    }
    drawRoundRect(Color(0xFF8898AC), Offset(40f, 78f), Size(20f, 4f), CornerRadius(1f))
    drawRoundRect(Color(0xFF53657D), Offset(1f, 83f), Size(98f, 4f), CornerRadius(2f))
}

private fun DrawScope.audioPlayer(metal: Brush) {
    rotate(-7f, Offset(50f, 50f)) {
        drawRoundRect(Color(0x500E1826), Offset(19f, 12f), Size(66f, 86f), CornerRadius(13f))
        drawRoundRect(metal, Offset(17f, 7f), Size(66f, 86f), CornerRadius(13f))
        drawRoundRect(Color(0xFF17283D), Offset(20f, 10f), Size(60f, 80f), CornerRadius(11f))
        display(Rect(24f, 14f, 76f, 58f), 7f)
        listOf(5f, 11f, 16f, 9f, 5f).forEachIndexed { index, half ->
            val x = 34f + 8 * index
            drawLine(Color.White, Offset(x, 36f - half), Offset(x, 36f + half), 4f, StrokeCap.Round)
        }
        drawCircle(metal, 11f, Offset(50f, 74f))
        drawCircle(Color(0xFF243E58), 6f, Offset(50f, 74f))
        drawCircle(Color(0xFF66E8C2), 2f, Offset(30f, 74f))
        drawCircle(Color(0xFF66E8C2), 2f, Offset(70f, 74f))
    }
}
