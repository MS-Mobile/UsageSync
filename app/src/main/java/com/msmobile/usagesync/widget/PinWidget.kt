package com.msmobile.usagesync.widget

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidgetManager

/** Asks the launcher to add the widget. Returns false when it does not support that. */
suspend fun requestPinTotalsWidget(context: Context): Boolean =
    GlanceAppWidgetManager(context).requestPinGlanceAppWidget(TotalsWidgetReceiver::class.java)
