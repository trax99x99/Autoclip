package com.autoclip.studio.work

import android.content.Context
import androidx.media3.common.util.UnstableApi
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.autoclip.studio.core.JobStatus
import com.autoclip.studio.core.JobStore

@UnstableApi
object QueueManager {

    fun start(context: Context) {
        val request = OneTimeWorkRequestBuilder<ProcessingWorker>().build()
        WorkManager.getInstance(context)
            .enqueueUniqueWork(ProcessingWorker.UNIQUE_WORK, ExistingWorkPolicy.KEEP, request)
    }

    fun pauseAll(context: Context) {
        JobStore.jobs.value.forEach { job ->
            if (job.status == JobStatus.RUNNING || job.status == JobStatus.QUEUED) {
                JobStore.update(job.id) { it.copy(status = JobStatus.PAUSED) }
            }
        }
        WorkManager.getInstance(context).cancelUniqueWork(ProcessingWorker.UNIQUE_WORK)
    }

    fun resumeAll(context: Context) {
        JobStore.jobs.value.forEach { job ->
            if (job.status == JobStatus.PAUSED) {
                JobStore.update(job.id) { it.copy(status = JobStatus.QUEUED) }
            }
        }
        start(context)
    }

    fun cancel(context: Context, jobId: String) {
        JobStore.update(jobId) { it.copy(status = JobStatus.CANCELLED) }
        WorkManager.getInstance(context).cancelUniqueWork(ProcessingWorker.UNIQUE_WORK)
        // Restart so remaining non-cancelled jobs continue.
        start(context)
    }
}
