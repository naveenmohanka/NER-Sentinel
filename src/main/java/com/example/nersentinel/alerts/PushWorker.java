package com.example.nersentinel.alerts;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.util.UUID;

@Component
@ConditionalOnProperty(name = "sentinel.push.enabled", havingValue = "true")
public class PushWorker {
    private static final Logger log = LoggerFactory.getLogger(PushWorker.class);
    private static final int MAX_ATTEMPTS = 10;
    private final JdbcTemplate db;
    private final FcmSender sender;
    private record Job(String event, String alert, int revision, String kind, long expires, int attempts) {}

    public PushWorker(JdbcTemplate db, FcmSender sender) { this.db = db; this.sender = sender; }

    @Scheduled(fixedDelayString = "${sentinel.push.interval-ms:15000}")
    public void tick() {
        for (int i = 0; i < 20; i++) {
            long now = System.currentTimeMillis();
            var jobs = db.query("""
                SELECT event_id, alert_id, revision, kind, expires_at, attempts
                FROM alert_push_outbox WHERE state = 'READY' AND next_attempt <= ? AND lease_until <= ?
                ORDER BY next_attempt, revision LIMIT 1
                """, (rs, n) -> new Job(rs.getString(1), rs.getString(2), rs.getInt(3),
                    rs.getString(4), rs.getLong(5), rs.getInt(6)), now, now);
            if (jobs.isEmpty()) return;
            Job j = jobs.get(0);
            // A crashed worker may have consumed its final attempt before its lease expired.
            if (j.attempts >= MAX_ATTEMPTS) {
                db.update("""
                    UPDATE alert_push_outbox SET state = 'FAILED', lease_until = 0, lease_owner = NULL
                    WHERE event_id = ? AND state = 'READY' AND lease_until <= ? AND attempts >= ?
                    """, j.event, now, MAX_ATTEMPTS);
                continue;
            }
            String owner = UUID.randomUUID().toString();
            int claimed = db.update("""
                UPDATE alert_push_outbox SET lease_owner = ?, lease_until = ?, attempts = attempts + 1
                WHERE event_id = ? AND state = 'READY' AND lease_until <= ? AND next_attempt <= ?
                  AND attempts < ?
                """, owner, now + 120000, j.event, now, now, MAX_ATTEMPTS);
            if (claimed == 0) continue;
            Integer attempt = db.queryForObject("""
                SELECT attempts FROM alert_push_outbox WHERE event_id = ? AND lease_owner = ?
                """, Integer.class, j.event, owner);
            try {
                var states = db.queryForList("SELECT status FROM sentinel_alerts WHERE alert_id = ?", String.class, j.alert);
                boolean current = !states.isEmpty() && (j.kind.equals("APPROVE")
                    ? states.get(0).equals("APPROVED") && now < j.expires
                    : states.get(0).equals("CANCELLED"));
                if (!current) { finish(j.event, owner, "SKIPPED"); continue; }
                sender.send(j.alert, j.revision, j.kind, j.expires);
                finish(j.event, owner, "SENT");
            } catch (Exception failure) {
                if (failure instanceof InterruptedException) Thread.currentThread().interrupt();
                boolean retryable = !(failure instanceof PushDeliveryException delivery) || delivery.retryable();
                long retryAfter = failure instanceof PushDeliveryException delivery ? delivery.retryAfterMillis() : 0;
                long delay = PushDeliveryException.retryDelay(attempt, retryAfter);
                String state = !retryable || attempt >= MAX_ATTEMPTS ? "FAILED" : "READY";
                db.update("""
                    UPDATE alert_push_outbox SET state = ?, next_attempt = ?, lease_until = 0, lease_owner = NULL
                    WHERE event_id = ? AND lease_owner = ?
                    """, state, state.equals("READY") ? System.currentTimeMillis() + delay : 0, j.event, owner);
                log.warn("Push event {} failed on attempt {} ({}, {})", j.event, attempt, state,
                    failure instanceof PushDeliveryException ? failure.getMessage() : failure.getClass().getSimpleName());
                if (Thread.currentThread().isInterrupted()) return;
            }
        }
    }

    private void finish(String event, String owner, String state) {
        db.update("UPDATE alert_push_outbox SET state = ?, lease_until = 0, lease_owner = NULL WHERE event_id = ? AND lease_owner = ?",
            state, event, owner);
    }
}
