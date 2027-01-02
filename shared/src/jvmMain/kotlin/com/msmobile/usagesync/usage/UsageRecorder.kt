package com.msmobile.usagesync.usage

import com.msmobile.usagesync.apps.SeenApp
import com.msmobile.usagesync.apps.SeenAppCatalog
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Writes what Windows reports as the same events Android records. Time counts while the display is on, the session is
 * unlocked and somebody is there. Must be called from one coroutine at a time.
 */
@Singleton
class UsageRecorder @Inject constructor(
    private val dao: RecorderDao,
    private val catalog: SeenAppCatalog,
) {
    private var foreground: String? = null
    private var isLocked = false
    private var isDisplayOff = false
    private var isIdle = false
    private var lastSeen = 0L
    private val isCounting get() = !isLocked && !isDisplayOff && !isIdle

    /** STARTUP ends whatever an earlier run left open, at its last heartbeat. */
    suspend fun start(at: Long) {
        dao.deleteEventsBefore(at - RETENTION_MS)
        write(UsageEventType.STARTUP, at)
        lastSeen = at
    }

    suspend fun accept(signal: UsageSignal) {
        if (signal.at - lastSeen > SLEEP_GAP_MS) {
            write(UsageEventType.STARTUP, signal.at)
            resume(signal.at)
            lastSeen = signal.at
        }
        val previous = lastSeen
        lastSeen = signal.at
        when (signal) {
            is UsageSignal.ForegroundChanged -> onForegroundChanged(signal.app, signal.at)
            is UsageSignal.Locked -> {
                isLocked = true
                write(UsageEventType.LOCKED, signal.at)
            }
            is UsageSignal.Unlocked -> {
                isLocked = false
                write(UsageEventType.UNLOCKED, signal.at)
                resume(signal.at)
            }
            is UsageSignal.DisplayOff -> {
                isDisplayOff = true
                write(UsageEventType.CLOSE_ALL, signal.at)
            }
            is UsageSignal.DisplayOn -> {
                // Windows also reports the current state right after registering.
                if (!isDisplayOff) return
                isDisplayOff = false
                resume(signal.at)
            }
            is UsageSignal.Tick -> onTick(signal, previous)
        }
    }

    private suspend fun onTick(tick: UsageSignal.Tick, previous: Long) {
        val idleFrom = tick.lastInput + IDLE_LIMIT_MS
        val wasCounting = isCounting
        isIdle = tick.at > idleFrom && !tick.isDisplayKeptOn
        when {
            // Never before the previous signal: until then a video may have kept the display on.
            wasCounting && isIdle -> write(UsageEventType.CLOSE_ALL, maxOf(idleFrom, previous))
            !wasCounting && isCounting -> resume(tick.at)
            isCounting && foreground != null && dao.moveHeartbeat(tick.at) == 0 ->
                write(UsageEventType.HEARTBEAT, tick.at)
        }
    }

    private suspend fun onForegroundChanged(app: SeenApp?, at: Long) {
        if (app?.app == foreground) return
        app?.let { catalog.remember(it) }
        if (isCounting) foreground?.let { write(UsageEventType.PAUSED, at, it) }
        foreground = app?.app
        resume(at)
    }

    private suspend fun resume(at: Long) {
        if (isCounting) foreground?.let { write(UsageEventType.RESUMED, at, it) }
    }

    private suspend fun write(type: UsageEventType, at: Long, app: String = "") =
        dao.insert(RecordedEventEntity(timestamp = at, type = type, app = app))

    private companion object {
        const val DAY_MS = 24 * 60 * 60 * 1000L

        /** The collector reads up to a week back. */
        const val RETENTION_MS = 30 * DAY_MS

        const val IDLE_LIMIT_MS = 5 * 60 * 1000L

        /** Ticks come every 10 seconds, so a longer silence means the computer was asleep. */
        const val SLEEP_GAP_MS = 3 * 60 * 1000L
    }
}
