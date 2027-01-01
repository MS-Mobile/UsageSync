package com.msmobile.usagesync.widget

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.glance.GlanceModifier
import androidx.glance.LocalSize
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.layout.Box
import androidx.glance.layout.fillMaxSize
import com.msmobile.usagesync.today.TodayUiState
import java.util.Locale

/** The shared widget, drawn by Glance. */
@Composable
internal fun GlanceTotalsWidget(state: TodayUiState, opacity: Int = 100) {
    CompositionLocalProvider(LocalWidgetKit provides GlanceWidgetKit) {
        // A running session outlives a change of language, and would keep the old texts.
        key(Locale.getDefault()) {
            Box(GlanceModifier.fillMaxSize().appWidgetBackground()) {
                TotalsWidgetContent(state, LocalSize.current, opacity)
            }
        }
    }
}
