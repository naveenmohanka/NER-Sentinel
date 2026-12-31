package com.example.nersentinel.alerts;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;

@Service
public class AlertService {
    public record Action(String action, String reason, Integer version) {}
    private record Alert(String id, String zone, String status, long expires, int version) {}
    private final JdbcTemplate db;
    public AlertService(JdbcTemplate db) { this.db = db; }

    // Called within the report review transaction while the report row is locked.
    public void onReview(String report, int revision, String status, String zone, String type) {
        var ids = db.queryForList("SELECT alert_id FROM sentinel_alerts WHERE report_id = ? AND status IN ('PENDING','APPROVED') FOR UPDATE", String.class, report);
        for (String id : ids) transition(id, "CANCELLED", "system", "Source review changed");
        String kind = type.trim().toLowerCase(Locale.ROOT);
        if (!status.equals("VERIFIED") || zone == null ||
            !Set.of("road_blockage", "road_blocked", "landslide", "major_landslide", "minor_landslide").contains(kind)) return;
        String id = UUID.randomUUID().toString();
        long now = System.currentTimeMillis();
        db.update("INSERT INTO sentinel_alerts VALUES (?, ?, ?, ?, 'PENDING', ?, ?)",
            id, report, revision, zone, now, now + 6 * 3600000L);
        event(id, 1, "PENDING", "system", "Verified field report requires officer review", now);
    }

    public void cancelForClearance(String report) {
        var ids = db.queryForList("SELECT alert_id FROM sentinel_alerts WHERE report_id = ? AND status IN ('PENDING','APPROVED') FOR UPDATE", String.class, report);
        for (String id : ids) transition(id, "CANCELLED", "system", "Road clearance recorded");
    }

    private Alert lock(String id) {
        var rows = db.query("""
            SELECT alert_id, zone_id, status, expires_at FROM sentinel_alerts WHERE alert_id = ? FOR UPDATE
            """, (rs, i) -> new Alert(rs.getString(1), rs.getString(2), rs.getString(3), rs.getLong(4), 0), id);
        if (rows.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        Alert a = rows.get(0);
        Integer version = db.queryForObject("SELECT MAX(revision) FROM alert_events WHERE alert_id = ?", Integer.class, id);
        return new Alert(id, a.zone, a.status, a.expires, version == null ? 0 : version);
    }

    private void event(String id, int version, String status, String actor, String reason, long now) {
        db.update("INSERT INTO alert_events VALUES (?, ?, ?, ?, ?, ?)", id, version, status, actor, reason, now);
    }

    private void transition(String id, String status, String actor, String reason) {
        Alert a = lock(id);
        db.update("UPDATE sentinel_alerts SET status = ? WHERE alert_id = ?", status, id);
        event(id, a.version + 1, status, actor, reason, System.currentTimeMillis());
        if (status.equals("APPROVED") || (status.equals("CANCELLED") && a.status.equals("APPROVED"))) {
            db.update("INSERT INTO alert_push_outbox (event_id, alert_id, revision, kind, expires_at, state) VALUES (?, ?, ?, ?, ?, 'READY')",
                UUID.randomUUID().toString(), id, a.version + 1,
                status.equals("APPROVED") ? "APPROVE" : "CANCEL", a.expires);
        }
    }

    @Transactional
    public void act(String id, Action input, String actor) {
        identity(actor);
        if (input == null || input.version == null || input.reason == null ||
            input.reason.isBlank() || input.reason.length() > 500)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        Alert a = lock(id);
        if (a.version != input.version || System.currentTimeMillis() >= a.expires)
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        String next;
        if ("APPROVE".equals(input.action) && a.status.equals("PENDING")) next = "APPROVED";
        else if ("CANCEL".equals(input.action) && Set.of("PENDING", "APPROVED").contains(a.status)) next = "CANCELLED";
        else throw new ResponseStatusException(HttpStatus.CONFLICT);
        transition(id, next, actor, input.reason.strip());
    }

    private void identity(String actor) {
        if (actor == null || actor.isBlank() || actor.length() > 255)
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
    }

    @Transactional
    public void acknowledge(String id, String actor) {
        identity(actor);
        Alert a = lock(id);
        if (!a.status.equals("APPROVED") || System.currentTimeMillis() >= a.expires)
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        Integer count = db.queryForObject("SELECT COUNT(*) FROM alert_acknowledgements WHERE alert_id = ? AND actor = ?",
            Integer.class, id, actor);
        if (count != null && count == 0)
            db.update("INSERT INTO alert_acknowledgements VALUES (?, ?, ?)", id, actor, System.currentTimeMillis());
    }

    public List<Map<String,Object>> list(boolean publishedOnly) {
        long now = System.currentTimeMillis();
        String sql = """
            SELECT a.alert_id, a.zone_id, a.status, a.created_at, a.expires_at,
              (SELECT MAX(revision) FROM alert_events e WHERE e.alert_id = a.alert_id) AS version,
              (SELECT COUNT(*) FROM alert_acknowledgements k WHERE k.alert_id = a.alert_id) AS acknowledgements, a.report_id
            FROM sentinel_alerts a
            """ + (publishedOnly ? " WHERE a.status = 'APPROVED' AND a.expires_at > ?" : "") +
            " ORDER BY a.created_at DESC";
        Object[] args = publishedOnly ? new Object[]{now} : new Object[]{};
        return db.query(sql, (rs, i) -> {
            Map<String,Object> row = new LinkedHashMap<>();
            row.put("id", rs.getString(1)); row.put("zone", rs.getString(2));
            String state = rs.getString(3);
            row.put("status", now >= rs.getLong(5) && !state.equals("CANCELLED") ? "EXPIRED" : state);
            row.put("createdAt", rs.getLong(4)); row.put("expiresAt", rs.getLong(5));
            row.put("version", rs.getInt(6));
            if (!publishedOnly) {
                row.put("acknowledgements", rs.getInt(7));
                row.put("reportId", rs.getString(8));
            }
            row.put("messages", Map.of(
                "en", "A field incident was verified in " + rs.getString(2) + ". Check official local guidance before travel.",
                "hi", rs.getString(2) + " में एक क्षेत्रीय घटना की पुष्टि हुई है। यात्रा से पहले स्थानीय प्रशासन के निर्देश देखें।",
                "ne", rs.getString(2) + " मा एउटा घटना पुष्टि भएको छ। यात्राअघि स्थानीय प्रशासनको निर्देशन हेर्नुहोस्।"));
            return row;
        }, args);
    }

    public List<Map<String,Object>> history(String id) {
        return db.query("SELECT revision, status, actor, reason, event_at FROM alert_events WHERE alert_id = ? ORDER BY revision",
            (rs, i) -> Map.<String,Object>of("revision", rs.getInt(1), "status", rs.getString(2),
                "actor", rs.getString(3), "reason", rs.getString(4), "event_at", rs.getLong(5)), id);
    }
}
