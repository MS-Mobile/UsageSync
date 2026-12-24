package com.msmobile.usagesync.apps

import android.app.Application
import com.msmobile.usagesync.storage.testStore
import com.msmobile.usagesync.totals.DayRange
import com.msmobile.usagesync.totals.Interval
import com.msmobile.usagesync.totals.IntervalMerger
import com.msmobile.usagesync.usage.Session
import com.msmobile.usagesync.util.DateTimeProvider
import com.msmobile.usagesync.util.DispatcherProvider
import com.msmobile.usagesync.util.MainDispatcherRule
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Date

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class AppUsageRepositoryTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val day = DayRange.utc(LocalDate.of(2026, 12, 24))
    private val store = testStore()

    @Test
    fun `today adds up each app, clipped to the day and most used first`() = runBlocking {
        store.insert(
            "bb",
            listOf(
                Session("chrome", day.start - 100, day.start + 10),
                Session("youtube", day.start + 10, day.start + 40),
                Session("youtube", day.start + 30, day.start + 60),
            ),
        )
        store.insert("aa", listOf(Session("camera", day.start, day.start + 500)))

        assertEquals(listOf("youtube" to 50L, "chrome" to 10L), createRepository().today("bb").map { it.app to it.time })
    }

    @Test
    fun `names come from this device, then the other device, then the package`() = runBlocking {
        val sessions = listOf("installed", "synced", "unknown").mapIndexed { index, app ->
            Session(app, day.start, day.start + 30 - index)
        }
        store.replaceRemoteDay("bb", day, sessions, mapOf("installed" to "Theirs", "synced" to "Synced"), "file", "md5")

        val names = createRepository(installed = "installed" to "Ours").today("bb").map { it.name }
        assertEquals(listOf("Ours", "Synced", "unknown"), names)
    }

    private fun createRepository(installed: Pair<String, String>? = null): AppUsageRepository {
        val catalog = mock<AppCatalog> { installed?.let { (app, name) -> on { name(app) } doReturn name } }
        val time = mock<DateTimeProvider> {
            on { nowDate() } doReturn Date(day.start + 1_000)
            on { zoneId() } doReturn ZoneOffset.UTC
        }
        val dispatchers = DispatcherProvider(mainDispatcherRule.dispatcher, mainDispatcherRule.dispatcher)
        return AppUsageRepository(store, catalog, IntervalMerger(), time, dispatchers)
    }
}
