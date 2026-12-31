package com.kiit.nersentinel.worker

import com.google.gson.JsonParser
import org.junit.Assert.assertEquals
import org.junit.Test

class UploadOutcomeTest {
    private fun receipt(json: String) = JsonParser.parseString(json).asJsonObject

    @Test fun validAndDuplicateReceiptsAreSent() {
        for (duplicate in listOf(false, true)) {
            assertEquals(UploadOutcome.Sent, classifyUpload(200,
                receipt("""{"success":true,"report_id":"test-id","sync_status":"synced","duplicate":$duplicate}""")))
        }
    }

    @Test fun incompleteAndMalformedReceiptsAreNeverSent() {
        for (json in listOf(
            """{"success":true}""",
            """{"success":"true","report_id":"x","sync_status":"synced"}""",
            """{"success":true,"report_id":null,"sync_status":"synced"}""",
            """{"success":true,"report_id":" ","sync_status":"synced"}""",
            """{"success":true,"report_id":"x","sync_status":"pending"}""",
            """{"success":{},"report_id":"x","sync_status":"synced"}"""
        )) assertEquals(UploadOutcome.Failed("Invalid server receipt"), classifyUpload(200, receipt(json)))
        assertEquals(UploadOutcome.Failed("Invalid server receipt"), classifyUpload(204, null))
    }

    @Test fun transientErrorsRetryAndOtherErrorsRemainVisible() {
        for (code in listOf(408, 429, 500, 502, 503, 504)) assertEquals(UploadOutcome.Retry, classifyUpload(code, null))
        for (code in listOf(301, 307, 400, 401, 403, 409, 413, 422)) {
            assertEquals(UploadOutcome.Failed("HTTP $code"), classifyUpload(code, null))
        }
    }
}
