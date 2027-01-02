package com.msmobile.usagesync.widget

import android.content.Context
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.flow.first

class TotalsWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val model = EntryPointAccessors.fromApplication(context, WidgetEntryPoint::class.java).model()
        model.reload()
        val first = model.content.first()
        provideContent {
            // Collected here because Glance can reuse a running session without calling provideGlance again.
            val content by model.content.collectAsState(first)
            GlanceTotalsWidget(content.state, content.opacity)
        }
    }
}
