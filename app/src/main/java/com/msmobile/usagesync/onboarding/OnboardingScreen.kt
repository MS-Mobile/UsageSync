package com.msmobile.usagesync.onboarding

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.msmobile.usagesync.R
import com.msmobile.usagesync.drive.rememberDriveConnect
import com.msmobile.usagesync.onboarding.OnboardingViewModel.Step
import com.msmobile.usagesync.onboarding.OnboardingViewModel.UiEvent
import com.msmobile.usagesync.onboarding.OnboardingViewModel.UiEventState
import com.msmobile.usagesync.onboarding.OnboardingViewModel.UiState
import com.msmobile.usagesync.today.previewTodayUiState
import com.msmobile.usagesync.ui.theme.PhoneOchre
import com.msmobile.usagesync.ui.theme.PreviewPhone
import com.msmobile.usagesync.ui.theme.Snow
import com.msmobile.usagesync.ui.theme.TabletBlue
import com.msmobile.usagesync.ui.theme.UsageSyncTheme
import com.msmobile.usagesync.ui.views.OverlapMark
import com.msmobile.usagesync.ui.views.PrimaryButton
import com.msmobile.usagesync.ui.views.QuietButton
import com.msmobile.usagesync.ui.views.SettingCard
import com.msmobile.usagesync.util.SystemSettings
import com.msmobile.usagesync.widget.requestPinTotalsWidget
import kotlinx.coroutines.launch

@Composable
fun OnboardingScreen(onFinished: () -> Unit, viewModel: OnboardingViewModel = hiltViewModel()) {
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
        if (uiState.eventState == UiEventState.Finished) onFinished()
    }
    BackHandler(enabled = uiState.step != Step.WELCOME) { viewModel.onEvent(UiEvent.BackClicked) }

    OnboardingScreenContent(
        uiState = uiState,
        onEvent = viewModel::onEvent,
        onOpenUsageAccess = settings::usageAccess,
        onConnectDrive = connectDrive,
        onOpenBattery = settings::battery,
        onOpenAutostart = {
            settings.autostart()
            viewModel.onEvent(UiEvent.AutostartOpened)
        },
        onAddWidget = {
            scope.launch {
                requestPinTotalsWidget(context)
                viewModel.onEvent(UiEvent.Finished)
            }
        },
    )
}

@Composable
private fun OnboardingScreenContent(
    uiState: UiState,
    onEvent: (UiEvent) -> Unit,
    onOpenUsageAccess: () -> Unit,
    onConnectDrive: () -> Unit,
    onOpenBattery: () -> Unit,
    onOpenAutostart: () -> Unit,
    onAddWidget: () -> Unit,
) {
    when (uiState.step) {
        Step.WELCOME -> StepPage(
            step = uiState.step,
            title = R.string.onboarding_welcome_title,
            text = R.string.onboarding_welcome_text,
            illustration = {
                val description = stringResource(R.string.onboarding_illustration)
                OverlapMark(Modifier.width(220.dp).semantics { contentDescription = description })
            },
        ) {
            PrimaryButton(stringResource(R.string.onboarding_start), { onEvent(UiEvent.NextClicked) })
        }
        Step.USAGE -> StepPage(
            step = uiState.step,
            title = R.string.onboarding_usage_title,
            text = R.string.onboarding_usage_text,
            illustration = { UsageIllustration() },
        ) {
            PrimaryButton(stringResource(R.string.onboarding_open_settings), onOpenUsageAccess)
        }
        Step.DRIVE -> StepPage(
            step = uiState.step,
            title = R.string.onboarding_drive_title,
            text = R.string.onboarding_drive_text,
            illustration = { DriveIllustration() },
        ) {
            PrimaryButton(stringResource(R.string.onboarding_drive_connect), onConnectDrive)
            QuietButton(stringResource(R.string.onboarding_not_now), { onEvent(UiEvent.NextClicked) })
        }
        Step.BACKGROUND -> StepPage(
            step = uiState.step,
            title = R.string.onboarding_background_title,
            text = R.string.onboarding_background_text,
            illustration = { BackgroundSettings(uiState, onOpenBattery, onOpenAutostart) },
        ) {
            PrimaryButton(stringResource(R.string.onboarding_continue), { onEvent(UiEvent.NextClicked) })
        }
        Step.WIDGET -> StepPage(
            step = uiState.step,
            title = R.string.onboarding_widget_title,
            text = R.string.onboarding_widget_text,
            illustration = { WidgetIllustration() },
        ) {
            PrimaryButton(stringResource(R.string.onboarding_widget_add), onAddWidget)
            QuietButton(stringResource(R.string.onboarding_skip), { onEvent(UiEvent.Finished) })
        }
    }
}

@Composable
private fun StepPage(
    step: Step,
    @StringRes title: Int,
    @StringRes text: Int,
    illustration: @Composable () -> Unit,
    buttons: @Composable () -> Unit,
) {
    Scaffold { padding ->
        BoxWithConstraints(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = maxHeight)
                    .widthIn(max = 520.dp)
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Progress(step)
                Box(Modifier.fillMaxWidth().padding(vertical = 32.dp), contentAlignment = Alignment.Center) {
                    illustration()
                }
                Column {
                    Text(
                        stringResource(title),
                        fontSize = 32.sp,
                        lineHeight = 38.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.5).sp,
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        stringResource(text),
                        fontSize = 17.sp,
                        lineHeight = 25.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(28.dp))
                    buttons()
                }
            }
        }
    }
}

@Composable
private fun Progress(step: Step) {
    val steps = Step.entries.drop(1)
    Row(Modifier.fillMaxWidth().height(4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (step == Step.WELCOME) return@Row
        steps.forEach {
            val color = if (it <= step) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
            Box(Modifier.weight(1f).height(4.dp).background(color, CircleShape))
        }
    }
}

/** Shows exactly what to look for on the system screen that opens next. */
@Composable
private fun UsageIllustration() {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            stringResource(R.string.onboarding_usage_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Card {
            Row(
                modifier = Modifier.padding(18.dp).clearAndSetSemantics { },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OverlapMark(Modifier.width(36.dp))
                Spacer(Modifier.width(14.dp))
                Text(stringResource(R.string.app_name), fontSize = 18.sp, modifier = Modifier.weight(1f))
                Box(Modifier.size(52.dp, 32.dp).background(TabletBlue, CircleShape), Alignment.CenterEnd) {
                    Box(Modifier.padding(end = 4.dp).size(24.dp).background(Snow, CircleShape))
                }
            }
        }
    }
}

@Composable
private fun DriveIllustration() {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Screen(PhoneOchre, Modifier.size(58.dp, 104.dp))
        Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(32.dp))
        Icon(Icons.Rounded.Folder, contentDescription = null, modifier = Modifier.size(84.dp))
        Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(32.dp))
        Screen(TabletBlue, Modifier.size(78.dp, 110.dp))
    }
}

@Composable
private fun Screen(color: Color, modifier: Modifier) = Box(modifier.background(color, RoundedCornerShape(14.dp)))

@Composable
private fun BackgroundSettings(uiState: UiState, onOpenBattery: () -> Unit, onOpenAutostart: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SettingCard(
            title = stringResource(R.string.background_title),
            text = stringResource(R.string.background_text),
            isDone = uiState.isBatteryUnrestricted,
            action = stringResource(R.string.turn_on),
            onAction = onOpenBattery,
        )
        if (uiState.showAutostart) {
            SettingCard(
                title = stringResource(R.string.autostart_title),
                text = stringResource(R.string.autostart_text),
                isDone = uiState.isAutostartOpened,
                action = stringResource(R.string.turn_on),
                onAction = onOpenAutostart,
            )
        }
    }
}

@Composable
private fun WidgetIllustration() {
    Card {
        Column(
            modifier = Modifier.padding(20.dp).clearAndSetSemantics { },
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column {
                Text(stringResource(R.string.widget_today), color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(previewTodayUiState.combined, fontSize = 38.sp, fontWeight = FontWeight.Bold)
            }
            Row(Modifier.fillMaxWidth().height(10.dp)) {
                Box(Modifier.weight(0.5f).height(10.dp).background(PhoneOchre))
                Box(Modifier.weight(0.09f).height(10.dp).background(MaterialTheme.colorScheme.onSurface))
                Box(Modifier.weight(0.41f).height(10.dp).background(TabletBlue))
            }
        }
    }
}

@Composable
private fun Card(content: @Composable () -> Unit) = Surface(
    color = MaterialTheme.colorScheme.surfaceContainerLowest,
    shape = RoundedCornerShape(24.dp),
    modifier = Modifier.fillMaxWidth(),
    content = content,
)

@PreviewPhone
@Composable
internal fun OnboardingScreenPreview(
    @PreviewParameter(OnboardingPreviewConfigProvider::class) config: OnboardingPreviewConfig,
) {
    UsageSyncTheme { OnboardingScreenContent(config.uiState, {}, {}, {}, {}, {}, {}) }
}
