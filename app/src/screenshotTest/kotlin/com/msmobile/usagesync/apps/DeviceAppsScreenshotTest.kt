package com.msmobile.usagesync.apps

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.android.tools.screenshot.PreviewTest
import com.msmobile.usagesync.ui.theme.PreviewPhone

class DeviceAppsScreenshotTest {
    @PreviewTest
    @PreviewPhone
    @Composable
    internal fun DeviceAppsScreenPreviewTest(
        @PreviewParameter(DeviceAppsPreviewConfigProvider::class) config: DeviceAppsPreviewConfig,
    ) {
        DeviceAppsScreenPreview(config)
    }
}
