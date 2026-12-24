package com.msmobile.usagesync.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.android.tools.screenshot.PreviewTest
import com.msmobile.usagesync.ui.theme.PreviewPhoneTall

class SettingsScreenshotTest {
    @PreviewTest
    @PreviewPhoneTall
    @Composable
    internal fun SettingsScreenPreviewTest(
        @PreviewParameter(SettingsPreviewConfigProvider::class) config: SettingsPreviewConfig,
    ) {
        SettingsScreenPreview(config)
    }
}
