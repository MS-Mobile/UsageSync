package com.msmobile.usagesync.widget

import android.app.Application
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.testing.unit.runGlanceAppWidgetUnitTest
import androidx.glance.testing.unit.hasText
import com.msmobile.usagesync.today.TodayUiState
import com.msmobile.usagesync.today.previewTodayUiState
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import kotlin.time.Duration.Companion.seconds

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class TotalsWidgetContentTest {
    @Test
    fun `large size shows the total, the top apps and the rest`() =
        check(TotalsWidget.LARGE, previewTodayUiState, listOf("3h 42m", "Today", "YouTube", "1h 20m", "WhatsApp", "Other apps"))

    @Test
    fun `an odd number of apps still fits the two columns`() =
        check(TotalsWidget.LARGE, previewTodayUiState.copy(topApps = previewTodayUiState.topApps.take(1)), listOf("YouTube"))

    @Test
    fun `small size shows only the combined total`() =
        check(DpSize(110.dp, 60.dp), previewTodayUiState, listOf("3h 42m"), hidden = listOf("YouTube"))

    @Test
    fun `a silent device is named and the apps stay`() {
        val devices = previewTodayUiState.devices.map {
            if (it.name == "Tablet") it.copy(silence = TodayUiState.Silence("20/12")) else it
        }
        val state = previewTodayUiState.copy(devices = devices, notice = TodayUiState.Notice.SILENT_DEVICE)
        check(TotalsWidget.LARGE, state, listOf("Today · Open UsageSync on Tablet", "YouTube"))
    }

    @Test
    fun `usage access notice`() = checkNotice(TodayUiState.Notice.USAGE_ACCESS, "Allow usage access")

    @Test
    fun `Drive notice`() = checkNotice(TodayUiState.Notice.CONNECT_DRIVE, "Connect Google Drive")

    @Test
    fun `Drive full notice`() = checkNotice(TodayUiState.Notice.DRIVE_FULL, "Google Drive is full")

    @Test
    fun `update notice`() = checkNotice(TodayUiState.Notice.UPDATE_REQUIRED, "Update UsageSync on this device")

    @Test
    fun `first sync notice`() = checkNotice(TodayUiState.Notice.FIRST_SYNC, "First sync in progress…")

    @Test
    fun `other device notice`() = checkNotice(TodayUiState.Notice.OTHER_DEVICE, "Set up your other device")

    private fun checkNotice(notice: TodayUiState.Notice, text: String) =
        check(TotalsWidget.LARGE, previewTodayUiState.copy(notice = notice), listOf("3h 42m", text))

    private fun check(size: DpSize, state: TodayUiState, shown: List<String>, hidden: List<String> = emptyList()) =
        // The first test also loads Robolectric, which can take longer than the default timeout on a busy machine.
        runGlanceAppWidgetUnitTest(timeout = 30.seconds) {
            setContext(RuntimeEnvironment.getApplication())
            setAppWidgetSize(size)
            provideComposable { TotalsWidgetContent(state) }
            shown.forEach { onNode(hasText(it)).assertExists() }
            hidden.forEach { onNode(hasText(it)).assertDoesNotExist() }
        }
}
