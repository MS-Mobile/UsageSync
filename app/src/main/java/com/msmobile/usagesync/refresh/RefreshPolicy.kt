package com.msmobile.usagesync.refresh

import com.msmobile.usagesync.sync.SyncStatus
import kotlin.time.Duration.Companion.minutes

/** When to refresh, whatever does the scheduling. */
object RefreshPolicy {
    val PERIOD = 15.minutes
    private const val MAX_RETRIES = 3

    /** [attempt] starts at 0. */
    fun shouldRetry(status: SyncStatus, attempt: Int): Boolean =
        status == SyncStatus.NETWORK_ERROR && attempt < MAX_RETRIES
}
