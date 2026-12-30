package com.kiit.nersentinel.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kiit.nersentinel.data.repository.IncidentRepository
import com.kiit.nersentinel.model.IncidentReport
import com.kiit.nersentinel.worker.SyncScheduler
import com.kiit.nersentinel.worker.SyncStatusManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ReportViewModel(private val repository: IncidentRepository) : ViewModel() {
    val reports = repository.getAllIncidents()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val syncMessage = SyncStatusManager.message.filterNotNull()

    fun saveIncident(context: Context, report: IncidentReport, onResult: (String) -> Unit) {
        viewModelScope.launch {
            try {
                repository.saveIncident(report)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                onResult("Could not save report on this device.")
                return@launch
            }
            SyncScheduler.schedule(context.applicationContext)
            onResult("Saved on device. Sync will run when connected.")
        }
    }

    fun retryReport(context: Context, id: Long) {
        viewModelScope.launch {
            repository.retry(id)
            SyncScheduler.schedule(context.applicationContext)
        }
    }
}
