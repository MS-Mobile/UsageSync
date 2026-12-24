package com.msmobile.twofold.home

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.android.tools.screenshot.PreviewTest
import com.msmobile.twofold.ui.theme.PreviewPhone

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
