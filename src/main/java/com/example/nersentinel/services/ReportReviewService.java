package com.example.nersentinel.services;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Set;

@Service
public class ReportReviewService {
    public record Request(String status, String reason, Integer expected_version) {}
    public record Decision(int revision, String status, String reason, String reviewer, long reviewed_at) {}

    private final JdbcTemplate jdbc;

    private final com.example.nersentinel.alerts.AlertService alerts;
    public ReportReviewService(JdbcTemplate jdbc, com.example.nersentinel.alerts.AlertService alerts) {
        this.jdbc = jdbc;
        this.alerts = alerts;
    }

    public List<Decision> history(String id) {
        requireReport(id, false);
        return decisions(id);
    }

    private List<Decision> decisions(String id) {
        return jdbc.query("""
            SELECT revision, status, reason, reviewer, reviewed_at
            FROM report_reviews WHERE report_id = ? ORDER BY revision DESC
            """, (rs, i) -> new Decision(rs.getInt(1), rs.getString(2), rs.getString(3),
                rs.getString(4), rs.getLong(5)), id);
    }

    private void requireReport(String id, boolean lock) {
        String select = "SELECT report_id FROM field_reports WHERE report_id = ?";
        if (jdbc.queryForList(lock ? select + " FOR UPDATE" : select, String.class, id).isEmpty())
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Report not found");
    }

    @Transactional
    public Decision append(String id, Request input, String subject) {
        if (subject == null || subject.isBlank() || subject.length() > 255)
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Reviewer identity required");
        if (input == null || input.status() == null ||
            !Set.of("PENDING", "VERIFIED", "REJECTED").contains(input.status()) ||
            input.expected_version() == null || input.expected_version() < 0 ||
            input.reason() == null || input.reason().isBlank() || input.reason().length() > 500)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Decision, version and reason required");

        // Lock the parent even for the first decision, when no history row exists yet.
        requireReport(id, true);
        var history = decisions(id);
        Decision latest = history.isEmpty() ? null : history.get(0);
        int version = latest == null ? 0 : latest.revision();
        boolean pending = latest == null || latest.status().equals("PENDING");
        if (version != input.expected_version() || pending == input.status().equals("PENDING"))
            throw conflict();

        var decision = new Decision(version + 1, input.status(), input.reason().strip(),
            subject, System.currentTimeMillis());
        try {
            jdbc.update("""
                INSERT INTO report_reviews (report_id, revision, status, reason, reviewer, reviewed_at)
                VALUES (?, ?, ?, ?, ?, ?)
                """, id, decision.revision(), decision.status(), decision.reason(), subject, decision.reviewed_at());
        } catch (DuplicateKeyException concurrentWrite) {
            throw conflict();
        }
        var source = jdbc.queryForMap("SELECT zone_id, report_type FROM field_reports WHERE report_id = ?", id);
        alerts.onReview(id, decision.revision(), decision.status(), (String) source.get("zone_id"), (String) source.get("report_type"));
        return decision;
    }

    private ResponseStatusException conflict() {
        return new ResponseStatusException(HttpStatus.CONFLICT, "Reload review history before deciding");
    }
}
