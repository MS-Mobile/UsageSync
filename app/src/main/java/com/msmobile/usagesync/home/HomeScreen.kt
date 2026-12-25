package com.msmobile.usagesync.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.ErrorOutline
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.msmobile.usagesync.R
import com.msmobile.usagesync.drive.rememberDriveConnect
import com.msmobile.usagesync.home.HomeViewModel.UiEvent
import com.msmobile.usagesync.home.HomeViewModel.UiState
import com.msmobile.usagesync.today.TodayUiState
import com.msmobile.usagesync.ui.theme.PreviewPhone
import com.msmobile.usagesync.ui.theme.UsageSyncTheme
import com.msmobile.usagesync.ui.theme.color
import com.msmobile.usagesync.ui.views.FixButton
import com.msmobile.usagesync.ui.views.SmallButton
import com.msmobile.usagesync.util.SystemSettings

@Composable
fun HomeScreen(
    onOpenSettings: () -> Unit,
    onOpenDevice: (String) -> Unit,
    onOpenAllDevices: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val settings = remember(context) { SystemSettings(context) }
    val connectDrive = rememberDriveConnect(onConnected = { viewModel.onEvent(UiEvent.DriveConnected) })

    LifecycleResumeEffect(viewModel) {
        viewModel.onEvent(UiEvent.Resumed)
        onPauseOrDispose { }
    }
    HomeScreenContent(
        uiState = uiState,
        onOpenSettings = onOpenSettings,
        onOpenDevice = onOpenDevice,
        onOpenAllDevices = onOpenAllDevices,
        onOpenUsageAccess = settings::usageAccess,
        onOpenBattery = settings::battery,
        onConnectDrive = connectDrive,
    )
}

@Composable
private fun HomeScreenContent(
    uiState: UiState,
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
                            text = stringResource(R.string.home_notice_background),
                            isProblem = true,
                            action = stringResource(R.string.home_fix),
                            onAction = onOpenBattery,
                        )
                    }
                    today.timeline?.let { Timeline(it, onOpenAllDevices) }
                    Devices(today.devices, onOpenDevice)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TopBar(onOpenSettings: () -> Unit) = TopAppBar(
    title = { Text(stringResource(R.string.app_name), fontSize = 20.sp, fontWeight = FontWeight.Bold) },
    actions = {
        IconButton(onClick = onOpenSettings) {
            Icon(Icons.Rounded.Tune, contentDescription = stringResource(R.string.home_settings))
        }
    },
)

@Composable
private fun Total(today: TodayUiState) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val hasSeveral = today.devices.size > 1
    Column(Modifier.padding(vertical = 20.dp)) {
        Text(
            stringResource(if (hasSeveral) R.string.home_today_all else R.string.home_today_one),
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
                if (shared == null) stringResource(R.string.home_shared_none) else stringResource(R.string.home_shared, shared),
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
            NoticeCard(stringResource(R.string.home_notice_usage), true, stringResource(R.string.home_fix), onOpenUsageAccess)
        TodayUiState.Notice.CONNECT_DRIVE ->
            NoticeCard(
                text = stringResource(R.string.home_notice_drive),
                // Knowing other devices means Drive was connected before and the sign-in was lost.
                isProblem = today.devices.size > 1,
                action = stringResource(R.string.home_connect),
                onAction = onConnectDrive,
            )
        TodayUiState.Notice.FIRST_SYNC -> NoticeCard(stringResource(R.string.home_notice_first_sync), isProblem = false)
        TodayUiState.Notice.OTHER_DEVICE -> NoticeCard(stringResource(R.string.home_notice_other), isProblem = false)
        TodayUiState.Notice.DRIVE_FULL -> NoticeCard(stringResource(R.string.home_notice_full), isProblem = true)
        TodayUiState.Notice.UPDATE_REQUIRED -> NoticeCard(stringResource(R.string.home_notice_update), isProblem = true)
        TodayUiState.Notice.SILENT_DEVICE -> today.devices.firstOrNull { it.silence != null }?.let { SilentDevice(it) }
    }
}

@Composable
private fun SilentDevice(device: TodayUiState.DeviceRow) {
    val since = device.silence?.since
    val text = if (since == null) {
        stringResource(R.string.home_notice_silent_always, device.name)
    } else {
        stringResource(R.string.home_notice_silent, device.name, since)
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
private fun Timeline(timeline: TodayUiState.Timeline, onClick: () -> Unit) = Card {
    val seeApps = stringResource(R.string.home_see_apps)
    Column(
        modifier = Modifier.clickable(onClickLabel = seeApps, role = Role.Button, onClick = onClick).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        timeline.lanes.forEachIndexed { index, lane ->
            LaneRow(lane.name, lane.accent.color, lane.spans, showChevron = index == 0)
        }
        if (timeline.shared.isNotEmpty()) {
            LaneRow(stringResource(R.string.home_both), MaterialTheme.colorScheme.onSurface, timeline.shared)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Caption(timeline.startLabel)
            Caption(timeline.endLabel)
        }
    }
}

@Composable
private fun LaneRow(
    name: String,
    color: Color,
    spans: List<TodayUiState.Span>,
    showChevron: Boolean = false,
) = Column {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Caption(name, modifier = Modifier.weight(1f))
        // The card's click label already says what a tap does.
        if (showChevron) Chevron(contentDescription = null)
    }
    BoxWithConstraints(
        Modifier.fillMaxWidth().height(20.dp).clip(RoundedCornerShape(6.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
    ) {
        spans.forEach {
            Box(
                Modifier.offset(x = maxWidth * it.start).width((maxWidth * it.width).coerceAtLeast(1.dp))
                    .fillMaxHeight().background(color),
            )
        }
    }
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
            Box(Modifier.size(11.dp).background(device.accent.color, RoundedCornerShape(4.dp)))
            Text(device.name, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Chevron(contentDescription = stringResource(R.string.home_see_apps))
        }
        Text(
            device.total ?: stringResource(R.string.home_no_data),
            fontSize = if (device.total == null) 18.sp else 26.sp,
            lineHeight = 32.sp,
            fontWeight = FontWeight.Bold,
        )
    }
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

@PreviewPhone
@Composable
internal fun HomeScreenPreview(@PreviewParameter(HomePreviewConfigProvider::class) config: HomePreviewConfig) {
    UsageSyncTheme { HomeScreenContent(config.uiState, {}, {}, {}, {}, {}, {}) }
}
