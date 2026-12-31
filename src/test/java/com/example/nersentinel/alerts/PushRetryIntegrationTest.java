package com.example.nersentinel.alerts;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@SpringBootTest(properties = {
    "spring.profiles.active=test", "spring.datasource.url=jdbc:h2:mem:push-retry-test;DB_CLOSE_DELAY=-1",
    "sentinel.push.enabled=true", "sentinel.push.interval-ms=600000", "sentinel.environment.enabled=false"
})
class PushRetryIntegrationTest {
    @Autowired JdbcTemplate db;
    @Autowired PushWorker worker;
    @MockitoBean FcmSender sender;

    @BeforeEach void seed() {
        db.update("DELETE FROM alert_push_outbox");
        db.update("DELETE FROM sentinel_alerts");
        db.update("DELETE FROM field_reports");
        db.update("""
            INSERT INTO field_reports (report_id, client_report_id, device_id, latitude, longitude,
                report_type, captured_at, offline_synced, zone_id, received_at)
            VALUES ('report', 'client', 'test', 27.33, 88.61, 'landslide', 1, false, 'ZONE-A', 1)
            """);
        db.update("INSERT INTO sentinel_alerts VALUES ('alert', 'report', 1, 'ZONE-A', 'APPROVED', 1, ?)",
            System.currentTimeMillis() + 3_600_000);
        db.update("""
            INSERT INTO alert_push_outbox (event_id, alert_id, revision, kind, expires_at, state)
            VALUES ('event', 'alert', 2, 'APPROVE', ?, 'READY')
            """, System.currentTimeMillis() + 3_600_000);
    }

    String state() {
        return db.queryForObject("SELECT state FROM alert_push_outbox WHERE event_id = 'event'", String.class);
    }

    @Test void transientFailureWaitsBeforeRetryAndCanSucceed() throws Exception {
        doThrow(PushDeliveryException.forStatus(429, "120", System.currentTimeMillis()))
            .doNothing().when(sender).send(anyString(), anyInt(), anyString(), anyLong());
        long start = System.currentTimeMillis();
        worker.tick();
        assertEquals("READY", state());
        long next = db.queryForObject("SELECT next_attempt FROM alert_push_outbox WHERE event_id = 'event'", Long.class);
        assertTrue(next >= start + 120_000);
        worker.tick();
        verify(sender, times(1)).send(anyString(), anyInt(), anyString(), anyLong());
        db.update("UPDATE alert_push_outbox SET next_attempt = 0 WHERE event_id = 'event'");
        worker.tick();
        assertEquals("SENT", state());
        verify(sender, times(2)).send(anyString(), anyInt(), anyString(), anyLong());
    }

    @Test void permanentFailureRequiresManualRetry() throws Exception {
        doThrow(PushDeliveryException.forStatus(403, null, 0))
            .when(sender).send(anyString(), anyInt(), anyString(), anyLong());
        worker.tick();
        assertEquals("FAILED", state());
        worker.tick();
        verify(sender, times(1)).send(anyString(), anyInt(), anyString(), anyLong());
    }

    @Test void crashedFinalAttemptIsNotSentAgain() {
        db.update("UPDATE alert_push_outbox SET attempts = 10 WHERE event_id = 'event'");
        worker.tick();
        assertEquals("FAILED", state());
        verifyNoInteractions(sender);
    }
}
