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
        val events = source.events(knownStart ?: 0L, now) ?: return false
        // First run: replace only the period Android still remembers, keeping restored history.
        val from = knownStart ?: events.firstOrNull()?.timestamp ?: now

        // Android may have dropped the event that opened a session: keep what was recorded.
        val orphaned = openBefore
            .filter { open ->
                events.none { it.type == UsageEventType.RESUMED && it.app == open.app && it.timestamp == open.start }
            }
            .map { it.copy(open = false) }

        val sessions = orphaned + builder.build(events, now, source.ignoredApps())
        store.saveCollected(deviceId, from, sessions) { state ->
            state.copy(
                lastEventAt = events.lastOrNull()?.timestamp ?: state.lastEventAt,
                collectedAt = now,
                dirtyFrom = minOf(state.dirtyFrom ?: from, from),
            )
        }
        return true
    }
}
