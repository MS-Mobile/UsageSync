package com.msmobile.usagesync.refresh

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.msmobile.usagesync.sync.SyncStatus
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

@HiltWorker
class RefreshWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted parameters: WorkerParameters,
    private val refresher: Refresher,
) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val status = refresher.refresh()
        val shouldRetry = status == SyncStatus.NETWORK_ERROR && runAttemptCount < MAX_RETRIES
        return if (shouldRetry) Result.retry() else Result.success()
    }

    private companion object {
        const val MAX_RETRIES = 3
    }
}
