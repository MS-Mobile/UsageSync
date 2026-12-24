package com.msmobile.usagesync.widget

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.msmobile.usagesync.MainActivity
import com.msmobile.usagesync.R
import com.msmobile.usagesync.today.TodayUiState
import com.msmobile.usagesync.ui.theme.color

@Composable
internal fun TotalsWidgetContent(state: TodayUiState) {
    val size = LocalSize.current
    val isLarge = size.height >= TotalsWidget.LARGE.height && size.width >= TotalsWidget.LARGE.width
    Column(
        modifier = GlanceModifier.fillMaxSize().appWidgetBackground()
            .background(WidgetColors.background)
            .cornerRadius(28.dp)
            .clickable(actionStartActivity<MainActivity>())
            .padding(horizontal = if (isLarge) 20.dp else 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (isLarge) Large(state) else Total(state.combined, isLarge = false)
    }
}

@Composable
private fun Total(combined: String, isLarge: Boolean) {
    Column {
        Label(string(R.string.widget_today))
        Text(
            text = combined,
            style = TextStyle(
                color = WidgetColors.text,
                fontSize = if (isLarge) 30.sp else 24.sp,
                fontWeight = FontWeight.Bold,
            ),
            maxLines = 1,
        )
    }
}

@Composable
private fun Large(state: TodayUiState) {
    Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = GlanceModifier.defaultWeight()) { Total(state.combined, isLarge = true) }
        Box(
            modifier = GlanceModifier.size(48.dp).cornerRadius(24.dp).background(WidgetColors.button)
                .clickable(actionRunCallback<RefreshAction>()),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                provider = ImageProvider(R.drawable.ic_refresh),
                contentDescription = string(R.string.widget_refresh),
                colorFilter = ColorFilter.tint(WidgetColors.text),
                modifier = GlanceModifier.size(20.dp),
            )
        }
    }
    Spacer(GlanceModifier.height(8.dp))
    Bar(state)
    Spacer(GlanceModifier.height(8.dp))
    val notice = noticeText(state.notice)
    if (notice == null) {
        Row(modifier = GlanceModifier.fillMaxWidth()) {
            state.devices.take(MAX_DEVICES).forEach { Device(it, GlanceModifier.defaultWeight()) }
            val hidden = state.devices.size - MAX_DEVICES
            if (hidden > 0) Label(string(R.string.widget_more, hidden))
        }
    } else {
        Label(string(notice), color = WidgetColors.alert)
    }
}

@Composable
private fun Bar(state: TodayUiState) {
    val context = LocalContext.current
    val density = context.resources.displayMetrics.density
    val width = LocalSize.current.width - 40.dp
    Image(
        provider = ImageProvider(
            ShareBar.draw(context, state, (width.value * density).toInt(), (10 * density).toInt()),
        ),
        contentDescription = state.shared?.let { string(R.string.widget_bar, it) },
        contentScale = ContentScale.FillBounds,
        modifier = GlanceModifier.fillMaxWidth().height(10.dp),
    )
}

@Composable
private fun Device(device: TodayUiState.DeviceRow, modifier: GlanceModifier) {
    Column(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(GlanceModifier.size(9.dp).cornerRadius(3.dp).background(device.accent.color)) {}
            Spacer(GlanceModifier.width(6.dp))
            Label(device.name)
        }
        Text(
            text = device.total ?: string(R.string.home_no_data),
            style = TextStyle(
                color = if (device.isStale) WidgetColors.alert else WidgetColors.text,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
            ),
            maxLines = 1,
        )
        if (LocalSize.current.height >= TotalsWidget.TALL_HEIGHT) {
            Label(device.updatedAt, color = if (device.isStale) WidgetColors.alert else WidgetColors.muted)
        }
    }
}

@Composable
private fun Label(text: String, color: ColorProvider = WidgetColors.muted) =
    Text(text = text, style = TextStyle(color = color, fontSize = 13.sp), maxLines = 1)

@Composable
private fun string(@StringRes id: Int, vararg arguments: Any): String = LocalContext.current.getString(id, *arguments)

/** More would not fit side by side on a phone. */
private const val MAX_DEVICES = 2

@StringRes
private fun noticeText(notice: TodayUiState.Notice): Int? = when (notice) {
    TodayUiState.Notice.NONE -> null
    TodayUiState.Notice.USAGE_ACCESS -> R.string.widget_usage
    TodayUiState.Notice.CONNECT_DRIVE -> R.string.widget_drive
    TodayUiState.Notice.OTHER_DEVICE -> R.string.widget_other
}
