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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class TotalsWidgetContentTest {
    private val tall = DpSize(320.dp, TotalsWidget.TALL_HEIGHT)

    @Test
    fun `large size shows the total and both devices`() =
        check(tall, previewTodayUiState, listOf("3h 42m", "Phone", "2h 10m", "1h 52m", "14:10"), hidden = listOf("+1 more"))

    @Test
    fun `low height leaves out the update times`() =
        check(TotalsWidget.LARGE, previewTodayUiState, listOf("2h 10m"), hidden = listOf("14:10"))

    @Test
    fun `more devices than fit are counted`() {
        val devices = previewTodayUiState.devices
        val four = devices + devices[1].copy(name = "Old phone") + devices[1].copy(name = "TV")
        check(tall, previewTodayUiState.copy(devices = four), listOf("Phone", "Tablet", "+2 more"), hidden = listOf("Old phone", "TV"))
    }

    @Test
    fun `small size shows only the combined total`() =
        check(DpSize(110.dp, 60.dp), previewTodayUiState, listOf("3h 42m"), hidden = listOf("2h 10m"))

    @Test
    fun `device without data today says so`() {
        val devices = previewTodayUiState.devices.map { it.copy(total = null, isStale = true) }
        check(TotalsWidget.LARGE, previewTodayUiState.copy(devices = devices.takeLast(1)), listOf("No data today"))
    }

    @Test
    fun `usage access notice`() = checkNotice(TodayUiState.Notice.USAGE_ACCESS, "Allow usage access")

    @Test
    fun `Drive notice`() = checkNotice(TodayUiState.Notice.CONNECT_DRIVE, "Connect Google Drive")

    @Test
    fun `other device notice`() = checkNotice(TodayUiState.Notice.OTHER_DEVICE, "Set up your other device")

    private fun checkNotice(notice: TodayUiState.Notice, text: String) =
        check(TotalsWidget.LARGE, previewTodayUiState.copy(notice = notice), listOf("3h 42m", text))

    private fun check(size: DpSize, state: TodayUiState, shown: List<String>, hidden: List<String> = emptyList()) =
        runGlanceAppWidgetUnitTest {
            setContext(RuntimeEnvironment.getApplication())
            setAppWidgetSize(size)
            provideComposable { TotalsWidgetContent(state) }
            shown.forEach { onNode(hasText(it)).assertExists() }
            hidden.forEach { onNode(hasText(it)).assertDoesNotExist() }
        }
}
