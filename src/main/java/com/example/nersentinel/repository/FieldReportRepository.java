package com.example.nersentinel.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Repository
public class FieldReportRepository {
    private final JdbcTemplate jdbc;
    private static final String WITH_REVIEW = """
        SELECT f.*, COALESCE(r.status, 'PENDING') AS review_status,
               COALESCE(r.revision, 0) AS review_version
        FROM field_reports f LEFT JOIN report_reviews r ON f.report_id = r.report_id
          AND r.revision = (SELECT MAX(h.revision) FROM report_reviews h WHERE h.report_id = f.report_id)
        """;

    public FieldReportRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public void insert(Map<String, Object> row) {
        jdbc.update("""
            INSERT INTO field_reports
            (report_id, client_report_id, device_id, latitude, longitude, report_type,
             captured_at, offline_synced, zone_id, image_key, received_at)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """, row.get("report_id"), row.get("client_report_id"), row.get("device_id"),
            row.get("lat"), row.get("lng"), row.get("report_type"), row.get("timestamp"),
            row.get("offline_synced"), row.get("zone_id"), row.get("image_url"), row.get("received_at"));
    }

    public Map<String, Object> findByClientId(String id) {
        List<Map<String, Object>> rows = jdbc.query(
            WITH_REVIEW + " WHERE f.client_report_id = ?", this::mapRow, id);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public List<Map<String, Object>> findAll() {
        return jdbc.query(WITH_REVIEW + " ORDER BY f.received_at DESC, f.report_id", this::mapRow);
    }

    public String imageKey(String reportId) {
        return jdbc.query("SELECT image_key FROM field_reports WHERE report_id = ?",
            rs -> { return rs.next() ? rs.getString(1) : null; }, reportId);
    }

    public int countInZone(String id) {
        Integer count = jdbc.queryForObject(
            "SELECT COUNT(*) FROM field_reports WHERE zone_id = ?", Integer.class, id);
        return count == null ? 0 : count;
    }

    private Map<String, Object> mapRow(java.sql.ResultSet rs, int index) throws java.sql.SQLException {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("report_id", rs.getString("report_id"));
        row.put("client_report_id", rs.getString("client_report_id"));
        row.put("device_id", rs.getString("device_id"));
        row.put("lat", rs.getDouble("latitude"));
        row.put("lng", rs.getDouble("longitude"));
        row.put("report_type", rs.getString("report_type"));
        row.put("timestamp", rs.getLong("captured_at"));
        row.put("offline_synced", rs.getBoolean("offline_synced"));
        row.put("zone_id", rs.getString("zone_id"));
        row.put("image_url", rs.getString("image_key"));
        row.put("received_at", rs.getLong("received_at"));
        row.put("review_status", rs.getString("review_status"));
        row.put("review_version", rs.getInt("review_version"));
        return row;
    }
}
