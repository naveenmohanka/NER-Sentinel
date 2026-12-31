package com.kiit.nersentinel.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.kiit.nersentinel.data.local.DatabaseProvider
import com.kiit.nersentinel.data.repository.IncidentRepository
import com.kiit.nersentinel.network.ReportUploader
import com.kiit.nersentinel.network.InvalidAttachmentException
import kotlinx.coroutines.CancellationException

class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val repository = IncidentRepository(DatabaseProvider.getDatabase(applicationContext).incidentDao())
        if (inputData.getBoolean(SyncScheduler.RECOVER_AUTH, false) && runAttemptCount == 0) {
            repository.requeueAuthenticationFailures()
        }
        var retry = false
        var sent = false
        var failed = false
        for (report in repository.getUnsyncedIncidents()) {
            try {
                val response = ReportUploader.upload(applicationContext, report)
                when (val outcome = classifyUpload(response.code(), response.body())) {
                    UploadOutcome.Sent -> {
                        repository.markIncidentAsSynced(report.id)
                        sent = true
                    }
                    UploadOutcome.Retry -> retry = true
                    is UploadOutcome.Failed -> {
                        repository.markFailed(report.id, outcome.reason)
                        failed = true
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (invalid: InvalidAttachmentException) {
                repository.markFailed(report.id, invalid.message ?: "Photo unavailable")
                failed = true
            } catch (error: Exception) {
                retry = true
            }
        }
        if (retry) return Result.retry()
        if (sent && !failed) SyncStatusManager.showSuccess()
        return Result.success()
    }
}
