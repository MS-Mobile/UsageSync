package com.msmobile.usagesync.widget

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.android.tools.screenshot.PreviewTest
import com.msmobile.usagesync.ui.theme.PreviewPhone

class TotalsWidgetScreenshotTest {
    @PreviewTest
    @PreviewPhone
    @Composable
    internal fun TotalsWidgetPreviewTest(
        @PreviewParameter(TotalsWidgetPreviewConfigProvider::class) config: TotalsWidgetPreviewConfig,
    ) {
        TotalsWidgetPreview(config)
    }
}
