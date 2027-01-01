package com.msmobile.usagesync.usage

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.msmobile.usagesync.apps.SeenApp
import com.msmobile.usagesync.apps.SeenAppCatalog
import com.msmobile.usagesync.usage.UsageSignal.DisplayOff
import com.msmobile.usagesync.usage.UsageSignal.DisplayOn
import com.msmobile.usagesync.usage.UsageSignal.ForegroundChanged
import com.msmobile.usagesync.usage.UsageSignal.Locked
import com.msmobile.usagesync.usage.UsageSignal.Tick
import com.msmobile.usagesync.usage.UsageSignal.Unlocked
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

/** Checks the sessions that result, because that is what the rest of the app sees. */
class UsageRecorderTest {
    private val dao = Room.inMemoryDatabaseBuilder<RecorderDatabase>()
        .setDriver(BundledSQLiteDriver())
        .build()
        .recorderDao()
    private val recorder = createRecorder()

    @Test
    fun `switching windows gives one session per app`() = assertSessions(
        listOf(Session("a.exe", 10, 20), Session("b.exe", 20, 30)),
        ForegroundChanged(10, A), ForegroundChanged(20, B), ForegroundChanged(30, null),
    )

    @Test
    fun `another window of the same app continues its session`() = assertSessions(
        listOf(Session("a.exe", 10, 30)),
        ForegroundChanged(10, A), ForegroundChanged(20, A), ForegroundChanged(30, null),
    )

    @Test
    fun `locked time does not count`() = assertSessions(
        listOf(Session("a.exe", 10, 20), Session("a.exe", 40, 50)),
        ForegroundChanged(10, A), Locked(20), ForegroundChanged(21, null), ForegroundChanged(39, A), Unlocked(40),
        ForegroundChanged(50, null),
    )

    @Test
    fun `display off time does not count`() = assertSessions(
        listOf(Session("a.exe", 10, 20), Session("a.exe", 40, 50)),
        ForegroundChanged(10, A), DisplayOff(20), DisplayOn(40), ForegroundChanged(50, null),
    )

    @Test
    fun `display on while still locked does not count`() = assertSessions(
        listOf(Session("a.exe", 10, 20), Session("a.exe", 60, 70)),
        ForegroundChanged(10, A), Locked(20), DisplayOff(30), DisplayOn(40), Unlocked(60), ForegroundChanged(70, null),
    )

    @Test
    fun `sleep ends the session at the last heartbeat`() = assertSessions(
        listOf(Session("a.exe", 10, 60_000), Session("a.exe", HOUR, HOUR + 5)),
        ForegroundChanged(10, A), inUse(60_000), inUse(HOUR), ForegroundChanged(HOUR + 5, null),
    )

    @Test
    fun `a killed app loses only the time since the last heartbeat`() = runBlocking {
        recorder.start(0)
        listOf(ForegroundChanged(10, A), inUse(60_000), inUse(120_000)).forEach { recorder.accept(it) }
        val restarted = createRecorder()
        restarted.start(HOUR)
        restarted.accept(ForegroundChanged(HOUR + 1, B))
        restarted.accept(ForegroundChanged(HOUR + 9, null))
        assertEquals(listOf(Session("a.exe", 10, 120_000), Session("b.exe", HOUR + 1, HOUR + 9)), sessions())
    }

    @Test
    fun `heartbeats take one row`() = runBlocking {
        recorder.start(0)
        listOf(ForegroundChanged(10, A), inUse(60_000), inUse(120_000), inUse(180_000)).forEach { recorder.accept(it) }
        assertEquals(1, dao.events(0, HOUR).count { it.type == UsageEventType.HEARTBEAT })
    }

    @Test
    fun `counting stops 5 minutes after the last input`() = assertSessions(
        listOf(Session("a.exe", 10, 5 * MINUTE + 10), Session("a.exe", 20 * MINUTE, 21 * MINUTE)),
        ForegroundChanged(10, A), *unused(1..19, lastInput = 10), inUse(20 * MINUTE),
        ForegroundChanged(21 * MINUTE, null),
    )

    @Test
    fun `a video counts without input`() = assertSessions(
        listOf(Session("a.exe", 10, 20 * MINUTE)),
        ForegroundChanged(10, A), *unused(1..19, lastInput = 10, isDisplayKeptOn = true),
        ForegroundChanged(20 * MINUTE, null),
    )

    @Test
    fun `after a video ends without input counting stops at once`() = assertSessions(
        listOf(Session("a.exe", 10, 10 * MINUTE)),
        ForegroundChanged(10, A), *unused(1..10, lastInput = 10, isDisplayKeptOn = true),
        *unused(11..19, lastInput = 10),
    )

    @Test
    fun `an app that opens while nobody is there does not count`() = assertSessions(
        listOf(Session("a.exe", 10, 5 * MINUTE + 10), Session("b.exe", 12 * MINUTE, 13 * MINUTE)),
        ForegroundChanged(10, A), *unused(1..10, lastInput = 10), ForegroundChanged(10 * MINUTE + 1, B),
        *unused(11..11, lastInput = 10), inUse(12 * MINUTE), ForegroundChanged(13 * MINUTE, null),
    )

    @Test
    fun `waking up without input does not count`() = assertSessions(
        listOf(Session("a.exe", 10, MINUTE)),
        ForegroundChanged(10, A), inUse(MINUTE), *unused(60..65, lastInput = MINUTE),
    )

    private fun inUse(at: Long) = Tick(at, lastInput = at, isDisplayKeptOn = false)

    /** One tick at each of [minutes]. */
    private fun unused(minutes: IntRange, lastInput: Long, isDisplayKeptOn: Boolean = false): Array<UsageSignal> =
        minutes.map { Tick(it * MINUTE, lastInput, isDisplayKeptOn) }.toTypedArray()

    private fun createRecorder() = UsageRecorder(dao, SeenAppCatalog(dao))

    private fun assertSessions(expected: List<Session>, vararg signals: UsageSignal) = runBlocking {
        recorder.start(0)
        signals.forEach { recorder.accept(it) }
        assertEquals(expected, sessions())
    }

    private suspend fun sessions(): List<Session> =
        SessionBuilder().build(RecordedUsageEventSource(dao, NoMonitor).events(0, 2 * HOUR), 2 * HOUR, emptySet())

    private object NoMonitor : UsageMonitor {
        override val systemApps = emptySet<String>()
        override fun currentApp() = null
        override fun lastInput() = 0L
        override fun isDisplayKeptOn() = false
        override fun start(onSignal: (UsageSignal) -> Unit) = Unit
    }

    private companion object {
        const val MINUTE = 60 * 1000L
        const val HOUR = 60 * MINUTE
        val A = SeenApp("a.exe", "A", "C:\\a.exe")
        val B = SeenApp("b.exe", "B", "C:\\b.exe")
    }
}
