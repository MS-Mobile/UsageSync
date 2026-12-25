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
import com.msmobile.usagesync.today.previewTodayUiState
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.flow.first

class TotalsWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact
    override val previewSizeMode = SizeMode.Responsive(setOf(PREVIEW))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val entryPoint = EntryPointAccessors.fromApplication(context, WidgetEntryPoint::class.java)
        val totals = entryPoint.totalsRepository()
        totals.reload()
        val store = entryPoint.sessionStore()
        val savedOpacity = store.widgetOpacity.first()
        provideContent {
            // Collected here because Glance can reuse a running session without calling provideGlance again.
            val summary by totals.today.collectAsState()
            val opacity by store.widgetOpacity.collectAsState(savedOpacity)
            summary?.let {
                TotalsWidgetContent(
                    state = entryPoint.mapper().map(it, entryPoint.dateTimeProvider().zoneId()),
                    opacity = opacity,
                )
            }
        }
    }

    /** Sample data, because the picker can show this before there is any real usage. */
    override suspend fun providePreview(context: Context, widgetCategory: Int) =
        provideContent { TotalsWidgetContent(previewTodayUiState) }

    companion object {
        /** From this size up there is room for the bar and the apps. */
        val LARGE = DpSize(200.dp, 140.dp)

        /** About the default 4x2 cells. The minimum size, which is the default, would leave out the apps. */
        private val PREVIEW = DpSize(300.dp, 160.dp)
    }
}
