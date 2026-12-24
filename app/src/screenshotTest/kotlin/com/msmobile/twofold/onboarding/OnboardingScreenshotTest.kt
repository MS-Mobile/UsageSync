package com.msmobile.twofold.onboarding

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.android.tools.screenshot.PreviewTest
import com.msmobile.twofold.ui.theme.PreviewPhone

class OnboardingScreenshotTest {
    @PreviewTest
    @PreviewPhone
    @Composable
    internal fun OnboardingScreenPreviewTest(
        @PreviewParameter(OnboardingPreviewConfigProvider::class) config: OnboardingPreviewConfig,
    ) {
        OnboardingScreenPreview(config)
    }
}
