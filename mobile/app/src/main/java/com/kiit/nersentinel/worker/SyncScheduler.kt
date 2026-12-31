package com.kiit.nersentinel.worker

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf

object SyncScheduler {

    fun schedule(context: Context, resumeAuthFailures: Boolean = false) {

        val constraints = Constraints.Builder()
            .setRequiredNetworkType(
                NetworkType.CONNECTED
            )
            .build()

        val request =
            OneTimeWorkRequestBuilder<SyncWorker>()
                .setConstraints(constraints)
                .setInputData(workDataOf("resume_auth_failures" to resumeAuthFailures))
                .build()

        WorkManager
            .getInstance(context.applicationContext)
            .enqueueUniqueWork(
                "incident_sync_work",
                ExistingWorkPolicy.APPEND_OR_REPLACE,
                request
            )
    }
}
