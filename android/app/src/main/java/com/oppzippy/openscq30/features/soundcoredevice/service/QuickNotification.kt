package com.oppzippy.openscq30.features.soundcoredevice.service

import android.app.Notification
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Build
import android.text.SpannableString
import android.text.Spanned
import android.text.style.StyleSpan
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import androidx.core.graphics.PathParser
import com.oppzippy.openscq30.R
import com.oppzippy.openscq30.ui.glyphs
import com.oppzippy.openscq30.ui.tr
import kotlin.math.roundToInt

internal data class QuickButton(val action: Notification.Action, val glyph: String, val checked: Boolean = false)

internal val slotIds = listOf(R.id.quick_slot_1, R.id.quick_slot_2, R.id.quick_slot_3)
private val icons = listOf(R.id.quick_icon_1, R.id.quick_icon_2, R.id.quick_icon_3)
private val labels = listOf(R.id.quick_text_1, R.id.quick_text_2, R.id.quick_text_3)

// A paired or hidden device must never be reported as a visible connected source.
internal fun multipointStatus(slots: List<String>, active: List<String>, names: Map<String, String>): String =
    slots.filter { it in active }.mapNotNull { names[it]?.takeIf(String::isNotBlank) }
        .joinToString(" + ").ifEmpty { "Multipoint" }

private fun icon(context: Context, button: QuickButton, size: Int): Bitmap {
    // Both states reserve the same space on both sides of the 24 x 24 glyph.
    // The check is drawn in the right gutter, never in the label or the layout.
    val bitmap = Bitmap.createBitmap(context.resources.displayMetrics, size * 2, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.scale(size / 24f, size / 24f)
    canvas.translate(12f, 0f)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = context.getColor(if (button.checked) R.color.quick_active else R.color.quick_neutral)
        strokeWidth = if (button.checked) 2.1f else 1.6f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        style = Paint.Style.STROKE
    }
    canvas.drawPath(PathParser.createPathFromPathData(glyphs.getValue(button.glyph)), paint)
    if (button.checked) {
        paint.strokeWidth = 2.6f
        val check = android.graphics.Path().apply {
            moveTo(24.5f, 18.5f)
            lineTo(27.5f, 21.5f)
            lineTo(34f, 14f)
        }
        canvas.drawPath(check, paint)
    }
    return bitmap
}

// Android supplies the app header. Avoid adding a second row of standard actions below the custom controls.
internal fun Notification.Builder.controls(
    context: Context,
    name: String,
    category: String,
    buttons: List<QuickButton>,
): Notification {
    require(buttons.size in 1..3)
    val metrics = context.resources.displayMetrics
    fun dp(value: Int) = (value * metrics.density).roundToInt()
    fun sp(value: Int) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, value.toFloat(), metrics)
    fun lineHeight(size: Float) = Paint().apply { textSize = size }.fontMetricsInt.let { it.descent - it.ascent }
    fun layout(expanded: Boolean) = RemoteViews(context.packageName, R.layout.quick_notification).apply {
        // Keep both text lines and the icon within the compact 48 dp budget. The
        // individual expanded view can follow the full system font scale.
        val titleSize = if (expanded) sp(15) else sp(13).coerceAtMost(dp(13).toFloat())
        val labelSize = if (expanded) sp(13) else sp(11).coerceAtMost(dp(11).toFloat())
        val gap = dp(if (expanded) 9 else 2)
        val below = if (expanded) dp(2) else 0
        val available = dp(48) - lineHeight(titleSize) - lineHeight(labelSize) - gap
        val size = if (expanded) dp(26) else available.coerceIn(dp(16), dp(20))
        // POCO X7 Pro reserves more room for the app icon than the expand control.
        // Shift the whole contents by 6 dp without offsetting individual touch targets.
        if (Build.MODEL == "2412DPC0AG") setViewPadding(R.id.quick_root, 0, 0, dp(12), 0)
        setTextViewText(R.id.quick_product, name)
        setTextViewText(R.id.quick_category, " • $category")
        setTextViewTextSize(R.id.quick_product, TypedValue.COMPLEX_UNIT_PX, titleSize)
        setTextViewTextSize(R.id.quick_category, TypedValue.COMPLEX_UNIT_PX, titleSize)
        slotIds.forEachIndexed { index, slot ->
            val button = buttons.getOrNull(index)
            setViewVisibility(slot, if (button == null) View.GONE else View.VISIBLE)
            if (button == null) return@forEachIndexed
            val label = button.action.title.toString()
            val mode = if (button.checked) tr(" · Aktiv", " · Active") else ""
            val short = if (button.glyph == "clear" && !expanded) "Trans." else label
            val text = SpannableString(short)
            if (button.checked) {
                text.setSpan(StyleSpan(Typeface.BOLD), 0, text.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            setTextViewText(labels[index], text)
            setTextViewTextSize(labels[index], TypedValue.COMPLEX_UNIT_PX, labelSize)
            setContentDescription(slot, label + mode)
            setImageViewBitmap(icons[index], icon(context, button, size))
            setViewPadding(icons[index], 0, gap, 0, below)
            if (expanded) setViewPadding(slot, dp(1), 0, dp(1), dp(8))
            setOnClickPendingIntent(slot, button.action.actionIntent)
        }
    }
    return setStyle(Notification.DecoratedCustomViewStyle())
        .setCustomContentView(layout(false))
        .setCustomBigContentView(layout(true))
        .build()
}
