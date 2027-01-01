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
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

/** Draw at the same optical height as product photos, with a transparent surround. */
@Composable
internal fun LocalOutputArtwork(tablet: Boolean) {
    Canvas(Modifier.size(44.dp).testTag(if (tablet) "output-tablet" else "output-phone")) {
        scale(size.minDimension / 100f, pivot = Offset.Zero) {
            rotate(if (tablet) -6f else 8f, pivot = Offset(50f, 50f)) {
                val x = if (tablet) 14f else 26f
                val width = 100f - 2 * x
                val radius = if (tablet) 7f else 9f
                val bezel = if (tablet) 5f else 3.5f
                val shell = Brush.linearGradient(
                    listOf(Color(0xFFE7F2FE), Color(0xFF485C73), Color(0xFFC9DFEC), Color(0xFF425167)),
                    Offset(x, 6f),
                    Offset(x + width, 94f),
                )
                drawRoundRect(Color(0x44020C18), Offset(x + 1f, 9f), Size(width + 2f, 87f), CornerRadius(radius))
                drawRoundRect(shell, Offset(x, 6f), Size(width, 88f), CornerRadius(radius))
                drawRoundRect(
                    Color(0xFF111C2C),
                    Offset(x + 1.5f, 7.5f),
                    Size(width - 3f, 85f),
                    CornerRadius(radius - 1f),
                )
                val screen = Rect(x + bezel, 6f + bezel, 100f - x - bezel, 94f - bezel)
                val mask = Path().apply { addRoundRect(RoundRect(screen, CornerRadius(radius - 3f))) }
                clipPath(mask) {
                    drawRect(
                        Brush.linearGradient(
                            listOf(Color(0xFF132743), Color(0xFF09999E), Color(0xFF92FDE2)),
                            Offset(22f, 12f),
                            Offset(75f, 64f),
                        ),
                        size = Size(100f, 100f),
                    )
                    val wave = Path().apply {
                        moveTo(0f, 71f)
                        cubicTo(60f, 79f, 50f, 16f, 100f, 22f)
                        lineTo(100f, 100f)
                        lineTo(0f, 100f)
                        close()
                    }
                    drawPath(
                        wave,
                        Brush.linearGradient(
                            listOf(Color(0xFF55EDCF), Color(0xFF136792), Color(0xFF171D50)),
                            Offset(37f, 41f),
                            Offset(70f, 74f),
                        ),
                    )
                    drawCircle(Color(0xFF122347), 53f, Offset(90f, 112f))
                    drawCircle(Color(0xFFE6FAFF), 1.1f, Offset(39f, 32f))
                    drawCircle(Color(0xAAE6FAFF), .8f, Offset(58f, 22f))
                    if (!tablet) {
                        drawRoundRect(Color(0xFF061523), Offset(43f, 12f), Size(14f, 4f), CornerRadius(2f))
                        drawRoundRect(Color.White, Offset(41f, 86f), Size(18f, 1.5f), CornerRadius(1f))
                    }
                }
                if (tablet) drawCircle(Color(0xFF5C83A8), 1f, Offset(50f, 9f))
            }
        }
    }
}
