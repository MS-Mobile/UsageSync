package com.msmobile.usagesync.usage

import com.msmobile.usagesync.usage.UsageEventType.CLOSE_ALL
import com.msmobile.usagesync.usage.UsageEventType.HEARTBEAT
import com.msmobile.usagesync.usage.UsageEventType.LOCKED
import com.msmobile.usagesync.usage.UsageEventType.PAUSED
import com.msmobile.usagesync.usage.UsageEventType.RESUMED
import com.msmobile.usagesync.usage.UsageEventType.STARTUP
import com.msmobile.usagesync.usage.UsageEventType.STOPPED
import com.msmobile.usagesync.usage.UsageEventType.UNLOCKED
import org.junit.Assert.assertEquals
import org.junit.Test

class SessionBuilderTest {
    @Test
    fun `switching apps gives two sessions`() = assertSessions(
        listOf(Session("a", 10, 20), Session("b", 21, 30)),
        event(10, RESUMED, "a"), event(20, PAUSED, "a"), event(21, RESUMED, "b"), event(22, STOPPED, "a"), event(30, PAUSED, "b"),
    )

    @Test
    fun `overlapping activities of one app are one session`() = assertSessions(
        listOf(Session("a", 10, 40)),
        event(10, RESUMED, "a", "One"), event(20, RESUMED, "a", "Two"), event(21, PAUSED, "a", "One"), event(40, PAUSED, "a", "Two"),
    )

    @Test
    fun `late stop of the same activity class does not close the new one`() = assertSessions(
        listOf(Session("a", 10, 20), Session("a", 21, 50)),
        event(10, RESUMED, "a"), event(20, PAUSED, "a"), event(21, RESUMED, "a"), event(22, STOPPED, "a"), event(50, PAUSED, "a"),
    )

    @Test
    fun `split screen keeps both sessions`() = assertSessions(
        listOf(Session("a", 10, 40), Session("b", 15, 30)),
        event(10, RESUMED, "a"), event(15, RESUMED, "b"), event(30, PAUSED, "b"), event(40, PAUSED, "a"),
    )

    @Test
    fun `screen off closes everything`() = assertSessions(
        listOf(Session("a", 10, 25), Session("b", 15, 25)),
        event(10, RESUMED, "a"), event(15, RESUMED, "b"), event(25, CLOSE_ALL), event(26, PAUSED, "a"),
    )

    @Test
    fun `stop without pause closes the session`() = assertSessions(
        listOf(Session("a", 10, 30)),
        event(10, RESUMED, "a"), event(30, STOPPED, "a"),
    )

    @Test
    fun `restart without shutdown closes at the last event before it`() = assertSessions(
        listOf(Session("a", 10, 40)),
        event(10, RESUMED, "a"), event(40, PAUSED, "x"), event(900, STARTUP),
    )

    @Test
    fun `after a crash the session ends at the last heartbeat`() = assertSessions(
        listOf(Session("a", 10, 60)),
        event(10, RESUMED, "a"), event(60, HEARTBEAT), event(500, STARTUP),
    )

    @Test
    fun `session still running is open until now`() = assertSessions(
        listOf(Session("a", 10, 1_000, open = true)),
        event(10, RESUMED, "a"),
    )

    @Test
    fun `ignored apps and unmatched closes give nothing`() = assertSessions(
        emptyList(),
        event(5, PAUSED, "a"), event(10, RESUMED, "launcher"), event(20, PAUSED, "launcher"),
    )

    @Test
    fun `alarm ringing on the lock screen is not usage`() = assertSessions(
        emptyList(),
        event(5, LOCKED), event(10, RESUMED, CLOCK, "Alarm"), event(40, PAUSED, CLOCK, "Alarm"), event(41, STOPPED, CLOCK, "Alarm"),
    )

    @Test
    fun `clock counts while unlocked`() = assertSessions(
        listOf(Session(CLOCK, 10, 20)),
        event(5, LOCKED), event(8, UNLOCKED), event(10, RESUMED, CLOCK), event(20, LOCKED), event(21, PAUSED, CLOCK),
    )

    @Test
    fun `clock showing at the unlock counts from there`() = assertSessions(
        listOf(Session(CLOCK, 12, 30)),
        event(5, LOCKED), event(10, RESUMED, CLOCK), event(12, UNLOCKED), event(30, PAUSED, CLOCK),
    )

    @Test
    fun `alarm that ended with the screen off does not start at the unlock`() = assertSessions(
        emptyList(),
        event(5, LOCKED), event(10, RESUMED, CLOCK), event(20, CLOSE_ALL), event(30, UNLOCKED),
    )

    @Test
    fun `other apps count on the lock screen`() = assertSessions(
        listOf(Session("camera", 10, 20)),
        event(5, LOCKED), event(10, RESUMED, "camera"), event(20, PAUSED, "camera"),
    )

    private fun assertSessions(expected: List<Session>, vararg events: UsageEvent) =
        assertEquals(expected, SessionBuilder().build(events.toList(), now = 1_000, ignoredApps = setOf("launcher")))

    private fun event(at: Long, type: UsageEventType, app: String = "android", activity: String = "Main") =
        UsageEvent(at, type, app, activity)

    private companion object {
        const val CLOCK = "com.android.deskclock"
    }
}
