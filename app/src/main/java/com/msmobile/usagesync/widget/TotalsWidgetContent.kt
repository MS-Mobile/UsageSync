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
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.CircularProgressIndicator
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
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
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.msmobile.usagesync.MainActivity
import com.msmobile.usagesync.R
import com.msmobile.usagesync.today.TodayUiState
import com.msmobile.usagesync.ui.theme.appColor

@Composable
internal fun TotalsWidgetContent(state: TodayUiState, opacity: Int = 100, isRefreshing: Boolean = false) {
    val size = LocalSize.current
    val isLarge = size.height >= TotalsWidget.LARGE.height && size.width >= TotalsWidget.LARGE.width
    // A notice is something to fix, and Home is where the fix is.
    val open = actionStartActivity(MainActivity.intent(LocalContext.current, openApps = noticeText(state.notice) == null))
    Column(
        modifier = GlanceModifier.fillMaxSize().appWidgetBackground()
            .background(WidgetColors.background(opacity))
            .cornerRadius(28.dp)
            .clickable(open)
            .padding(horizontal = if (isLarge) 20.dp else 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (isLarge) Large(state, opacity, isRefreshing, open) else Total(state, isLarge = false)
    }
}

@Composable
private fun Total(state: TodayUiState, isLarge: Boolean) {
    val stale = state.devices.firstOrNull { it.isStale }
    Column {
        if (isLarge && stale != null) {
            Label(string(R.string.widget_today_stale, stale.name, stale.updatedAt), color = WidgetColors.alert)
        } else {
            Label(string(R.string.widget_today))
        }
        Text(
            text = state.combined,
            style = TextStyle(
                color = WidgetColors.text,
                fontSize = if (isLarge) 30.sp else 24.sp,
                fontWeight = FontWeight.Bold,
            ),
            maxLines = 1,
        )
    }
}

/** Each area takes [open] itself: Xiaomi's launcher otherwise runs the refresh button's action when they are tapped. */
@Composable
private fun Large(state: TodayUiState, opacity: Int, isRefreshing: Boolean, open: Action) {
    Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = GlanceModifier.defaultWeight().clickable(open)) { Total(state, isLarge = true) }
        RefreshButton(opacity, isRefreshing)
    }
    Spacer(GlanceModifier.height(8.dp))
    if (state.topApps.isNotEmpty()) Bar(state.topApps)
    Spacer(GlanceModifier.height(8.dp))
    val notice = noticeText(state.notice)
    if (notice == null) {
        Legend(state.topApps, open)
    } else {
        Label(string(notice), color = WidgetColors.alert)
    }
}

@Composable
private fun RefreshButton(opacity: Int, isRefreshing: Boolean) {
    Box(
        modifier = GlanceModifier.size(48.dp).cornerRadius(24.dp).background(WidgetColors.button(opacity))
            .clickable(actionRunCallback<RefreshAction>()),
        contentAlignment = Alignment.Center,
    ) {
        if (isRefreshing) {
            val syncing = string(R.string.home_syncing)
            CircularProgressIndicator(
                modifier = GlanceModifier.size(24.dp).semantics { contentDescription = syncing },
                color = WidgetColors.text,
            )
        } else {
            Image(
                provider = ImageProvider(R.drawable.ic_refresh),
                contentDescription = string(R.string.widget_refresh),
                colorFilter = ColorFilter.tint(WidgetColors.text),
                modifier = GlanceModifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun Bar(apps: List<TodayUiState.AppShare>) {
    val density = LocalContext.current.resources.displayMetrics.density
    val width = LocalSize.current.width - 40.dp
    Image(
        provider = ImageProvider(ShareBar.draw(apps, (width.value * density).toInt(), (10 * density).toInt())),
        // The legend below says the same in words.
        contentDescription = null,
        contentScale = ContentScale.FillBounds,
        modifier = GlanceModifier.fillMaxWidth().height(10.dp),
    )
}

@Composable
private fun Legend(apps: List<TodayUiState.AppShare>, open: Action) {
    apps.chunked(2).forEach { pair ->
        Row(modifier = GlanceModifier.fillMaxWidth().clickable(open), verticalAlignment = Alignment.CenterVertically) {
            LegendItem(pair[0], GlanceModifier.defaultWeight())
            Spacer(GlanceModifier.width(14.dp))
            if (pair.size > 1) LegendItem(pair[1], GlanceModifier.defaultWeight()) else Spacer(GlanceModifier.defaultWeight())
        }
    }
}

@Composable
private fun LegendItem(app: TodayUiState.AppShare, modifier: GlanceModifier) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(GlanceModifier.size(9.dp).cornerRadius(3.dp).background(appColor(app.rank))) {}
        Spacer(GlanceModifier.width(6.dp))
        Box(GlanceModifier.defaultWeight()) { Label(app.name ?: string(R.string.widget_other_apps)) }
        Spacer(GlanceModifier.width(4.dp))
        Label(app.time, color = WidgetColors.text)
    }
}

@Composable
private fun Label(text: String, color: ColorProvider = WidgetColors.muted) =
    Text(text = text, style = TextStyle(color = color, fontSize = 13.sp), maxLines = 1)

@Composable
private fun string(@StringRes id: Int, vararg arguments: Any): String = LocalContext.current.getString(id, *arguments)

@StringRes
private fun noticeText(notice: TodayUiState.Notice): Int? = when (notice) {
    TodayUiState.Notice.NONE -> null
    TodayUiState.Notice.USAGE_ACCESS -> R.string.widget_usage
    TodayUiState.Notice.CONNECT_DRIVE -> R.string.widget_drive
    TodayUiState.Notice.FIRST_SYNC -> R.string.widget_first_sync
    TodayUiState.Notice.OTHER_DEVICE -> R.string.widget_other
}
