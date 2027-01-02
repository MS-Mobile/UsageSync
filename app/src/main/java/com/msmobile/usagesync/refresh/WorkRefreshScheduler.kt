package com.msmobile.usagesync.refresh

import android.content.Context
import android.os.Build
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlin.time.toJavaDuration

class WorkRefreshScheduler @Inject constructor(@ApplicationContext private val context: Context) : RefreshScheduler {
    fun schedulePeriodic() {
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            "periodic-refresh",
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<RefreshWorker>(RefreshPolicy.PERIOD.toJavaDuration()).build(),
        )
    }

    override fun refreshNow() {
        val request = OneTimeWorkRequestBuilder<RefreshWorker>().apply {
            // Before Android 12, expedited work would need a notification.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            }
        }.build()
        // REPLACE, so a tap is not ignored while an earlier attempt waits to retry.
        WorkManager.getInstance(context).enqueueUniqueWork("refresh-now", ExistingWorkPolicy.REPLACE, request)
    }
}
