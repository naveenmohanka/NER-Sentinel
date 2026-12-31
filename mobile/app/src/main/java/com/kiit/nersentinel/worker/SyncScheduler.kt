package com.kiit.nersentinel.worker

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf

object SyncScheduler {

    const val RECOVER_AUTH = "recover_auth_failures"

    fun schedule(context: Context, recoverAuthentication: Boolean = false) {

        val constraints = Constraints.Builder()
            .setRequiredNetworkType(
                NetworkType.CONNECTED
            )
            .build()

        val request =
            OneTimeWorkRequestBuilder<SyncWorker>()
                .setConstraints(constraints)
                .setInputData(workDataOf(RECOVER_AUTH to recoverAuthentication))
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
