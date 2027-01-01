package com.msmobile.usagesync.onboarding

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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.msmobile.usagesync.drive.rememberDriveConnect
import com.msmobile.usagesync.onboarding.OnboardingViewModel.Step
import com.msmobile.usagesync.onboarding.OnboardingViewModel.UiEvent
import com.msmobile.usagesync.onboarding.OnboardingViewModel.UiEventState
import com.msmobile.usagesync.onboarding.OnboardingViewModel.UiState
import com.msmobile.usagesync.platform.LocalPlatform
import com.msmobile.usagesync.platform.PlatformBackHandler
import com.msmobile.usagesync.platform.SystemPage
import com.msmobile.usagesync.resources.Res
import com.msmobile.usagesync.resources.app_name
import com.msmobile.usagesync.resources.autostart_text
import com.msmobile.usagesync.resources.autostart_title
import com.msmobile.usagesync.resources.background_text
import com.msmobile.usagesync.resources.background_title
import com.msmobile.usagesync.resources.onboarding_background_text
import com.msmobile.usagesync.resources.onboarding_background_title
import com.msmobile.usagesync.resources.onboarding_continue
import com.msmobile.usagesync.resources.onboarding_drive_connect
import com.msmobile.usagesync.resources.onboarding_drive_text
import com.msmobile.usagesync.resources.onboarding_drive_title
import com.msmobile.usagesync.resources.onboarding_illustration
import com.msmobile.usagesync.resources.onboarding_not_now
import com.msmobile.usagesync.resources.onboarding_open_settings
import com.msmobile.usagesync.resources.onboarding_skip
import com.msmobile.usagesync.resources.onboarding_start
import com.msmobile.usagesync.resources.onboarding_usage_hint
import com.msmobile.usagesync.resources.onboarding_usage_text
import com.msmobile.usagesync.resources.onboarding_usage_title
import com.msmobile.usagesync.resources.onboarding_welcome_text
import com.msmobile.usagesync.resources.onboarding_welcome_title
import com.msmobile.usagesync.resources.onboarding_widget_add
import com.msmobile.usagesync.resources.onboarding_widget_text
import com.msmobile.usagesync.resources.onboarding_widget_title
import com.msmobile.usagesync.resources.turn_on
import com.msmobile.usagesync.sharedViewModel
import com.msmobile.usagesync.today.previewTodayUiState
import com.msmobile.usagesync.ui.theme.PhoneOchre
import com.msmobile.usagesync.ui.theme.Snow
import com.msmobile.usagesync.ui.theme.TabletBlue
import com.msmobile.usagesync.ui.theme.UsageSyncTheme
import com.msmobile.usagesync.ui.views.OverlapMark
import com.msmobile.usagesync.ui.views.PrimaryButton
import com.msmobile.usagesync.ui.views.QuietButton
import com.msmobile.usagesync.ui.views.SettingCard
import com.msmobile.usagesync.widget.TotalsWidgetContent
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun OnboardingScreen(onFinished: () -> Unit, viewModel: OnboardingViewModel = sharedViewModel { onboarding() }) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val platform = LocalPlatform.current
    val scope = rememberCoroutineScope()
    val connectDrive = rememberDriveConnect(onConnected = { viewModel.onEvent(UiEvent.DriveConnected) })

    LifecycleResumeEffect(viewModel) {
        viewModel.onEvent(UiEvent.Resumed)
        onPauseOrDispose { }
    }
    LaunchedEffect(uiState.eventState) {
        if (uiState.eventState == UiEventState.Finished) onFinished()
    }
    PlatformBackHandler(enabled = uiState.step != Step.WELCOME) { viewModel.onEvent(UiEvent.BackClicked) }

    OnboardingScreenContent(
        uiState = uiState,
        onEvent = viewModel::onEvent,
        onOpenUsageAccess = { platform.open(SystemPage.USAGE_ACCESS) },
        onConnectDrive = connectDrive,
        onOpenBattery = { platform.open(SystemPage.BATTERY) },
        onOpenAutostart = {
            platform.open(SystemPage.AUTOSTART)
            viewModel.onEvent(UiEvent.AutostartOpened)
        },
        onAddWidget = {
            scope.launch {
                platform.addWidget()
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
            uiState = uiState,
            title = Res.string.onboarding_welcome_title,
            text = Res.string.onboarding_welcome_text,
            illustration = {
                val description = stringResource(Res.string.onboarding_illustration)
                OverlapMark(Modifier.width(220.dp).semantics { contentDescription = description })
            },
        ) {
            PrimaryButton(stringResource(Res.string.onboarding_start), { onEvent(UiEvent.NextClicked) })
        }
        Step.USAGE -> StepPage(
            uiState = uiState,
            title = Res.string.onboarding_usage_title,
            text = Res.string.onboarding_usage_text,
            illustration = { UsageIllustration() },
        ) {
            PrimaryButton(stringResource(Res.string.onboarding_open_settings), onOpenUsageAccess)
        }
        Step.DRIVE -> StepPage(
            uiState = uiState,
            title = Res.string.onboarding_drive_title,
            text = Res.string.onboarding_drive_text,
            illustration = { DriveIllustration() },
        ) {
            PrimaryButton(stringResource(Res.string.onboarding_drive_connect), onConnectDrive)
            QuietButton(stringResource(Res.string.onboarding_not_now), { onEvent(UiEvent.NextClicked) })
        }
        Step.BACKGROUND -> StepPage(
            uiState = uiState,
            title = Res.string.onboarding_background_title,
            text = Res.string.onboarding_background_text,
            illustration = { BackgroundSettings(uiState, onOpenBattery, onOpenAutostart) },
        ) {
            PrimaryButton(stringResource(Res.string.onboarding_continue), { onEvent(UiEvent.NextClicked) })
        }
        Step.WIDGET -> StepPage(
            uiState = uiState,
            title = Res.string.onboarding_widget_title,
            text = Res.string.onboarding_widget_text,
            illustration = { WidgetIllustration() },
        ) {
            PrimaryButton(stringResource(Res.string.onboarding_widget_add), onAddWidget)
            QuietButton(stringResource(Res.string.onboarding_skip), { onEvent(UiEvent.Finished) })
        }
    }
}

@Composable
private fun StepPage(
    uiState: UiState,
    title: StringResource,
    text: StringResource,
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
                Progress(uiState.step, uiState.steps)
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
private fun Progress(step: Step, steps: List<Step>) {
    Row(Modifier.fillMaxWidth().height(4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (step == Step.WELCOME) return@Row
        steps.drop(1).forEach {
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
            stringResource(Res.string.onboarding_usage_hint),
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
                Text(stringResource(Res.string.app_name), fontSize = 18.sp, modifier = Modifier.weight(1f))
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
            title = stringResource(Res.string.background_title),
            text = stringResource(Res.string.background_text),
            isDone = uiState.isBatteryUnrestricted,
            action = stringResource(Res.string.turn_on),
            onAction = onOpenBattery,
        )
        if (uiState.showAutostart) {
            SettingCard(
                title = stringResource(Res.string.autostart_title),
                text = stringResource(Res.string.autostart_text),
                isDone = uiState.isAutostartOpened,
                action = stringResource(Res.string.turn_on),
                onAction = onOpenAutostart,
            )
        }
    }
}

@Composable
private fun WidgetIllustration() {
    val size = DpSize(300.dp, 160.dp)
    Box(Modifier.size(size).clearAndSetSemantics { }) { TotalsWidgetContent(previewTodayUiState, size) }
}

@Composable
private fun Card(content: @Composable () -> Unit) = Surface(
    color = MaterialTheme.colorScheme.surfaceContainerLowest,
    shape = RoundedCornerShape(24.dp),
    modifier = Modifier.fillMaxWidth(),
    content = content,
)

@Preview
@Composable
fun OnboardingScreenPreview(
    @PreviewParameter(OnboardingPreviewConfigProvider::class) config: OnboardingPreviewConfig,
) {
    UsageSyncTheme { OnboardingScreenContent(config.uiState, {}, {}, {}, {}, {}, {}) }
}
