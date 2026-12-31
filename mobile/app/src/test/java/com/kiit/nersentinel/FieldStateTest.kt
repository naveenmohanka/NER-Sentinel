package com.kiit.nersentinel

import com.kiit.nersentinel.alerts.*
import com.kiit.nersentinel.model.IncidentReport
import com.kiit.nersentinel.ui.screen.*
import org.junit.Assert.*
import org.junit.Test

class FieldStateTest {
    @Test fun reportRequiresTypeAndLocationAndCannotBeSentTwiceWhileSaving() {
        val input = ReportDraft(kind = "road_blockage")
        assertFalse(input.ready)
        val complete = input.copy(position = Position(27.0, 88.0, null))
        assertTrue(complete.ready)
        assertFalse(complete.copy(kind = null).ready)
        assertFalse(complete.copy(saving = true).ready)
        assertFalse(complete.copy(locating = true).ready)
    }

    @Test fun deliveryStatusReflectsTheStoredResult() {
        val item = IncidentReport(1, "demo", 27.0, 88.0, "crack_spotted")
        assertEquals(Delivery.Queued, item.delivery())
        assertEquals(Delivery.Sent, item.copy(offlineSynced = true).delivery())
        assertEquals(Delivery.Failed, item.copy(syncError = "HTTP 403").delivery())
    }

    @Test fun staleNoticesAreExcludedAndUnavailableIsNotEmpty() {
        val notice = InboxAlert("demo", "ZONE-A", 100, mapOf("en" to "Test"))
        val next = notice.copy(id = "next", expiresAt = 101)
        assertEquals(listOf(next), listOf(notice, next).activeAt(100))
        assertEquals("Test", notice.message("ne"))
        assertNotEquals(AlertFeed(InboxState.Current).heading, AlertFeed(InboxState.Unavailable).heading)
    }
}
