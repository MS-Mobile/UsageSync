package com.msmobile.usagesync.usage

import com.msmobile.usagesync.storage.SessionStore
import javax.inject.Inject

class UsageCollector @Inject constructor(
    private val source: UsageEventSource,
    private val builder: SessionBuilder,
    private val store: SessionStore,
) {
    /** Returns false, changing nothing, when usage could not be read. */
    suspend fun collect(deviceId: String, now: Long): Boolean {
        val openBefore = store.openSessions(deviceId)
        val knownStart = openBefore.minOfOrNull { it.start } ?: store.state().lastEventAt
        val events = eventsWithLockState(knownStart ?: 0L, now) ?: return false
        // First run: replace only the period Android still remembers, keeping restored history.
        val from = knownStart ?: events.firstOrNull()?.timestamp ?: now

        // Android may have dropped the event that opened a session: keep what was recorded.
        val orphaned = openBefore
            .filter { open ->
                events.none { it.timestamp == open.start && it.opens(open.app) }
            }
            .map { it.copy(open = false) }

        // Stored apps are checked too, so a change in what is ignored also corrects the history.
        val ignoredApps = source.ignoredApps(store.apps(deviceId) + events.map { it.app })
        val sessions = orphaned + builder.build(events, now, ignoredApps).filter { it.start >= from }
        store.saveCollected(deviceId, from, sessions, ignoredApps) { state ->
            state.copy(
                lastEventAt = events.lastOrNull()?.timestamp ?: state.lastEventAt,
                collectedAt = now,
                dirtyFrom = minOf(state.dirtyFrom ?: from, from),
            )
        }
        return true
    }

    /** Also reads events from before [from], far enough back to know whether the device was locked at that point. */
    private suspend fun eventsWithLockState(from: Long, now: Long): List<UsageEvent>? {
        val recent = source.events((from - DAY_MS).coerceAtLeast(0L), now) ?: return null
        val knowsLockState = recent.any { it.timestamp < from && it.type in LOCK_CHANGES }
        return if (knowsLockState) recent else source.events((from - WEEK_MS).coerceAtLeast(0L), now)
    }

    /** A clock app that was already showing on the lock screen starts to count at the unlock. */
    private fun UsageEvent.opens(openApp: String) =
        type == UsageEventType.UNLOCKED || (type == UsageEventType.RESUMED && app == openApp)

    private companion object {
        const val DAY_MS = 24 * 60 * 60 * 1000L
        const val WEEK_MS = 7 * DAY_MS
        val LOCK_CHANGES = setOf(UsageEventType.LOCKED, UsageEventType.UNLOCKED)
    }
}
