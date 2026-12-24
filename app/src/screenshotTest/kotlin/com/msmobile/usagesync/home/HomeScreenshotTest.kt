package com.msmobile.usagesync.home

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.android.tools.screenshot.PreviewTest
import com.msmobile.usagesync.ui.theme.PreviewPhone

class HomeScreenshotTest {
    @PreviewTest
    @PreviewPhone
    @Composable
    internal fun HomeScreenPreviewTest(
        @PreviewParameter(HomePreviewConfigProvider::class) config: HomePreviewConfig,
    ) {
        HomeScreenPreview(config)
    }
}
