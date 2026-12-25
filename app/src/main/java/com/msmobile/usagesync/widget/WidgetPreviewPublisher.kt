package com.msmobile.usagesync.widget

import android.content.Context
import android.os.Build
import androidx.glance.appwidget.GlanceAppWidgetManager
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** Gives the launcher's widget picker a picture of the widget. */
class WidgetPreviewPublisher @Inject constructor(@ApplicationContext private val context: Context) {
    /**
     * Android keeps the preview, but as already resolved text, so publish again to pick up a new version or
     * language. Android ignores calls that come too often, which is fine here. Before Android 15 it takes none.
     */
    suspend fun publish() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) return
        GlanceAppWidgetManager(context).setWidgetPreviews(TotalsWidgetReceiver::class)
    }
}
