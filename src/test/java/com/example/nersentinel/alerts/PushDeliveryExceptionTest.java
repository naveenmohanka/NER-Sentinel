package com.example.nersentinel.alerts;

import org.junit.jupiter.api.Test;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import static org.junit.jupiter.api.Assertions.*;

class PushDeliveryExceptionTest {
    @Test void classifiesHttpFailuresWithoutRetainingResponseBodies() {
        for (int status : new int[]{408, 429, 500, 503})
            assertTrue(PushDeliveryException.forStatus(status, null, 0).retryable());
        for (int status : new int[]{400, 401, 403, 404})
            assertFalse(PushDeliveryException.forStatus(status, null, 0).retryable());
        assertEquals("FCM HTTP 403", PushDeliveryException.forStatus(403, null, 0).getMessage());
    }

    @Test void parsesRetryAfterAndBoundsBackoff() {
        long now = 1_700_000_000_000L;
        String date = DateTimeFormatter.RFC_1123_DATE_TIME.format(
            Instant.ofEpochMilli(now + 120_000).atZone(ZoneOffset.UTC));
        assertEquals(120_000, PushDeliveryException.forStatus(429, date, now).retryAfterMillis());
        assertEquals(90_000, PushDeliveryException.forStatus(429, "90", now).retryAfterMillis());
        assertEquals(0, PushDeliveryException.forStatus(429, "invalid", now).retryAfterMillis());
        assertEquals(60_000, PushDeliveryException.retryDelay(1, 0));
        assertEquals(120_000, PushDeliveryException.retryDelay(2, 0));
        assertEquals(3_600_000, PushDeliveryException.retryDelay(100, 0));
        assertEquals(86_400_000, PushDeliveryException.retryDelay(1, Long.MAX_VALUE));
    }
}
