package com.example.nersentinel.roads;

import com.example.nersentinel.services.ReportReviewService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {"spring.profiles.active=test","spring.datasource.url=jdbc:h2:mem:roads"})
@Transactional
class RoadOperationsTest {
    @Autowired RoadOperations roads;
    @Autowired ReportReviewService reviews;
    @Autowired JdbcTemplate jdbc;
    private static final String FROM = "603492781", TO = "1430261902";

    private String report(String type, double lat, double lng) {
        String id = UUID.randomUUID().toString();
        jdbc.update("""
            INSERT INTO field_reports
            (report_id, client_report_id, device_id, latitude, longitude, report_type, captured_at,
             offline_synced, received_at) VALUES (?, ?, 'fixture', ?, ?, ?, 1, FALSE, 2)
            """, id, id, lat, lng, type);
        return id;
    }

    private void review(String id, int version, String state) {
        reviews.append(id, new ReportReviewService.Request(state, "Field check", version), "operator");
    }

    @Test
    void verifiedBlockageChangesTheRouteAndReopeningDoesNotSilentlyClearIt() {
        String id = report("road_blockage", 27.3335593, 88.6162829);
        var initial = roads.plan(FROM, TO);
        assertEquals(1, initial.pending());
        assertEquals(822, initial.routes().get(0).metres());
        assertEquals(2, initial.routes().size());
        assertNotEquals(initial.routes().get(0).edges(), initial.routes().get(1).edges());
        review(id, 0, "VERIFIED");
        var changed = roads.plan(FROM, TO);
        assertTrue(changed.rerouted());
        assertEquals(1766, changed.routes().get(0).metres());
        assertEquals(3, changed.closures().get(0).edges().size());
        for (var route : changed.routes())
            assertTrue(Collections.disjoint(route.edges(), changed.closures().get(0).edges()));
        review(id, 1, "PENDING");
        assertTrue(roads.plan(FROM, TO).rerouted());
        review(id, 2, "REJECTED");
        assertEquals(initial.routes(), roads.plan(FROM, TO).routes());
    }

    @Test
    void duplicateSiteNeedsBothClearancesAndNewVerificationIsIndependent() {
        var ids = List.of(report("ROAD_BLOCKED", 27.3340199, 88.6163943),
                          report("road_blockage", 27.3340199, 88.6163943));
        for (var id : ids) review(id, 0, "VERIFIED");
        assertEquals("NO_ROUTE", roads.plan(FROM, TO).status());
        var release = new RoadOperations.Release(1, "Field crew confirmed reopening");
        roads.clear(ids.get(0), release, "operator");
        assertTrue(roads.plan(FROM, TO).routes().isEmpty());
        roads.clear(ids.get(1), release, "operator");
        assertEquals("CANDIDATES", roads.plan(FROM, TO).status());
        assertEquals("operator", roads.clearances(ids.get(1)).get(0).reviewer());
        review(ids.get(1), 1, "PENDING");
        review(ids.get(1), 2, "VERIFIED");
        assertTrue(roads.plan(FROM, TO).routes().isEmpty());
        assertThrows(ResponseStatusException.class, () -> roads.clear(ids.get(1), release, "operator"));
    }

    @Test
    void noFallbackOnUnmatchedVerifiedBlockOrInvalidEndpoint() {
        review(report("MAJOR_LANDSLIDE", 27.3335593, 88.6162829), 0, "VERIFIED");
        review(report("ROAD_BLOCKED", 28, 89), 0, "VERIFIED");
        assertTrue(roads.plan(FROM, TO).closures().isEmpty());
        review(report("ROAD_BLOCKED", 27.3001, 88.5851), 0, "VERIFIED");
        var result = roads.plan(FROM, TO);
        assertEquals("UNMATCHED_BLOCKAGE", result.status());
        assertTrue(result.routes().isEmpty());
        assertThrows(ResponseStatusException.class, () -> roads.plan("outside", TO));
        assertThrows(ResponseStatusException.class, () -> roads.plan(TO, TO));
    }
}
