package com.msmobile.usagesync.refresh

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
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
        return if (RefreshPolicy.shouldRetry(status, runAttemptCount)) Result.retry() else Result.success()
    }
}
