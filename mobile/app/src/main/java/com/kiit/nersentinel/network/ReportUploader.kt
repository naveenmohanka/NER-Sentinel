package com.kiit.nersentinel.network

import android.content.Context
import com.google.gson.JsonObject
import com.kiit.nersentinel.model.IncidentReport
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.Response

object ReportUploader {
    suspend fun upload(context: Context, report: IncidentReport): Response<JsonObject> {
        val image = report.imageUri
        if (image.isNullOrBlank()) {
            return ApiClient.apiService.submitReport(ReportRequest(
                report.clientReportId, report.deviceId, report.lat, report.lng,
                report.reportType, report.timestamp, true
            ))
        }
        val values = mapOf(
            "client_report_id" to report.clientReportId, "device_id" to report.deviceId,
            "lat" to report.lat.toString(), "lng" to report.lng.toString(),
            "report_type" to report.reportType, "timestamp" to report.timestamp.toString(),
            "offline_synced" to "true"
        )
        val parts: Map<String, RequestBody> = values.mapValues {
            it.value.toRequestBody("text/plain".toMediaType())
        }
        return ApiClient.apiService.submitReportWithImage(parts, MultipartUtils.createImagePart(context, image))
    }
}
