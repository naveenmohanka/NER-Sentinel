package com.kiit.nersentinel.worker

import com.google.gson.JsonObject

internal sealed interface UploadOutcome {
    data object Sent : UploadOutcome
    data object Retry : UploadOutcome
    data class Failed(val reason: String) : UploadOutcome
}

/** Only a complete backend receipt may mark a local report as sent. */
internal fun classifyUpload(code: Int, receipt: JsonObject?): UploadOutcome {
    if (code in 200..299) {
        val success = receipt?.get("success")
        val id = receipt?.get("report_id")
        val status = receipt?.get("sync_status")
        val valid = success?.isJsonPrimitive == true && success.asJsonPrimitive.isBoolean &&
            success.asBoolean && id?.isJsonPrimitive == true && id.asJsonPrimitive.isString &&
            id.asString.isNotBlank() && status?.isJsonPrimitive == true &&
            status.asJsonPrimitive.isString && status.asString == "synced"
        return if (valid) UploadOutcome.Sent else UploadOutcome.Failed("Invalid server receipt")
    }
    return if (code == 408 || code == 429 || code in 500..599) UploadOutcome.Retry
    else UploadOutcome.Failed("HTTP $code")
}
