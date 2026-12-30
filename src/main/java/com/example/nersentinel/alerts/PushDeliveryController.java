package com.example.nersentinel.alerts;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;

@RestController
@RequestMapping("/api/v1/alerts/delivery")
public class PushDeliveryController {
    private final JdbcTemplate db;
    public PushDeliveryController(JdbcTemplate db) { this.db = db; }

    @GetMapping
    public List<Map<String,Object>> status() {
        return db.query("""
            SELECT event_id, alert_id, kind, state, attempts, next_attempt
            FROM alert_push_outbox ORDER BY next_attempt DESC, event_id LIMIT 100
            """, (rs, i) -> Map.<String,Object>of("event", rs.getString(1), "alert", rs.getString(2),
                "kind", rs.getString(3), "state", rs.getString(4), "attempts", rs.getInt(5),
                "nextAttempt", rs.getLong(6)));
    }

    @PostMapping("/{event}/retry")
    public void retry(@PathVariable String event) {
        int changed = db.update("""
            UPDATE alert_push_outbox SET state = 'READY', attempts = 0, next_attempt = 0,
                lease_until = 0, lease_owner = NULL WHERE event_id = ? AND state = 'FAILED'
            """, event);
        if (changed == 0) throw new ResponseStatusException(HttpStatus.CONFLICT);
    }
}