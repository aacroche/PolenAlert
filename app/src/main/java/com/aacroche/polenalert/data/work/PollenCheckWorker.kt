package com.aacroche.polenalert.data.work

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.aacroche.polenalert.domain.usecase.AlertCheckResult
import com.aacroche.polenalert.domain.usecase.CheckPollenAlertUseCase
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject


@HiltWorker
class PollenCheckWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val checkPollenAlert: CheckPollenAlertUseCase,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = when (checkPollenAlert()) {
        AlertCheckResult.Failed -> if (runAttemptCount < MAX_ATTEMPTS) Result.retry() else Result.failure()
        else -> Result.success()
    }

    private companion object { const val MAX_ATTEMPTS = 3 }
}