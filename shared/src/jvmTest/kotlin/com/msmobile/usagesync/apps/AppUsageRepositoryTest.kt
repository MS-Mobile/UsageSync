package com.msmobile.usagesync.apps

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
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Date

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

        assertEquals(listOf("youtube" to 50L, "chrome" to 10L), createRepository().today(listOf("bb")).map { it.app to it.time })
    }

    @Test
    fun `names come from this device, then the other device, then the package`() = runBlocking {
        val sessions = listOf("installed", "synced", "unknown").mapIndexed { index, app ->
            Session(app, day.start, day.start + 30 - index)
        }
        store.replaceRemoteDay("bb", day, sessions, mapOf("installed" to "Theirs", "synced" to "Synced"), "file", "md5")

        val names = createRepository(installed = "installed" to "Ours").today(listOf("bb")).map { it.name }
        assertEquals(listOf("Ours", "Synced", "unknown"), names)
    }

    @Test
    fun `top counts an app used on two devices at once only once`() = runBlocking {
        store.insert("aa", listOf(Session("youtube", day.start, day.start + 60), Session("maps", day.start + 60, day.start + 70)))
        store.insert("bb", listOf(Session("youtube", day.start + 40, day.start + 90), Session("camera", day.start + 65, day.start + 72)))

        val expected = TopApps(listOf(TopApps.AppTime("youtube", "youtube", 90)), otherTime = 12)
        assertEquals(expected, createRepository().top(listOf("aa", "bb"), count = 1))
    }

    @Test
    fun `the same app on a phone and a computer is one entry with one rank`() = runBlocking {
        val onPhone = listOf(Session("com.android.chrome", day.start, day.start + 60))
        val onComputer = listOf(Session("chrome.exe", day.start + 40, day.start + 90))
        store.replaceRemoteDay("phone", day, onPhone, mapOf("com.android.chrome" to "Chrome"), "file1", "md5")
        store.replaceRemoteDay("pc", day, onComputer, mapOf("chrome.exe" to "Google Chrome"), "file2", "md5")
        val repository = createRepository(installed = "com.android.chrome" to "Chrome")

        val used = repository.today(listOf("phone", "pc")).single()
        assertEquals(Triple("com.android.chrome", "Chrome", 90L), Triple(used.app, used.name, used.time))
        val top = repository.top(listOf("phone", "pc"), count = 3)
        assertEquals(listOf(0, 0), listOf("phone", "pc").map { top.rankOf(repository.slices(it).single().app) })
    }

    @Test
    fun `slices follow the day in order and join repeated use of an app`() = runBlocking {
        store.insert(
            "aa",
            listOf(
                Session("maps", day.start + 60, day.start + 70),
                Session("youtube", day.start + 10, day.start + 40),
                Session("youtube", day.start + 40, day.start + 60),
                Session("youtube", day.start + 80, day.start + 90),
            ),
        )
        val expected = listOf(
            AppSlice("youtube", "YouTube", Interval(day.start + 10, day.start + 60)),
            AppSlice("maps", "maps", Interval(day.start + 60, day.start + 70)),
            AppSlice("youtube", "YouTube", Interval(day.start + 80, day.start + 90)),
        )
        assertEquals(expected, createRepository(installed = "youtube" to "YouTube").slices("aa"))
    }

    private fun createRepository(installed: Pair<String, String>? = null): AppUsageRepository {
        val catalog = mock<AppCatalog> { installed?.let { (app, name) -> on { name(app) } doReturn name } }
        val time = mock<DateTimeProvider> {
            on { nowDate() } doReturn Date(day.start + 1_000)
            on { zoneId() } doReturn ZoneOffset.UTC
        }
        val dispatchers = DispatcherProvider(mainDispatcherRule.dispatcher, mainDispatcherRule.dispatcher)
        return AppUsageRepository(store, catalog, AppMatcher(), IntervalMerger(), time, dispatchers)
    }
}
