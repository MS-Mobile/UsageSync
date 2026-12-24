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
import kotlinx.coroutines.flow.first

class TotalsWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val entryPoint = EntryPointAccessors.fromApplication(context, WidgetEntryPoint::class.java)
        val totals = entryPoint.totalsRepository()
        totals.reload()
        val store = entryPoint.sessionStore()
        val refresher = entryPoint.refresher()
        val savedOpacity = store.widgetOpacity.first()
        provideContent {
            // Collected here because Glance can reuse a running session without calling provideGlance again.
            val summary by totals.today.collectAsState()
            val opacity by store.widgetOpacity.collectAsState(savedOpacity)
            val isRefreshing by refresher.isRefreshing.collectAsState()
            summary?.let {
                TotalsWidgetContent(
                    state = entryPoint.mapper().map(it, entryPoint.dateTimeProvider().zoneId()),
                    opacity = opacity,
                    isRefreshing = isRefreshing,
                )
            }
        }
    }

    companion object {
        /** From this size up there is room for the bar and the apps. */
        val LARGE = DpSize(200.dp, 140.dp)
    }
}
