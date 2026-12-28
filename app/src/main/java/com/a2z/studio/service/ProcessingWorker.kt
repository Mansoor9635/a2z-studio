package com.a2z.studio.service

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.a2z.studio.A2ZApp

/**
 * WorkManager companion hook for resuming interrupted queued items cleanly.
 */
class ProcessingWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val jobId = inputData.getString("job_id") ?: return Result.failure()
        val app = applicationContext as? A2ZApp ?: return Result.failure()
        app.container.jobs.launchJob(jobId)
        return Result.success()
    }
}
