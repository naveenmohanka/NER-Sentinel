package com.kiit.nersentinel.viewmodel

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.net.Uri
import androidx.compose.runtime.*
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.location.*
import com.google.android.gms.tasks.CancellationTokenSource
import com.kiit.nersentinel.data.repository.IncidentRepository
import com.kiit.nersentinel.model.IncidentReport
import com.kiit.nersentinel.network.LocalImageStorage
import com.kiit.nersentinel.network.InstallationId
import com.kiit.nersentinel.ui.screen.*
import com.kiit.nersentinel.worker.SyncScheduler
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import java.io.File

class ReportViewModel(private val repository: IncidentRepository) : ViewModel() {
    val reports = repository.getAllIncidents()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    var draft by mutableStateOf(ReportDraft())
        private set
    var receipt by mutableStateOf<IncidentReport?>(null)
        private set
    private var locationRequest: CancellationTokenSource? = null

    fun chooseKind(code: String) {
        if (!draft.saving) draft = draft.copy(kind = code, error = null)
    }

    fun choosePhoto(uri: String?) {
        if (!draft.saving) draft = draft.copy(photo = uri, error = null)
    }

    fun reset() {
        if (draft.saving) return
        locationRequest?.cancel()
        locationRequest = null
        draft = ReportDraft()
        receipt = null
    }

    @SuppressLint("MissingPermission")
    fun locate(context: Context) {
        if (draft.locating || draft.saving) return
        val app = context.applicationContext
        val allowed = listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            .any { ContextCompat.checkSelfPermission(app, it) == PERMISSION_GRANTED }
        if (!allowed) {
            draft = draft.copy(locatingError = "Allow location access in Android settings, then try again.")
            return
        }
        val token = CancellationTokenSource()
        locationRequest = token
        draft = draft.copy(locating = true, locatingError = null, position = null)
        fun finish(fix: Position?) {
            if (locationRequest !== token) return
            locationRequest = null
            draft = draft.copy(locating = false, position = fix, locatingError =
                if (fix == null) "No location found. Check Location is on and try again." else null)
        }
        try {
            val request = CurrentLocationRequest.Builder()
                .setMaxUpdateAgeMillis(15_000).setDurationMillis(20_000)
                .setPriority(Priority.PRIORITY_HIGH_ACCURACY).build()
            LocationServices.getFusedLocationProviderClient(app).getCurrentLocation(request, token.token)
                .addOnCompleteListener { task ->
                    val location = if (task.isSuccessful) task.result else null
                    finish(location?.let {
                        Position(it.latitude, it.longitude, if (it.hasAccuracy()) it.accuracy.toInt() else null)
                    })
                }
        } catch (_: SecurityException) { finish(null) }
    }

    fun submit(context: Context) {
        val input = draft
        if (!input.ready) return
        val kind = input.kind ?: return
        val position = input.position ?: return
        val app = context.applicationContext
        draft = input.copy(saving = true, error = null)
        viewModelScope.launch {
            var localPhoto: Uri? = null
            val report: IncidentReport
            try {
                localPhoto = input.photo?.let {
                    withContext(Dispatchers.IO) { LocalImageStorage.copyToAppStorage(app, Uri.parse(it)) }
                }
                val deviceId = withContext(Dispatchers.IO) { InstallationId.get(app) }
                report = IncidentReport(deviceId = deviceId, reportType = kind,
                    lat = position.lat, lng = position.lng, imageUri = localPhoto?.toString())
                repository.saveIncident(report)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                withContext(Dispatchers.IO) { localPhoto?.path?.let { File(it).delete() } }
                val message = if (input.photo != null && localPhoto == null)
                    "Couldn’t save the photo. Use a JPEG or PNG up to 10 MB, or remove it."
                else "Couldn’t save the report. Check free space and try again."
                draft = input.copy(error = message)
                return@launch
            }
            draft = ReportDraft()
            receipt = report
            SyncScheduler.schedule(app)
        }
    }

    fun retryReport(context: Context, id: Long) {
        viewModelScope.launch {
            repository.retry(id)
            SyncScheduler.schedule(context.applicationContext)
        }
    }

    override fun onCleared() { locationRequest?.cancel() }
}
