package com.msmobile.usagesync.usage

import android.app.Application
import com.msmobile.usagesync.storage.testStore
import com.msmobile.usagesync.totals.Interval
import com.msmobile.usagesync.usage.UsageEventType.LOCKED
import com.msmobile.usagesync.usage.UsageEventType.PAUSED
import com.msmobile.usagesync.usage.UsageEventType.RESUMED
import com.msmobile.usagesync.usage.UsageEventType.UNLOCKED
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class UsageCollectorTest {
    private val store = testStore()
    private val source = FakeSource()
    private val collector = UsageCollector(source, SessionBuilder(), store)

    @Test
    fun `open session is extended and then closed by later runs`() = runBlocking {
        source.log += event(10, RESUMED)
        collector.collect("me", 50)
        assertEquals(listOf(Session("a", 10, 50, open = true)), stored())

        collector.collect("me", 80)
        assertEquals(listOf(Session("a", 10, 80, open = true)), stored())

        source.log += event(90, PAUSED)
        collector.collect("me", 100)
        assertEquals(listOf(Session("a", 10, 90)), stored())
    }

    @Test
    fun `repeating a run changes nothing`() = runBlocking {
        source.log += listOf(event(10, RESUMED), event(20, PAUSED))
        collector.collect("me", 50)
        collector.collect("me", 50)
        assertEquals(listOf(Session("a", 10, 20)), stored())
    }

    @Test
    fun `unavailable events leave the state untouched`() = runBlocking {
        source.available = false
        assertFalse(collector.collect("me", 50))
        assertNull(store.state().collectedAt)
    }

    @Test
    fun `open session survives when Android has dropped its events`() = runBlocking {
        source.log += event(10, RESUMED)
        collector.collect("me", 50)
        source.log.clear()
        collector.collect("me", 900)
        assertEquals(listOf(Session("a", 10, 50)), stored())
    }

    @Test
    fun `first run keeps history restored from before the first event`() = runBlocking {
        store.insert("me", listOf(Session("old", 1, 5)))
        source.log += listOf(event(10, RESUMED), event(20, PAUSED))
        collector.collect("me", 50)
        assertEquals(listOf(Session("old", 1, 5), Session("a", 10, 20)), stored())
    }

    @Test
    fun `ignored apps leave the history, and those days are uploaded again`() = runBlocking {
        store.insert("me", listOf(Session("system", 1, 5), Session("old", 2, 6)))
        store.insert("other", listOf(Session("system", 1, 5)))
        source.ignored = setOf("system")
        source.log += listOf(event(10, RESUMED), event(20, PAUSED))
        collector.collect("me", 50)

        assertEquals(listOf(Session("old", 2, 6), Session("a", 10, 20)), stored())
        assertEquals(listOf(Session("system", 1, 5)), store.sessions("other", Interval(0, 10_000)))
        assertEquals(1L, store.state().dirtyFrom)
    }

    @Test
    fun `alarm is not usage when the device was locked days before the last run`() = runBlocking {
        val day = 24 * 60 * 60 * 1000L
        source.log += listOf(event(10, LOCKED), event(3 * day, RESUMED), event(3 * day + 5, PAUSED))
        collector.collect("me", 3 * day + 10)
        source.log += listOf(event(4 * day, RESUMED, CLOCK), event(4 * day + 500, PAUSED, CLOCK))
        collector.collect("me", 4 * day + 1_000)
        assertEquals(listOf(Session("a", 3 * day, 3 * day + 5)), store.sessions("me", Interval(0, 5 * day)))
    }

    @Test
    fun `clock opened by the unlock is extended by later runs`() = runBlocking {
        source.log += listOf(event(5, LOCKED), event(10, RESUMED, CLOCK), event(12, UNLOCKED))
        collector.collect("me", 50)
        source.log += event(90, PAUSED, CLOCK)
        collector.collect("me", 100)
        assertEquals(listOf(Session(CLOCK, 12, 90)), stored())
    }

    private suspend fun stored() = store.sessions("me", Interval(0, 10_000))

    private fun event(at: Long, type: UsageEventType, app: String = "a") = UsageEvent(at, type, app, "Main")

    private companion object {
        const val CLOCK = "com.android.deskclock"
    }

    private class FakeSource : UsageEventSource {
        val log = mutableListOf<UsageEvent>()
        var available = true
        var ignored = emptySet<String>()

        override suspend fun events(from: Long, until: Long) =
            if (available) log.filter { it.timestamp in from until until } else null

        override fun ignoredApps(apps: Set<String>) = apps.filterTo(mutableSetOf()) { it in ignored }
    }
}
