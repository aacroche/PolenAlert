package com.aacroche.polenalert.data.work

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.aacroche.polenalert.domain.AlertScheduler
import dagger.hilt.android.qualifiers.ApplicationContext
import jakarta.inject.Inject
import java.util.concurrent.TimeUnit

class WorkManagerAlertScheduler @Inject constructor(
    @ApplicationContext context: Context,
) : AlertScheduler {

    private val workManager = WorkManager.getInstance(context)

    override fun schedule() {
        val request = PeriodicWorkRequestBuilder<PollenCheckWorker>(1, TimeUnit.DAYS)
            .setConstraints(
                Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
            )
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.MINUTES)
            .build()

        workManager.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    override fun cancel() {
        workManager.cancelUniqueWork(WORK_NAME)
    }

    override fun runNow() {
        workManager.enqueue(OneTimeWorkRequestBuilder<PollenCheckWorker>().build())
    }

    private companion object { const val WORK_NAME = "daily_pollen_check" }
}