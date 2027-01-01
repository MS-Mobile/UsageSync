package com.msmobile.usagesync.usage

import javax.inject.Inject

/**
 * Pairs usage events, ordered by time, into sessions. [CLOCK_APPS] only count while the device is unlocked, because a
 * ringing alarm fills the lock screen with nobody using the device.
 */
class SessionBuilder @Inject constructor() {
    fun build(events: List<UsageEvent>, now: Long, ignoredApps: Set<String>): List<Session> {
        val run = Run()
        events.forEach(run::accept)
        return run.finish(now).filter { it.app !in ignoredApps }.sortedWith(compareBy({ it.start }, { it.app }))
    }

    private class Run {
        private val sessions = mutableListOf<Session>()
        private val startByApp = mutableMapOf<String, Long>()
        private val resumedByApp = mutableMapOf<String, MutableSet<String>>()

        /** Activities already paused whose STOPPED event has not arrived yet. */
        private val pendingStops = mutableMapOf<Pair<String, String>, Int>()
        private var previousTimestamp = 0L
        private var locked = false

        fun accept(event: UsageEvent) {
            val key = event.app to event.activity
            when (event.type) {
                UsageEventType.RESUMED -> {
                    if (!locked || event.app !in CLOCK_APPS) open(event.app, event.timestamp)
                    resumedByApp.getOrPut(event.app) { mutableSetOf() } += event.activity
                }
                UsageEventType.PAUSED -> {
                    pendingStops[key] = (pendingStops[key] ?: 0) + 1
                    leave(event)
                }
                UsageEventType.STOPPED -> {
                    val pending = pendingStops[key] ?: 0
                    if (pending > 0) pendingStops[key] = pending - 1 else leave(event)
                }
                UsageEventType.CLOSE_ALL -> closeAll(event.timestamp)
                UsageEventType.LOCKED -> {
                    locked = true
                    closeAll(event.timestamp)
                }
                UsageEventType.UNLOCKED -> {
                    locked = false
                    CLOCK_APPS.filter { it in resumedByApp }.forEach { open(it, event.timestamp) }
                }
                UsageEventType.STARTUP -> {
                    closeAll(previousTimestamp)
                    pendingStops.clear()
                }
                // Only moves previousTimestamp.
                UsageEventType.HEARTBEAT -> Unit
            }
            previousTimestamp = event.timestamp
        }

        fun finish(now: Long): List<Session> {
            startByApp.forEach { (app, start) -> add(Session(app, start, now, open = true)) }
            return sessions
        }

        private fun open(app: String, at: Long) {
            startByApp.putIfAbsent(app, at)
        }

        private fun leave(event: UsageEvent) {
            val resumed = resumedByApp[event.app] ?: return
            resumed -= event.activity
            if (resumed.isEmpty()) close(event.app, event.timestamp)
        }

        private fun closeAll(at: Long) = resumedByApp.keys.toList().forEach { close(it, at) }

        private fun close(app: String, at: Long) {
            resumedByApp -= app
            startByApp.remove(app)?.let { add(Session(app, it, at)) }
        }

        private fun add(session: Session) {
            if (session.end > session.start) sessions += session
        }
    }

    private companion object {
        /** Xiaomi and AOSP, Samsung, Google. */
        val CLOCK_APPS = setOf(
            "com.android.deskclock",
            "com.sec.android.app.clockpackage",
            "com.google.android.deskclock",
        )
    }
}
