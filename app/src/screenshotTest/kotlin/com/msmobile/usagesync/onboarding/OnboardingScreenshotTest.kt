package com.msmobile.usagesync.onboarding

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.android.tools.screenshot.PreviewTest
import com.msmobile.usagesync.ui.theme.PreviewPhone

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
