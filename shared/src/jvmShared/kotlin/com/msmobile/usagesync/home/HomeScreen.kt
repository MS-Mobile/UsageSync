package com.msmobile.usagesync.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.TabletAndroid
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.msmobile.usagesync.device.DeviceKind
import com.msmobile.usagesync.drive.rememberDriveConnect
import com.msmobile.usagesync.home.HomeViewModel.SelectedSlice
import com.msmobile.usagesync.home.HomeViewModel.UiEvent
import com.msmobile.usagesync.home.HomeViewModel.UiState
import com.msmobile.usagesync.platform.LocalPlatform
import com.msmobile.usagesync.platform.SystemPage
import com.msmobile.usagesync.resources.Res
import com.msmobile.usagesync.resources.app_name
import com.msmobile.usagesync.resources.home_all_apps
import com.msmobile.usagesync.resources.home_both
import com.msmobile.usagesync.resources.home_connect
import com.msmobile.usagesync.resources.home_fix
import com.msmobile.usagesync.resources.home_no_data
import com.msmobile.usagesync.resources.home_notice_background
import com.msmobile.usagesync.resources.home_notice_drive
import com.msmobile.usagesync.resources.home_notice_first_sync
import com.msmobile.usagesync.resources.home_notice_full
import com.msmobile.usagesync.resources.home_notice_other
import com.msmobile.usagesync.resources.home_notice_silent
import com.msmobile.usagesync.resources.home_notice_silent_always
import com.msmobile.usagesync.resources.home_notice_update
import com.msmobile.usagesync.resources.home_notice_usage
import com.msmobile.usagesync.resources.home_see_apps
import com.msmobile.usagesync.resources.home_settings
import com.msmobile.usagesync.resources.home_shared
import com.msmobile.usagesync.resources.home_shared_none
import com.msmobile.usagesync.resources.home_slice_hint
import com.msmobile.usagesync.resources.home_slice_next
import com.msmobile.usagesync.resources.home_slice_pick
import com.msmobile.usagesync.resources.home_slice_previous
import com.msmobile.usagesync.resources.home_slice_range
import com.msmobile.usagesync.resources.home_today_all
import com.msmobile.usagesync.resources.home_today_one
import com.msmobile.usagesync.resources.widget_other_apps
import com.msmobile.usagesync.sharedViewModel
import com.msmobile.usagesync.today.TodayUiState
import com.msmobile.usagesync.ui.theme.UsageSyncTheme
import com.msmobile.usagesync.ui.theme.appColor
import com.msmobile.usagesync.ui.views.FixButton
import com.msmobile.usagesync.ui.views.DeviceModel
import com.msmobile.usagesync.ui.views.SmallButton
import org.jetbrains.compose.resources.stringResource

@Composable
fun HomeScreen(
    onOpenSettings: () -> Unit,
    onOpenDevice: (String) -> Unit,
    onOpenAllDevices: () -> Unit,
    viewModel: HomeViewModel = sharedViewModel { home() },
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val platform = LocalPlatform.current
    val connectDrive = rememberDriveConnect(onConnected = { viewModel.onEvent(UiEvent.DriveConnected) })

    LifecycleResumeEffect(viewModel) {
        viewModel.onEvent(UiEvent.Resumed)
        onPauseOrDispose { }
    }
    HomeScreenContent(
        uiState = uiState,
        onEvent = viewModel::onEvent,
        onOpenSettings = onOpenSettings,
        onOpenDevice = onOpenDevice,
        onOpenAllDevices = onOpenAllDevices,
        onOpenUsageAccess = { platform.open(SystemPage.USAGE_ACCESS) },
        onOpenBattery = { platform.open(SystemPage.BATTERY) },
        onConnectDrive = connectDrive,
    )
}

@Composable
private fun HomeScreenContent(
    uiState: UiState,
    onEvent: (UiEvent) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenDevice: (String) -> Unit,
    onOpenAllDevices: () -> Unit,
    onOpenUsageAccess: () -> Unit,
    onOpenBattery: () -> Unit,
    onConnectDrive: () -> Unit,
) {
    Scaffold(topBar = { TopBar(onOpenSettings) }) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .widthIn(max = 600.dp)
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                uiState.today?.let { today ->
                    Total(today)
                    Notice(today, onOpenUsageAccess, onConnectDrive)
                    if (uiState.isBackgroundBlocked) {
                        NoticeCard(
                            text = stringResource(Res.string.home_notice_background),
                            isProblem = true,
                            action = stringResource(Res.string.home_fix),
                            onAction = onOpenBattery,
                        )
                    }
                    today.timeline?.let { Timeline(it, today.topApps, uiState.selected, onEvent, onOpenAllDevices) }
                    Devices(today.devices, onOpenDevice)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TopBar(onOpenSettings: () -> Unit) = TopAppBar(
    title = { Text(stringResource(Res.string.app_name), fontSize = 20.sp, fontWeight = FontWeight.Bold) },
    actions = {
        IconButton(onClick = onOpenSettings) {
            Icon(Icons.Rounded.Tune, contentDescription = stringResource(Res.string.home_settings))
        }
    },
)

@Composable
private fun Total(today: TodayUiState) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val hasSeveral = today.devices.size > 1
    Column(Modifier.padding(vertical = 20.dp)) {
        Text(
            stringResource(if (hasSeveral) Res.string.home_today_all else Res.string.home_today_one),
            fontSize = 17.sp,
            color = muted,
        )
        Text(
            today.combined,
            fontSize = 72.sp,
            lineHeight = 80.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-2).sp,
        )
        if (hasSeveral) {
            val shared = today.shared
            Text(
                if (shared == null) stringResource(Res.string.home_shared_none) else stringResource(Res.string.home_shared, shared),
                fontSize = 17.sp,
                lineHeight = 25.sp,
                color = muted,
            )
        }
    }
}

@Composable
private fun Notice(today: TodayUiState, onOpenUsageAccess: () -> Unit, onConnectDrive: () -> Unit) {
    when (today.notice) {
        TodayUiState.Notice.NONE -> Unit
        TodayUiState.Notice.USAGE_ACCESS ->
            NoticeCard(stringResource(Res.string.home_notice_usage), true, stringResource(Res.string.home_fix), onOpenUsageAccess)
        TodayUiState.Notice.CONNECT_DRIVE ->
            NoticeCard(
                text = stringResource(Res.string.home_notice_drive),
                // Knowing other devices means Drive was connected before and the sign-in was lost.
                isProblem = today.devices.size > 1,
                action = stringResource(Res.string.home_connect),
                onAction = onConnectDrive,
            )
        TodayUiState.Notice.FIRST_SYNC -> NoticeCard(stringResource(Res.string.home_notice_first_sync), isProblem = false)
        TodayUiState.Notice.OTHER_DEVICE -> NoticeCard(stringResource(Res.string.home_notice_other), isProblem = false)
        TodayUiState.Notice.DRIVE_FULL -> NoticeCard(stringResource(Res.string.home_notice_full), isProblem = true)
        TodayUiState.Notice.UPDATE_REQUIRED -> NoticeCard(stringResource(Res.string.home_notice_update), isProblem = true)
        TodayUiState.Notice.SILENT_DEVICE -> today.devices.firstOrNull { it.silence != null }?.let { SilentDevice(it) }
    }
}

@Composable
private fun SilentDevice(device: TodayUiState.DeviceRow) {
    val since = device.silence?.since
    val text = if (since == null) {
        stringResource(Res.string.home_notice_silent_always, device.name)
    } else {
        stringResource(Res.string.home_notice_silent, device.name, since)
    }
    NoticeCard(text, isProblem = true)
}

/** A problem gets a tint and an icon; a setup step looks like the other cards. */
@Composable
private fun NoticeCard(
    text: String,
    isProblem: Boolean,
    action: String? = null,
    onAction: () -> Unit = { },
) = Card(if (isProblem) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceContainerLowest) {
    Row(
        modifier = Modifier.padding(18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (isProblem) {
            Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
        }
        Text(text, modifier = Modifier.weight(1f))
        action?.let { if (isProblem) FixButton(it, onAction) else SmallButton(it, onAction) }
    }
}

@Composable
private fun Timeline(
    timeline: TodayUiState.Timeline,
    topApps: List<TodayUiState.AppShare>,
    selected: SelectedSlice?,
    onEvent: (UiEvent) -> Unit,
    onOpenAllDevices: () -> Unit,
) = Card {
    Column {
        Column(
            modifier = Modifier.padding(start = 20.dp, top = 20.dp, end = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            timeline.lanes.forEach { lane ->
                LaneRow(
                    lane = lane,
                    selected = selected?.takeIf { it.deviceId == lane.deviceId }?.slice,
                    isDimmed = selected != null,
                    onTap = { onEvent(UiEvent.TimelineTapped(lane.deviceId, it)) },
                )
            }
            if (timeline.shared.isNotEmpty()) SharedRow(timeline.shared)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Caption(timeline.startLabel)
                Caption(timeline.endLabel)
            }
            SliceDetail(selected?.slice, onEvent)
            Legend(topApps)
        }
        AllApps(onOpenAllDevices)
    }
}

@Composable
private fun LaneRow(
    lane: TodayUiState.Lane,
    selected: TodayUiState.Slice?,
    isDimmed: Boolean,
    onTap: (Float) -> Unit,
) = Column {
    val pick = stringResource(Res.string.home_slice_pick)
    val currentOnTap by rememberUpdatedState(onTap)
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Caption(lane.name, modifier = Modifier.alignByBaseline())
        lane.model?.let { DeviceModel(it, Modifier.alignByBaseline()) }
    }
    // Taller than the bar, so it is easy to tap.
    Box(
        modifier = Modifier.fillMaxWidth().height(44.dp)
            .pointerInput(Unit) { detectTapGestures { currentOnTap(it.x / size.width) } }
            .semantics {
                contentDescription = lane.name
                role = Role.Button
                onClick(pick) {
                    currentOnTap(0f)
                    true
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Bar(height = 28.dp) {
            lane.slices.forEach {
                val isFaded = isDimmed && it != selected
                drawSpan(it.span, appColor(it.rank), minWidth = 1.dp, alpha = if (isFaded) 0.3f else 1f)
            }
            // Again on top, and wide enough to be seen.
            selected?.let { drawSpan(it.span, appColor(it.rank), minWidth = 4.dp) }
        }
    }
}

@Composable
private fun SharedRow(spans: List<TodayUiState.Span>) = Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
    val color = MaterialTheme.colorScheme.onSurface
    Caption(stringResource(Res.string.home_both))
    Bar(height = 12.dp) { spans.forEach { drawSpan(it, color, minWidth = 1.dp) } }
}

@Composable
private fun Bar(height: Dp, onDraw: DrawScope.() -> Unit) = Canvas(
    modifier = Modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(6.dp))
        .background(MaterialTheme.colorScheme.surfaceVariant),
    onDraw = onDraw,
)

private fun DrawScope.drawSpan(span: TodayUiState.Span, color: Color, minWidth: Dp, alpha: Float = 1f) = drawRect(
    color = color,
    topLeft = Offset(size.width * span.start, 0f),
    size = Size((size.width * span.width).coerceAtLeast(minWidth.toPx()), size.height),
    alpha = alpha,
)

/** What was used in the selected slice and when, or how to select one. */
@Composable
private fun SliceDetail(slice: TodayUiState.Slice?, onEvent: (UiEvent) -> Unit) = Row(
    modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp)
        .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(14.dp)),
    verticalAlignment = Alignment.CenterVertically,
) {
    if (slice == null) {
        Text(
            stringResource(Res.string.home_slice_hint),
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
        )
        return@Row
    }
    IconButton(onClick = { onEvent(UiEvent.PreviousSlice) }) {
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, stringResource(Res.string.home_slice_previous))
    }
    Column(Modifier.weight(1f).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppDot(slice.rank)
            Text(
                slice.name,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(slice.time, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }
        Caption(stringResource(Res.string.home_slice_range, slice.startLabel, slice.endLabel))
    }
    IconButton(onClick = { onEvent(UiEvent.NextSlice) }) {
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, stringResource(Res.string.home_slice_next))
    }
}

/** The same apps and colors as the widget. */
@Composable
private fun Legend(apps: List<TodayUiState.AppShare>) = Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    apps.chunked(2).forEach { pair ->
        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            pair.forEach { LegendItem(it, Modifier.weight(1f)) }
            if (pair.size == 1) Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
private fun LegendItem(app: TodayUiState.AppShare, modifier: Modifier) = Row(
    modifier = modifier.semantics(mergeDescendants = true) { },
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
) {
    AppDot(app.rank)
    Text(
        app.name ?: stringResource(Res.string.widget_other_apps),
        fontSize = 14.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f),
    )
    Text(app.time, fontSize = 14.sp)
}

@Composable
private fun AppDot(rank: Int?) = Box(Modifier.size(11.dp).background(appColor(rank), RoundedCornerShape(4.dp)))

@Composable
private fun AllApps(onClick: () -> Unit) = Row(
    modifier = Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick)
        .padding(horizontal = 20.dp, vertical = 16.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Text(
        stringResource(Res.string.home_all_apps),
        fontSize = 15.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.weight(1f),
    )
    Chevron(contentDescription = null)
}

@Composable
private fun Devices(devices: List<TodayUiState.DeviceRow>, onOpenDevice: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        devices.chunked(2).forEach { pair ->
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEach { DeviceCard(it, { onOpenDevice(it.id) }, Modifier.weight(1f).fillMaxHeight()) }
            }
        }
    }
}

@Composable
private fun DeviceCard(device: TodayUiState.DeviceRow, onClick: () -> Unit, modifier: Modifier) = Surface(
    onClick = onClick,
    color = MaterialTheme.colorScheme.surfaceContainerLowest,
    shape = RoundedCornerShape(24.dp),
    modifier = modifier,
) {
    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(
                device.kind.icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
            Text(device.name, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Chevron(contentDescription = stringResource(Res.string.home_see_apps))
        }
        device.model?.let { DeviceModel(it) }
        Text(
            device.total ?: stringResource(Res.string.home_no_data),
            fontSize = if (device.total == null) 18.sp else 26.sp,
            lineHeight = 32.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

private val DeviceKind.icon: ImageVector
    get() = when (this) {
        DeviceKind.PHONE -> Icons.Rounded.Smartphone
        DeviceKind.TABLET -> Icons.Rounded.TabletAndroid
        DeviceKind.COMPUTER -> Icons.Rounded.Computer
        DeviceKind.OTHER -> Icons.Rounded.Devices
    }

@Composable
private fun Chevron(contentDescription: String?) = Icon(
    Icons.AutoMirrored.Rounded.KeyboardArrowRight,
    contentDescription = contentDescription,
    tint = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier = Modifier.size(20.dp),
)

@Composable
private fun Caption(
    text: String,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier: Modifier = Modifier,
) = Text(text, fontSize = 13.sp, color = color, modifier = modifier)

@Composable
private fun Card(
    color: Color = MaterialTheme.colorScheme.surfaceContainerLowest,
    content: @Composable () -> Unit,
) = Surface(
    color = color,
    shape = RoundedCornerShape(24.dp),
    modifier = Modifier.fillMaxWidth(),
    content = content,
)

@Preview
@Composable
fun HomeScreenPreview(@PreviewParameter(HomePreviewConfigProvider::class) config: HomePreviewConfig) {
    UsageSyncTheme { HomeScreenContent(config.uiState, {}, {}, {}, {}, {}, {}, {}) }
}
