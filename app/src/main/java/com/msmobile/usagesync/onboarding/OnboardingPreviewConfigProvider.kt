package com.msmobile.usagesync.onboarding

import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.msmobile.usagesync.onboarding.OnboardingViewModel.Step

internal class OnboardingPreviewConfigProvider : PreviewParameterProvider<OnboardingPreviewConfig> {
    private val base = OnboardingViewModel.UiState(isBatteryUnrestricted = true, showAutostart = true)

    override val values = Step.entries.asSequence().map { OnboardingPreviewConfig(it.name, base.copy(step = it)) }

    override fun getDisplayName(index: Int): String = values.elementAt(index).configName
}

/** One screenshot-test case of the onboarding. */
internal data class OnboardingPreviewConfig(val configName: String, val uiState: OnboardingViewModel.UiState)
