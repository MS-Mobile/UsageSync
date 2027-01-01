package com.msmobile.usagesync.refresh

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import javax.inject.Singleton

/** Does what WorkManager does on Android: refreshes periodically, when asked, and again after a network error. */
@Singleton
class RefreshLoop @Inject constructor(private val refresher: Refresher) : RefreshScheduler {
    private val requests = Channel<Unit>(Channel.CONFLATED)

    override fun refreshNow() {
        requests.trySend(Unit)
    }

    suspend fun run() {
        var attempt = 0
        while (true) {
            val shouldRetry = RefreshPolicy.shouldRetry(refresher.refresh(), attempt)
            attempt = if (shouldRetry) attempt + 1 else 0
            withTimeoutOrNull(if (shouldRetry) RefreshPolicy.RETRY_DELAY else RefreshPolicy.PERIOD) { requests.receive() }
        }
    }
}
