package com.oppzippy.openscq30.widget

import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver

internal fun hasSettingWidgets(context: android.content.Context): Boolean {
    val receiver = android.content.ComponentName(context, SettingWidgetReceiver::class.java)
    return android.appwidget.AppWidgetManager.getInstance(context)?.getAppWidgetIds(receiver)?.isNotEmpty() == true
}

class SettingWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = SettingWidget()
}
