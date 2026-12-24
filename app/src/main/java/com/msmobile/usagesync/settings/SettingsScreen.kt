package com.msmobile.usagesync.settings

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.msmobile.usagesync.R
import com.msmobile.usagesync.drive.rememberDriveConnect
import com.msmobile.usagesync.settings.SettingsViewModel.OtherDevice
import com.msmobile.usagesync.settings.SettingsViewModel.UiEvent
import com.msmobile.usagesync.settings.SettingsViewModel.UiEventState
import com.msmobile.usagesync.settings.SettingsViewModel.UiState
import com.msmobile.usagesync.sync.SyncStatus
import com.msmobile.usagesync.ui.theme.PreviewPhoneTall
import com.msmobile.usagesync.ui.theme.UsageSyncTheme
import com.msmobile.usagesync.ui.views.SettingCard
import com.msmobile.usagesync.ui.views.SmallButton
import com.msmobile.usagesync.util.SystemSettings
import com.msmobile.usagesync.widget.requestPinTotalsWidget
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(onNavigateUp: () -> Unit, viewModel: SettingsViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val settings = remember(context) { SystemSettings(context) }
    val scope = rememberCoroutineScope()
    val connectDrive = rememberDriveConnect(onConnected = { viewModel.onEvent(UiEvent.DriveConnected) })

    LifecycleResumeEffect(viewModel) {
        viewModel.onEvent(UiEvent.Resumed)
        onPauseOrDispose { }
    }
    LaunchedEffect(uiState.eventState) {
        if (uiState.eventState == UiEventState.RemoveFailed) {
            Toast.makeText(context, R.string.settings_failed, Toast.LENGTH_LONG).show()
            viewModel.onEvent(UiEvent.EventStateHandled)
        }
    }
    SettingsScreenContent(
        uiState = uiState,
        onEvent = viewModel::onEvent,
        onNavigateUp = onNavigateUp,
        onOpenUsageAccess = settings::usageAccess,
        onConnectDrive = connectDrive,
        onOpenBattery = settings::battery,
        onOpenAutostart = {
            settings.autostart()
            viewModel.onEvent(UiEvent.AutostartOpened)
        },
        onOpenDateTime = settings::dateTime,
        onAddWidget = { scope.launch { requestPinTotalsWidget(context) } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsScreenContent(
    uiState: UiState,
    onEvent: (UiEvent) -> Unit,
    onNavigateUp: () -> Unit,
    onOpenUsageAccess: () -> Unit,
    onConnectDrive: () -> Unit,
    onOpenBattery: () -> Unit,
    onOpenAutostart: () -> Unit,
    onOpenDateTime: () -> Unit,
    onAddWidget: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.home_settings)) },
                navigationIcon = {
                    IconButton(onClick = onNavigateUp) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.settings_back))
                    }
                },
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()).widthIn(max = 600.dp).padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val turnOn = stringResource(R.string.turn_on)
                SettingCard(stringResource(R.string.settings_usage), null, uiState.hasUsageAccess, turnOn, onOpenUsageAccess)
                SettingCard(
                    title = stringResource(R.string.settings_drive),
                    text = statusText(uiState),
                    isDone = uiState.isDriveConnected,
                    action = stringResource(R.string.home_connect),
                    onAction = onConnectDrive,
                )
                SettingCard(
                    title = stringResource(R.string.background_title),
                    text = stringResource(R.string.background_text),
                    isDone = uiState.isBatteryUnrestricted,
                    action = turnOn,
                    onAction = onOpenBattery,
                )
                if (uiState.showAutostart) {
                    SettingCard(
                        title = stringResource(R.string.autostart_title),
                        text = stringResource(R.string.autostart_text),
                        isDone = uiState.isAutostartOpened,
                        action = turnOn,
                        onAction = onOpenAutostart,
                    )
                }
                SettingCard(
                    title = stringResource(R.string.settings_time),
                    text = stringResource(R.string.settings_time_text),
                    isDone = uiState.hasAutomaticTime,
                    action = turnOn,
                    onAction = onOpenDateTime,
                )
                SettingCard(
                    title = stringResource(R.string.settings_widget),
                    text = null,
                    isDone = false,
                    action = stringResource(R.string.settings_add),
                    onAction = onAddWidget,
                )
                WidgetOpacity(uiState.widgetOpacity, onChange = { onEvent(UiEvent.WidgetOpacityChanged(it)) })
                DeviceName(uiState.deviceName, onSave = { onEvent(UiEvent.NameSaved(it)) })
                OtherDevices(uiState.otherDevices, onRemove = { onEvent(UiEvent.RemoveClicked(it)) })
            }
        }
    }
    uiState.deviceToRemove?.let { RemoveDialog(it, onEvent) }
}

@Composable
private fun WidgetOpacity(saved: Int, onChange: (Int) -> Unit) = Surface(
    color = MaterialTheme.colorScheme.surfaceContainerLowest,
    shape = RoundedCornerShape(20.dp),
    modifier = Modifier.fillMaxWidth(),
) {
    // Saved only when the finger lifts, so the widget isn't redrawn at every step.
    var percent by remember(saved) { mutableIntStateOf(saved) }
    val title = stringResource(R.string.settings_opacity)
    Column(Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
        Row {
            Text(title, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
            Text(stringResource(R.string.settings_percent, percent), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Slider(
            value = percent.toFloat(),
            onValueChange = { percent = it.roundToInt() },
            onValueChangeFinished = { onChange(percent) },
            valueRange = 0f..100f,
            modifier = Modifier.semantics { contentDescription = title },
        )
    }
}

@Composable
private fun DeviceName(savedName: String, onSave: (String) -> Unit) {
    var name by remember(savedName) { mutableStateOf(savedName) }
    Row(
        modifier = Modifier.padding(top = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it.take(MAX_NAME_LENGTH) },
            label = { Text(stringResource(R.string.settings_name)) },
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
        SmallButton(stringResource(R.string.settings_save), { onSave(name) }, enabled = name != savedName)
    }
}

@Composable
private fun OtherDevices(devices: List<OtherDevice>, onRemove: (OtherDevice) -> Unit) {
    Text(
        stringResource(R.string.settings_devices),
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(top = 12.dp),
    )
    if (devices.isEmpty()) {
        Text(stringResource(R.string.settings_no_devices), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    devices.forEach { device ->
        SettingCard(
            title = device.name,
            text = stringResource(R.string.home_updated, device.updatedAt),
            isDone = false,
            action = stringResource(R.string.settings_remove),
            onAction = { onRemove(device) },
            progress = if (device.isRemoving) stringResource(R.string.settings_removing) else null,
        )
    }
}

@Composable
private fun RemoveDialog(device: OtherDevice, onEvent: (UiEvent) -> Unit) = AlertDialog(
    onDismissRequest = { onEvent(UiEvent.RemoveCancelled) },
    title = { Text(stringResource(R.string.settings_remove_title, device.name)) },
    text = { Text(stringResource(R.string.settings_remove_text)) },
    confirmButton = {
        TextButton(onClick = { onEvent(UiEvent.RemoveConfirmed) }) { Text(stringResource(R.string.settings_remove)) }
    },
    dismissButton = {
        TextButton(onClick = { onEvent(UiEvent.RemoveCancelled) }) { Text(stringResource(R.string.settings_cancel)) }
    },
)

@Composable
private fun statusText(uiState: UiState): String = when (uiState.syncStatus) {
    SyncStatus.NEVER -> stringResource(R.string.status_never)
    SyncStatus.FIRST_SYNC -> stringResource(R.string.status_first_sync)
    SyncStatus.OK -> stringResource(R.string.status_ok, uiState.lastSyncAt)
    SyncStatus.NEEDS_SIGN_IN -> stringResource(R.string.status_sign_in)
    SyncStatus.DRIVE_FULL -> stringResource(R.string.status_full)
    SyncStatus.NETWORK_ERROR -> stringResource(R.string.status_network)
    SyncStatus.UNREADABLE_FILE -> stringResource(R.string.status_unreadable)
    SyncStatus.UPDATE_REQUIRED -> stringResource(R.string.status_update)
}

private const val MAX_NAME_LENGTH = 20

@PreviewPhoneTall
@Composable
internal fun SettingsScreenPreview(
    @PreviewParameter(SettingsPreviewConfigProvider::class) config: SettingsPreviewConfig,
) {
    UsageSyncTheme { SettingsScreenContent(config.uiState, {}, {}, {}, {}, {}, {}, {}, {}) }
}
