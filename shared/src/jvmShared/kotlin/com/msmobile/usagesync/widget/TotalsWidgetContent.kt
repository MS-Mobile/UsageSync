package com.msmobile.usagesync.widget

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.msmobile.usagesync.resources.Res
import com.msmobile.usagesync.resources.status_full
import com.msmobile.usagesync.resources.status_update
import com.msmobile.usagesync.resources.widget_drive
import com.msmobile.usagesync.resources.widget_first_sync
import com.msmobile.usagesync.resources.widget_other
import com.msmobile.usagesync.resources.widget_other_apps
import com.msmobile.usagesync.resources.widget_today
import com.msmobile.usagesync.resources.widget_today_silent
import com.msmobile.usagesync.resources.widget_usage
import com.msmobile.usagesync.today.TodayUiState
import com.msmobile.usagesync.ui.theme.UsageSyncTheme
import com.msmobile.usagesync.ui.theme.appColor
import org.jetbrains.compose.resources.StringResource

/** From this size up there is room for the bar and the apps. */
val LARGE_WIDGET = DpSize(200.dp, 140.dp)

@Composable
fun TotalsWidgetContent(state: TodayUiState, size: DpSize, opacity: Int = 100) {
    val isLarge = size.height >= LARGE_WIDGET.height && size.width >= LARGE_WIDGET.width
    WidgetColumn(
        modifier = WidgetModifier().fillMaxSize()
            .cornerRadius(28.dp)
            .background(WidgetColors.background(opacity))
            // A notice is something to fix, and Home is where the fix is.
            .opens(if (state.notice == TodayUiState.Notice.NONE) WidgetTarget.APPS else WidgetTarget.HOME)
            .padding(horizontal = if (isLarge) 20.dp else 16.dp, vertical = 12.dp),
        isCentered = true,
    ) {
        if (isLarge) Large(state, barWidth = size.width - 40.dp) else Total(state, isLarge = false)
    }
}

@Composable
private fun Total(state: TodayUiState, isLarge: Boolean) {
    val silent = state.devices.firstOrNull { state.notice == TodayUiState.Notice.SILENT_DEVICE && it.silence != null }
    WidgetColumn {
        if (isLarge && silent != null) {
            Label(widgetString(Res.string.widget_today_silent, silent.name))
        } else {
            Label(widgetString(Res.string.widget_today))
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
private fun Large(state: TodayUiState, barWidth: Dp) {
    Total(state, isLarge = true)
    WidgetBox(WidgetModifier().height(8.dp))
    if (state.topApps.isNotEmpty()) {
        // The legend below says the same in words.
        WidgetDrawing(DpSize(barWidth, 10.dp), WidgetModifier().fillMaxWidth().height(10.dp)) { shareBar(state.topApps) }
    }
    WidgetBox(WidgetModifier().height(8.dp))
    val notice = noticeText(state.notice)
    if (notice == null) {
        Legend(state.topApps)
    } else {
        Label(widgetString(notice), color = WidgetColors.alert)
    }
}

/** How the time splits between apps. */
private fun DrawScope.shareBar(apps: List<TodayUiState.AppShare>) {
    val outline = Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(size.height / 2))) }
    val gap = size.height / 5
    clipPath(outline) {
        var x = 0f
        apps.forEachIndexed { index, app ->
            val end = x + app.share * size.width
            val right = if (index == apps.lastIndex) size.width else maxOf(end - gap, x + 1)
            drawRect(appColor(app.rank), Offset(x, 0f), Size(right - x, size.height))
            x = end
        }
    }
}

@Composable
private fun Legend(apps: List<TodayUiState.AppShare>) {
    apps.chunked(2).forEach { pair ->
        WidgetRow(WidgetModifier().fillMaxWidth()) {
            LegendItem(pair[0])
            WidgetBox(WidgetModifier().width(14.dp))
            if (pair.size > 1) LegendItem(pair[1]) else WidgetBox(WidgetModifier().shareOfRow())
        }
    }
}

@Composable
private fun LegendItem(app: TodayUiState.AppShare) {
    WidgetRow(WidgetModifier().shareOfRow()) {
        WidgetBox(WidgetModifier().size(9.dp).cornerRadius(3.dp).background(WidgetColor(appColor(app.rank))))
        WidgetBox(WidgetModifier().width(6.dp))
        WidgetBox(WidgetModifier().shareOfRow()) { Label(app.name ?: widgetString(Res.string.widget_other_apps)) }
        WidgetBox(WidgetModifier().width(4.dp))
        Label(app.time, color = WidgetColors.text)
    }
}

@Composable
private fun Label(text: String, color: WidgetColor = WidgetColors.muted) =
    WidgetText(text = text, color = color, fontSize = 13.sp)

/** What replaces the apps. A silent device is named above the total instead, so the apps stay. */
private fun noticeText(notice: TodayUiState.Notice): StringResource? = when (notice) {
    TodayUiState.Notice.NONE, TodayUiState.Notice.SILENT_DEVICE -> null
    TodayUiState.Notice.USAGE_ACCESS -> Res.string.widget_usage
    TodayUiState.Notice.CONNECT_DRIVE -> Res.string.widget_drive
    TodayUiState.Notice.UPDATE_REQUIRED -> Res.string.status_update
    TodayUiState.Notice.DRIVE_FULL -> Res.string.status_full
    TodayUiState.Notice.FIRST_SYNC -> Res.string.widget_first_sync
    TodayUiState.Notice.OTHER_DEVICE -> Res.string.widget_other
}

@Composable
fun TotalsWidgetPreview(config: TotalsWidgetPreviewConfig) {
    UsageSyncTheme {
        Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
            Box(Modifier.padding(16.dp)) {
                Box(Modifier.size(config.size)) { TotalsWidgetContent(config.state, config.size, config.opacity) }
            }
        }
    }
}
