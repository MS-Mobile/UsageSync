package com.msmobile.usagesync.widget

import android.app.Application
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.testing.unit.runGlanceAppWidgetUnitTest
import androidx.glance.testing.unit.hasContentDescription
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
    fun `a device that stopped sending is named`() {
        val devices = previewTodayUiState.devices.map { it.copy(isStale = it.name == "Tablet") }
        check(TotalsWidget.LARGE, previewTodayUiState.copy(devices = devices), listOf("Today · Tablet last sent 14:10"))
    }

    @Test
    fun `usage access notice`() = checkNotice(TodayUiState.Notice.USAGE_ACCESS, "Allow usage access")

    @Test
    fun `Drive notice`() = checkNotice(TodayUiState.Notice.CONNECT_DRIVE, "Connect Google Drive")

    @Test
    fun `first sync notice`() = checkNotice(TodayUiState.Notice.FIRST_SYNC, "First sync in progress…")

    @Test
    fun `other device notice`() = checkNotice(TodayUiState.Notice.OTHER_DEVICE, "Set up your other device")

    @Test
    fun `the refresh button shows progress while refreshing`() {
        checkRefreshButton(isRefreshing = false, shown = "Refresh", hidden = "Syncing…")
        checkRefreshButton(isRefreshing = true, shown = "Syncing…", hidden = "Refresh")
    }

    private fun checkRefreshButton(isRefreshing: Boolean, shown: String, hidden: String) =
        runGlanceAppWidgetUnitTest(timeout = 30.seconds) {
            setContext(RuntimeEnvironment.getApplication())
            setAppWidgetSize(TotalsWidget.LARGE)
            provideComposable { TotalsWidgetContent(previewTodayUiState, isRefreshing = isRefreshing) }
            onNode(hasContentDescription(shown)).assertExists()
            onNode(hasContentDescription(hidden)).assertDoesNotExist()
        }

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
