package com.msmobile.usagesync.usage

import com.msmobile.usagesync.usage.UsageEventType.CLOSE_ALL
import com.msmobile.usagesync.usage.UsageEventType.PAUSED
import com.msmobile.usagesync.usage.UsageEventType.RESUMED
import com.msmobile.usagesync.usage.UsageEventType.STARTUP
import com.msmobile.usagesync.usage.UsageEventType.STOPPED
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
    fun `session still running is open until now`() = assertSessions(
        listOf(Session("a", 10, 1_000, open = true)),
        event(10, RESUMED, "a"),
    )

    @Test
    fun `ignored apps and unmatched closes give nothing`() = assertSessions(
        emptyList(),
        event(5, PAUSED, "a"), event(10, RESUMED, "launcher"), event(20, PAUSED, "launcher"),
    )

    private fun assertSessions(expected: List<Session>, vararg events: UsageEvent) =
        assertEquals(expected, SessionBuilder().build(events.toList(), now = 1_000, ignoredApps = setOf("launcher")))

    private fun event(at: Long, type: UsageEventType, app: String = "android", activity: String = "Main") =
        UsageEvent(at, type, app, activity)
}
