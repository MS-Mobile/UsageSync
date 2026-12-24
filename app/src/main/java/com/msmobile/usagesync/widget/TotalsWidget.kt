package com.msmobile.usagesync.widget

import android.content.Context
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import dagger.hilt.android.EntryPointAccessors

class TotalsWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val entryPoint = EntryPointAccessors.fromApplication(context, WidgetEntryPoint::class.java)
        val totals = entryPoint.totalsRepository()
        totals.reload()
        provideContent {
            // Collected here because Glance can reuse a running session without calling provideGlance again.
            val summary by totals.today.collectAsState()
            summary?.let { TotalsWidgetContent(entryPoint.mapper().map(it, entryPoint.dateTimeProvider().zoneId())) }
        }
    }

    companion object {
        /** From this size up there is room for the bar and the devices. */
        val LARGE = DpSize(200.dp, 140.dp)

        /** From this height up there is also room for when each device last updated. */
        val TALL_HEIGHT = 160.dp
    }
}
