package com.oppzippy.openscq30.features.soundcoredevice.service

import android.app.Notification
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.text.SpannableString
import android.text.Spanned
import android.text.style.StyleSpan
import android.view.View
import android.widget.RemoteViews
import androidx.core.graphics.PathParser
import com.oppzippy.openscq30.R
import com.oppzippy.openscq30.ui.glyphs
import com.oppzippy.openscq30.ui.tr

internal data class QuickButton(val action: Notification.Action, val glyph: String, val checked: Boolean = false)

internal val slotIds = listOf(R.id.quick_slot_1, R.id.quick_slot_2, R.id.quick_slot_3)
private val icons = listOf(R.id.quick_icon_1, R.id.quick_icon_2, R.id.quick_icon_3)
private val labels = listOf(R.id.quick_text_1, R.id.quick_text_2, R.id.quick_text_3)

private fun icon(name: String, checked: Boolean): Bitmap {
    val bitmap = Bitmap.createBitmap(72, 72, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.scale(3f, 3f)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (checked) Color.rgb(0, 142, 121) else Color.rgb(69, 132, 210)
        strokeWidth = if (checked) 2.7f else 1.8f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        style = Paint.Style.STROKE
    }
    canvas.drawPath(PathParser.createPathFromPathData(glyphs.getValue(name)), paint)
    return bitmap
}

// Android supplies the app header. Avoid adding a second row of standard actions below the custom controls.
internal fun Notification.Builder.controls(context: Context, name: String, buttons: List<QuickButton>): Notification {
    require(buttons.size in 1..3)
    fun layout(expanded: Boolean) = RemoteViews(context.packageName, R.layout.quick_notification).apply {
        setTextViewText(R.id.quick_product, name)
        slotIds.forEachIndexed { index, slot ->
            val button = buttons.getOrNull(index)
            setViewVisibility(slot, if (button == null) View.GONE else View.VISIBLE)
            if (button == null) return@forEachIndexed
            val label = button.action.title.toString()
            val mode = if (button.checked) tr(" · Aktiv", " · Active") else ""
            val short = if (button.glyph == "clear" && !expanded) "Trans." else label
            val text = SpannableString(if (button.checked) "✓ $short" else short)
            if (button.checked) {
                text.setSpan(StyleSpan(Typeface.BOLD), 0, text.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            setTextViewText(labels[index], text)
            setContentDescription(slot, label + mode)
            setImageViewBitmap(icons[index], icon(button.glyph, button.checked))
            setOnClickPendingIntent(slot, button.action.actionIntent)
            if (expanded) {
                val pad = (10 * context.resources.displayMetrics.density).toInt()
                setViewPadding(slot, 0, pad, 0, pad)
            }
        }
    }
    return setStyle(Notification.DecoratedCustomViewStyle())
        .setCustomContentView(layout(false))
        .setCustomBigContentView(layout(true))
        .build()
}
