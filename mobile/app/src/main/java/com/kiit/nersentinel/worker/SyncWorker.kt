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
        if (inputData.getBoolean("resume_auth_failures", false)) {
            DatabaseProvider.getDatabase(applicationContext).incidentDao().resumeAuthFailures()
        }
        var retry = false
        for (report in repository.getUnsyncedIncidents()) {
            try {
                val response = ReportUploader.upload(applicationContext, report)
                when {
                    response.isSuccessful && response.body()?.get("success")?.asBoolean == true ->
                        repository.markIncidentAsSynced(report.id)
                    response.code() in 400..499 && response.code() !in listOf(408, 429) ->
                        repository.markFailed(report.id, "HTTP ${response.code()}")
                    else -> retry = true
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (invalid: InvalidAttachmentException) {
                repository.markFailed(report.id, invalid.message ?: "Photo unavailable")
            } catch (error: Exception) {
                retry = true
            }
        }
        if (retry) return Result.retry()
        SyncStatusManager.showSuccess()
        return Result.success()
    }
}
