package com.example.nersentinel.roads;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.*;

@Service
public class RoadOperations {
    public static final int RADIUS_METRES = 35;
    public record Release(Integer expected_version, String reason) {}
    public record Clearance(int revision, String reviewer, String reason, long cleared_at) {}
    public record Closure(String report, long verifiedAt, List<Integer> edges) {}
    public record Plan(String sourceHash, long checkedAt, String status, int radiusMetres,
                       List<Closure> closures, int pending, boolean rerouted, List<RoadGraph.Path> routes) {}
    private record Observation(String id, double lat, double lng, String status,
                               String previous, Long verifiedAt, boolean cleared) {}

    private final JdbcTemplate jdbc;
    private final RoadGraph graph;

    private final com.example.nersentinel.alerts.AlertService alerts;
    public RoadOperations(JdbcTemplate jdbc, RoadGraph graph, com.example.nersentinel.alerts.AlertService alerts) {
        this.alerts = alerts;
        this.jdbc = jdbc;
        this.graph = graph;
    }

    // Reopening a report for investigation does not release its last verified closure.
    private List<Observation> observations() {
        return jdbc.query("""
            SELECT f.report_id, f.latitude, f.longitude, current_review.status, last_decision.status,
                   last_decision.reviewed_at, c.cleared_at
            FROM field_reports f
            LEFT JOIN report_reviews current_review ON f.report_id = current_review.report_id
              AND current_review.revision = (SELECT MAX(x.revision) FROM report_reviews x WHERE x.report_id = f.report_id)
            LEFT JOIN report_reviews last_decision ON f.report_id = last_decision.report_id
              AND last_decision.revision = (SELECT MAX(x.revision) FROM report_reviews x
                    WHERE x.report_id = f.report_id AND x.status <> 'PENDING')
            LEFT JOIN road_clearances c ON c.report_id = f.report_id AND c.revision = last_decision.revision
            WHERE LOWER(TRIM(f.report_type)) IN ('road_blockage', 'road_blocked')
              AND f.latitude BETWEEN ? AND ? AND f.longitude BETWEEN ? AND ?
            ORDER BY last_decision.reviewed_at DESC, f.report_id
            """, (rs, n) -> new Observation(rs.getString(1), rs.getDouble(2), rs.getDouble(3),
                rs.getString(4), rs.getString(5), rs.getObject(6, Long.class), rs.getObject(7) != null),
            graph.network().bbox().get(1) - .001, graph.network().bbox().get(3) + .001,
            graph.network().bbox().get(0) - .001, graph.network().bbox().get(2) + .001);
    }

    public Plan plan(String from, String to) {
        if (!graph.hasNode(from) || !graph.hasNode(to) || from.equals(to))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose two different graph nodes");
        long now = System.currentTimeMillis();
        var closures = new ArrayList<Closure>();
        Set<Integer> blocked = new HashSet<>();
        int pending = 0;
        boolean unresolved = false;
        for (var row : observations()) {
            if (row.status == null || "PENDING".equals(row.status)) pending++;
            if (!"VERIFIED".equals(row.previous) || row.cleared) continue;
            var hits = graph.nearby(row.lat, row.lng, RADIUS_METRES);
            if (hits.isEmpty() && !graph.inside(row.lat, row.lng)) continue;
            if (hits.isEmpty()) unresolved = true;
            blocked.addAll(hits);
            closures.add(new Closure(row.id, row.verifiedAt, hits));
        }
        List<RoadGraph.Path> routes = unresolved ? List.of() : graph.alternatives(from, to, blocked);
        String status = unresolved ? "UNMATCHED_BLOCKAGE" : routes.isEmpty() ? "NO_ROUTE" : "CANDIDATES";
        boolean rerouted = !routes.isEmpty() && !blocked.isEmpty() &&
            !Collections.disjoint(graph.shortest(from, to, Set.of(), -1).edges(), blocked);
        return new Plan(graph.network().sourceHash(), now, status, RADIUS_METRES, closures, pending, rerouted, routes);
    }

    public List<Clearance> clearances(String id) {
        return jdbc.query("""
            SELECT revision, reviewer, reason, cleared_at FROM road_clearances
            WHERE report_id = ? ORDER BY revision DESC
            """, (rs, i) -> new Clearance(rs.getInt(1), rs.getString(2), rs.getString(3), rs.getLong(4)), id);
    }

    @Transactional
    public Clearance clear(String id, Release input, String actor) {
        if (actor == null || actor.isBlank() || actor.length() > 255)
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        if (input == null || input.expected_version == null || input.expected_version < 1 || input.reason == null ||
            input.reason.isBlank() || input.reason.length() > 500)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        var types = jdbc.queryForList("SELECT report_type FROM field_reports WHERE report_id = ? FOR UPDATE",
            String.class, id);
        if (types.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        if (!Set.of("road_blockage", "road_blocked").contains(types.get(0).trim().toLowerCase(Locale.ROOT)))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        var latest = jdbc.queryForList("""
            SELECT revision FROM report_reviews WHERE report_id = ? AND status = 'VERIFIED'
            AND revision = (SELECT MAX(revision) FROM report_reviews WHERE report_id = ?)
            """, Integer.class, id, id);
        if (!latest.equals(List.of(input.expected_version)))
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        var event = new Clearance(input.expected_version, actor, input.reason.strip(), System.currentTimeMillis());
        try {
            jdbc.update("""
                INSERT INTO road_clearances (report_id, revision, reviewer, reason, cleared_at)
                VALUES (?, ?, ?, ?, ?)
                """, id, event.revision, actor, event.reason, event.cleared_at);
        } catch (DuplicateKeyException duplicate) {
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        }
        alerts.cancelForClearance(id);
        return event;
    }
}
