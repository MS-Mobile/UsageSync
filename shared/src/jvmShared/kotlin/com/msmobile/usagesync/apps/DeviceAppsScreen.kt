package com.msmobile.usagesync.apps

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.msmobile.usagesync.apps.DeviceAppsViewModel.AppRow
import com.msmobile.usagesync.apps.DeviceAppsViewModel.UiState
import com.msmobile.usagesync.resources.Res
import com.msmobile.usagesync.resources.apps_all_devices
import com.msmobile.usagesync.resources.apps_empty
import com.msmobile.usagesync.resources.home_no_data
import com.msmobile.usagesync.resources.settings_back
import com.msmobile.usagesync.resources.widget_today
import com.msmobile.usagesync.sharedViewModel
import com.msmobile.usagesync.ui.theme.UsageSyncTheme
import com.msmobile.usagesync.ui.views.DeviceModel
import com.msmobile.usagesync.ui.theme.appColor
import org.jetbrains.compose.resources.stringResource

@Composable
fun DeviceAppsScreen(
    deviceId: String?,
    onNavigateUp: () -> Unit,
    viewModel: DeviceAppsViewModel = sharedViewModel { deviceApps().create(deviceId) },
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    DeviceAppsScreenContent(uiState, onNavigateUp)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DeviceAppsScreenContent(uiState: UiState, onNavigateUp: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    val allDevices = uiState.combined?.let { stringResource(Res.string.apps_all_devices) }
                    Column {
                        Text(allDevices ?: uiState.device?.name.orEmpty(), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        uiState.device?.model?.let { DeviceModel(it) }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateUp) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(Res.string.settings_back))
                    }
                },
            )
        },
    ) { padding ->
        val device = uiState.device
        val apps = uiState.apps
        val total = uiState.combined ?: device?.total
        if (apps == null) return@Scaffold
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.widthIn(max = 600.dp).fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                item { Total(total) }
                if (apps.isEmpty() && total != null) {
                    item { Text(stringResource(Res.string.apps_empty), color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
                items(apps, key = { it.app }) { AppLine(it) }
            }
        }
    }
}

@Composable
private fun Total(total: String?) = Column(Modifier.padding(bottom = 12.dp)) {
    Text(stringResource(Res.string.widget_today), fontSize = 17.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(
        total ?: stringResource(Res.string.home_no_data),
        fontSize = if (total == null) 32.sp else 56.sp,
        lineHeight = 64.sp,
        fontWeight = FontWeight.Bold,
    )
}

@Composable
private fun AppLine(row: AppRow) = Row(
    modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) { },
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(14.dp),
) {
    AppIcon(row)
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(row.name, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Text(row.time, fontWeight = FontWeight.Medium)
        }
        val shape = RoundedCornerShape(3.dp)
        Box(Modifier.fillMaxWidth().height(6.dp).clip(shape).background(MaterialTheme.colorScheme.surfaceVariant)) {
            Box(Modifier.fillMaxWidth(row.share).fillMaxHeight().background(appColor(row.rank), shape))
        }
    }
}

/** The app's icon, or its first letter when it isn't installed on this device. */
@Composable
private fun AppIcon(row: AppRow) {
    if (row.icon != null) {
        Image(row.icon, contentDescription = null, modifier = Modifier.size(40.dp))
        return
    }
    Box(
        modifier = Modifier.size(40.dp)
            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
            .clearAndSetSemantics { },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            row.name.take(1).uppercase(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Preview
@Composable
fun DeviceAppsScreenPreview(
    @PreviewParameter(DeviceAppsPreviewConfigProvider::class) config: DeviceAppsPreviewConfig,
) {
    UsageSyncTheme { DeviceAppsScreenContent(config.uiState, {}) }
}
