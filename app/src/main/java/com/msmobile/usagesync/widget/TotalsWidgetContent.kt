package com.msmobile.usagesync.widget

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.unit.ColorProvider
import com.msmobile.usagesync.MainActivity
import com.msmobile.usagesync.R
import com.msmobile.usagesync.today.TodayUiState
import com.msmobile.usagesync.ui.theme.PreviewPhone
import com.msmobile.usagesync.ui.theme.UsageSyncTheme
import com.msmobile.usagesync.ui.theme.appColor
import androidx.compose.ui.platform.LocalContext as ComposeLocalContext

@Composable
internal fun TotalsWidgetContent(state: TodayUiState, opacity: Int = 100) {
    val size = LocalSize.current
    val isLarge = size.height >= TotalsWidget.LARGE.height && size.width >= TotalsWidget.LARGE.width
    // A notice is something to fix, and Home is where the fix is.
    val open = actionStartActivity(MainActivity.intent(LocalContext.current, openApps = state.notice == TodayUiState.Notice.NONE))
    WidgetColumn(
        modifier = WidgetModifier().fillMaxSize().appWidgetBackground()
            .cornerRadius(28.dp)
            .background(WidgetColors.background(opacity))
            .clickable(open)
            .padding(horizontal = if (isLarge) 20.dp else 16.dp, vertical = 12.dp),
        isCentered = true,
    ) {
        if (isLarge) Large(state) else Total(state, isLarge = false)
    }
}

@Composable
private fun Total(state: TodayUiState, isLarge: Boolean) {
    val silent = state.devices.firstOrNull { state.notice == TodayUiState.Notice.SILENT_DEVICE && it.silence != null }
    WidgetColumn {
        if (isLarge && silent != null) {
            Label(string(R.string.widget_today_silent, silent.name))
        } else {
            Label(string(R.string.widget_today))
        }
        WidgetText(
            text = state.combined,
            color = WidgetColors.text,
            fontSize = if (isLarge) 30.sp else 24.sp,
            isBold = true,
        )
    }
}

@Composable
private fun Large(state: TodayUiState) {
    Total(state, isLarge = true)
    WidgetBox(WidgetModifier().height(8.dp))
    if (state.topApps.isNotEmpty()) Bar(state.topApps)
    WidgetBox(WidgetModifier().height(8.dp))
    val notice = noticeText(state.notice)
    if (notice == null) {
        Legend(state.topApps)
    } else {
        Label(string(notice), color = WidgetColors.alert)
    }
}

@Composable
private fun Bar(apps: List<TodayUiState.AppShare>) {
    val density = LocalContext.current.resources.displayMetrics.density
    val width = LocalSize.current.width - 40.dp
    // The legend below says the same in words.
    WidgetImage(
        bitmap = ShareBar.draw(apps, (width.value * density).toInt(), (10 * density).toInt()),
        modifier = WidgetModifier().fillMaxWidth().height(10.dp),
    )
}

@Composable
private fun Legend(apps: List<TodayUiState.AppShare>) {
    apps.chunked(2).forEach { pair ->
        WidgetRow(WidgetModifier().fillMaxWidth()) {
            LegendItem(pair[0], WidgetModifier().defaultWeight())
            WidgetBox(WidgetModifier().width(14.dp))
            if (pair.size > 1) LegendItem(pair[1], WidgetModifier().defaultWeight()) else WidgetBox(WidgetModifier().defaultWeight())
        }
    }
}

@Composable
private fun LegendItem(app: TodayUiState.AppShare, modifier: WidgetModifier) {
    WidgetRow(modifier) {
        WidgetBox(WidgetModifier().size(9.dp).cornerRadius(3.dp).background(ColorProvider(appColor(app.rank))))
        WidgetBox(WidgetModifier().width(6.dp))
        WidgetBox(WidgetModifier().defaultWeight()) { Label(app.name ?: string(R.string.widget_other_apps)) }
        WidgetBox(WidgetModifier().width(4.dp))
        Label(app.time, color = WidgetColors.text)
    }
}

@Composable
private fun Label(text: String, color: ColorProvider = WidgetColors.muted) =
    WidgetText(text = text, color = color, fontSize = 13.sp)

@Composable
private fun string(@StringRes id: Int, vararg arguments: Any): String = LocalContext.current.getString(id, *arguments)

/** What replaces the apps. A silent device is named above the total instead, so the apps stay. */
@StringRes
private fun noticeText(notice: TodayUiState.Notice): Int? = when (notice) {
    TodayUiState.Notice.NONE, TodayUiState.Notice.SILENT_DEVICE -> null
    TodayUiState.Notice.USAGE_ACCESS -> R.string.widget_usage
    TodayUiState.Notice.CONNECT_DRIVE -> R.string.widget_drive
    TodayUiState.Notice.UPDATE_REQUIRED -> R.string.status_update
    TodayUiState.Notice.DRIVE_FULL -> R.string.status_full
    TodayUiState.Notice.FIRST_SYNC -> R.string.widget_first_sync
    TodayUiState.Notice.OTHER_DEVICE -> R.string.widget_other
}

@PreviewPhone
@Composable
internal fun TotalsWidgetPreview(
    @PreviewParameter(TotalsWidgetPreviewConfigProvider::class) config: TotalsWidgetPreviewConfig,
) {
    UsageSyncTheme {
        Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
            // Glance sets these on the home screen.
            CompositionLocalProvider(LocalContext provides ComposeLocalContext.current, LocalSize provides config.size) {
                Box(Modifier.padding(16.dp)) {
                    Box(Modifier.size(config.size)) { TotalsWidgetContent(config.state, config.opacity) }
                }
            }
        }
    }
}
