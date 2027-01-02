package com.msmobile.usagesync.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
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
import androidx.compose.material3.Switch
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.msmobile.usagesync.drive.rememberDriveConnect
import com.msmobile.usagesync.platform.LocalPlatform
import com.msmobile.usagesync.platform.SystemPage
import com.msmobile.usagesync.resources.Res
import com.msmobile.usagesync.resources.autostart_text
import com.msmobile.usagesync.resources.autostart_title
import com.msmobile.usagesync.resources.background_text
import com.msmobile.usagesync.resources.background_title
import com.msmobile.usagesync.resources.home_connect
import com.msmobile.usagesync.resources.home_settings
import com.msmobile.usagesync.resources.home_updated
import com.msmobile.usagesync.resources.settings_add
import com.msmobile.usagesync.resources.settings_back
import com.msmobile.usagesync.resources.settings_cancel
import com.msmobile.usagesync.resources.settings_devices
import com.msmobile.usagesync.resources.settings_drive
import com.msmobile.usagesync.resources.settings_failed
import com.msmobile.usagesync.resources.settings_name
import com.msmobile.usagesync.resources.settings_no_devices
import com.msmobile.usagesync.resources.settings_opacity
import com.msmobile.usagesync.resources.settings_percent
import com.msmobile.usagesync.resources.settings_remove
import com.msmobile.usagesync.resources.settings_remove_text
import com.msmobile.usagesync.resources.settings_remove_title
import com.msmobile.usagesync.resources.settings_removing
import com.msmobile.usagesync.resources.settings_save
import com.msmobile.usagesync.resources.settings_sign_in_text
import com.msmobile.usagesync.resources.settings_time
import com.msmobile.usagesync.resources.settings_time_text
import com.msmobile.usagesync.resources.settings_usage
import com.msmobile.usagesync.resources.settings_widget
import com.msmobile.usagesync.resources.status_first_sync
import com.msmobile.usagesync.resources.status_full
import com.msmobile.usagesync.resources.status_network
import com.msmobile.usagesync.resources.status_never
import com.msmobile.usagesync.resources.status_ok
import com.msmobile.usagesync.resources.status_sign_in
import com.msmobile.usagesync.resources.status_unreadable
import com.msmobile.usagesync.resources.status_update
import com.msmobile.usagesync.resources.tray_autostart
import com.msmobile.usagesync.resources.turn_on
import com.msmobile.usagesync.settings.SettingsViewModel.OtherDevice
import com.msmobile.usagesync.settings.SettingsViewModel.UiEvent
import com.msmobile.usagesync.settings.SettingsViewModel.UiEventState
import com.msmobile.usagesync.settings.SettingsViewModel.UiState
import com.msmobile.usagesync.sharedViewModel
import com.msmobile.usagesync.sync.SyncStatus
import com.msmobile.usagesync.ui.theme.UsageSyncTheme
import com.msmobile.usagesync.ui.views.SettingCard
import com.msmobile.usagesync.ui.views.SmallButton
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(onNavigateUp: () -> Unit, viewModel: SettingsViewModel = sharedViewModel { settings() }) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val platform = LocalPlatform.current
    val failed = stringResource(Res.string.settings_failed)
    val scope = rememberCoroutineScope()
    val connectDrive = rememberDriveConnect(onConnected = { viewModel.onEvent(UiEvent.DriveConnected) })

    LifecycleResumeEffect(viewModel) {
        viewModel.onEvent(UiEvent.Resumed)
        onPauseOrDispose { }
    }
    LaunchedEffect(uiState.eventState) {
        if (uiState.eventState == UiEventState.RemoveFailed) {
            platform.showMessage(failed)
            viewModel.onEvent(UiEvent.EventStateHandled)
        }
    }
    SettingsScreenContent(
        uiState = uiState,
        onEvent = viewModel::onEvent,
        onNavigateUp = onNavigateUp,
        onOpenUsageAccess = { platform.open(SystemPage.USAGE_ACCESS) },
        onConnectDrive = connectDrive,
        onOpenBattery = { platform.open(SystemPage.BATTERY) },
        onOpenAutostart = {
            platform.open(SystemPage.AUTOSTART)
            viewModel.onEvent(UiEvent.AutostartOpened)
        },
        onOpenDateTime = { platform.open(SystemPage.DATE_TIME) },
        onAddWidget = { scope.launch { platform.addWidget() } },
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
                title = { Text(stringResource(Res.string.home_settings)) },
                navigationIcon = {
                    IconButton(onClick = onNavigateUp) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(Res.string.settings_back))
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
                val turnOn = stringResource(Res.string.turn_on)
                if (uiState.needsSetup) {
                    SettingCard(
                        title = stringResource(Res.string.settings_usage),
                        text = null,
                        isDone = uiState.hasUsageAccess,
                        action = turnOn,
                        onAction = onOpenUsageAccess,
                    )
                }
                SettingCard(
                    title = stringResource(Res.string.settings_drive),
                    text = statusText(uiState),
                    isDone = uiState.isDriveConnected,
                    action = stringResource(Res.string.home_connect),
                    onAction = onConnectDrive,
                )
                if (uiState.needsSetup) {
                    SettingCard(
                        title = stringResource(Res.string.background_title),
                        text = stringResource(Res.string.background_text),
                        isDone = uiState.isBatteryUnrestricted,
                        action = turnOn,
                        onAction = onOpenBattery,
                    )
                    if (uiState.showAutostart) {
                        SettingCard(
                            title = stringResource(Res.string.autostart_title),
                            text = stringResource(Res.string.autostart_text),
                            isDone = uiState.isAutostartOpened,
                            action = turnOn,
                            onAction = onOpenAutostart,
                        )
                    }
                    SettingCard(
                        title = stringResource(Res.string.settings_time),
                        text = stringResource(Res.string.settings_time_text),
                        isDone = uiState.hasAutomaticTime,
                        action = turnOn,
                        onAction = onOpenDateTime,
                    )
                }
                uiState.opensAtSignIn?.let { OpenAtSignIn(it, onChange = { onEvent(UiEvent.OpenAtSignInChanged(it)) }) }
                SettingCard(
                    title = stringResource(Res.string.settings_widget),
                    text = null,
                    isDone = false,
                    action = stringResource(Res.string.settings_add),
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
private fun OpenAtSignIn(isEnabled: Boolean, onChange: (Boolean) -> Unit) = Surface(
    color = MaterialTheme.colorScheme.surfaceContainerLowest,
    shape = RoundedCornerShape(20.dp),
    modifier = Modifier.fillMaxWidth(),
) {
    Row(
        modifier = Modifier.toggleable(isEnabled, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(Res.string.tray_autostart), fontWeight = FontWeight.Medium)
            Text(
                stringResource(Res.string.settings_sign_in_text),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = isEnabled, onCheckedChange = null)
    }
}

@Composable
private fun WidgetOpacity(saved: Int, onChange: (Int) -> Unit) = Surface(
    color = MaterialTheme.colorScheme.surfaceContainerLowest,
    shape = RoundedCornerShape(20.dp),
    modifier = Modifier.fillMaxWidth(),
) {
    // Saved only when the finger lifts, so the widget isn't redrawn at every step.
    var percent by remember(saved) { mutableIntStateOf(saved) }
    val title = stringResource(Res.string.settings_opacity)
    Column(Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
        Row {
            Text(title, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
            Text(stringResource(Res.string.settings_percent, percent), color = MaterialTheme.colorScheme.onSurfaceVariant)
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
            label = { Text(stringResource(Res.string.settings_name)) },
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
        SmallButton(stringResource(Res.string.settings_save), { onSave(name) }, enabled = name != savedName)
    }
}

@Composable
private fun OtherDevices(devices: List<OtherDevice>, onRemove: (OtherDevice) -> Unit) {
    Text(
        stringResource(Res.string.settings_devices),
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(top = 12.dp),
    )
    if (devices.isEmpty()) {
        Text(stringResource(Res.string.settings_no_devices), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    devices.forEach { device ->
        SettingCard(
            title = device.name,
            text = listOfNotNull(device.model, stringResource(Res.string.home_updated, device.updatedAt)).joinToString("\n"),
            isDone = false,
            action = stringResource(Res.string.settings_remove),
            onAction = { onRemove(device) },
            progress = if (device.isRemoving) stringResource(Res.string.settings_removing) else null,
        )
    }
}

@Composable
private fun RemoveDialog(device: OtherDevice, onEvent: (UiEvent) -> Unit) = AlertDialog(
    onDismissRequest = { onEvent(UiEvent.RemoveCancelled) },
    title = { Text(stringResource(Res.string.settings_remove_title, device.name)) },
    text = { Text(stringResource(Res.string.settings_remove_text)) },
    confirmButton = {
        TextButton(onClick = { onEvent(UiEvent.RemoveConfirmed) }) { Text(stringResource(Res.string.settings_remove)) }
    },
    dismissButton = {
        TextButton(onClick = { onEvent(UiEvent.RemoveCancelled) }) { Text(stringResource(Res.string.settings_cancel)) }
    },
)

@Composable
private fun statusText(uiState: UiState): String = when (uiState.syncStatus) {
    SyncStatus.NEVER -> stringResource(Res.string.status_never)
    SyncStatus.FIRST_SYNC -> stringResource(Res.string.status_first_sync)
    SyncStatus.OK -> stringResource(Res.string.status_ok, uiState.lastSyncAt)
    SyncStatus.NEEDS_SIGN_IN -> stringResource(Res.string.status_sign_in)
    SyncStatus.DRIVE_FULL -> stringResource(Res.string.status_full)
    SyncStatus.NETWORK_ERROR -> stringResource(Res.string.status_network)
    SyncStatus.UNREADABLE_FILE -> stringResource(Res.string.status_unreadable)
    SyncStatus.UPDATE_REQUIRED -> stringResource(Res.string.status_update)
}

private const val MAX_NAME_LENGTH = 20

@Preview
@Composable
fun SettingsScreenPreview(
    @PreviewParameter(SettingsPreviewConfigProvider::class) config: SettingsPreviewConfig,
) {
    UsageSyncTheme { SettingsScreenContent(config.uiState, {}, {}, {}, {}, {}, {}, {}, {}) }
}
