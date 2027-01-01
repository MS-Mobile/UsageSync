package com.msmobile.usagesync.onboarding

import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.msmobile.usagesync.onboarding.OnboardingViewModel.Step

class OnboardingPreviewConfigProvider : PreviewParameterProvider<OnboardingPreviewConfig> {
    private val base = OnboardingViewModel.UiState(isBatteryUnrestricted = true, showAutostart = true)

    private val withoutSetup =
        base.copy(step = Step.DRIVE, steps = listOf(Step.WELCOME, Step.DRIVE, Step.WIDGET))

    override val values = Step.entries.asSequence().map { OnboardingPreviewConfig(it.name, base.copy(step = it)) } +
        OnboardingPreviewConfig("Nothing needs setup", withoutSetup)

    override fun getDisplayName(index: Int): String = values.elementAt(index).configName
}

/** One screenshot-test case of the onboarding. */
data class OnboardingPreviewConfig(val configName: String, val uiState: OnboardingViewModel.UiState)
