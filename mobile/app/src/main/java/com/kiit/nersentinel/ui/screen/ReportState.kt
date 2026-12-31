package com.kiit.nersentinel.ui.screen

import com.kiit.nersentinel.model.IncidentReport

enum class Delivery(val label: String) { Queued("Queued"), Sent("Sent"), Failed("Failed") }

fun IncidentReport.delivery() = when {
    syncError != null -> Delivery.Failed
    offlineSynced -> Delivery.Sent
    else -> Delivery.Queued
}

data class Position(val lat: Double, val lng: Double, val accuracy: Int?)

data class ReportDraft(
    val kind: String? = null,
    val position: Position? = null,
    val photo: String? = null,
    val locating: Boolean = false,
    val saving: Boolean = false,
    val locatingError: String? = null,
    val error: String? = null
) {
    val hasContent get() = kind != null || photo != null || position != null
    val ready get() = kind != null && position != null && !locating && !saving
    val prompt get() = when {
        saving -> "Saving report…"
        locating -> "Getting your location…"
        kind == null -> "Choose what happened to continue."
        position == null -> "Add your location to continue."
        else -> "Saves on this device and uploads when connected."
    }
}
