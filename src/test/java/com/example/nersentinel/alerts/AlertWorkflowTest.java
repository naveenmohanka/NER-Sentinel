package com.example.nersentinel.alerts;

import com.example.nersentinel.services.ReportReviewService;
import com.example.nersentinel.services.RiskEngineService;
import com.example.nersentinel.models.ReportRequest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {"spring.profiles.active=test", "spring.datasource.url=jdbc:h2:mem:alert-test"})
@Transactional
class AlertWorkflowTest {
    @Autowired RiskEngineService reports;
    @Autowired ReportReviewService reviews;
    @Autowired AlertService alerts;
    @Autowired org.springframework.jdbc.core.JdbcTemplate db;

    @Test
    void approvalAcknowledgementAndSourceReopen() {
        var request = new ReportRequest();
        request.setClient_report_id("alert-test");
        request.setDevice_id("fixture");
        request.setReport_type("road_blockage");
        request.setLat(27.3314);
        request.setLng(88.6138);
        request.setTimestamp(1700000000000L);
        String report = (String) reports.processReport(request, null).get("report_id");
        assertTrue(alerts.list(true).isEmpty());
        reviews.append(report, new ReportReviewService.Request("VERIFIED", "Field check", 0), "reviewer");
        var candidate = alerts.list(false).get(0);
        String id = (String) candidate.get("id");
        assertEquals("PENDING", candidate.get("status"));
        assertTrue(alerts.list(true).isEmpty());
        assertThrows(ResponseStatusException.class, () -> alerts.acknowledge(id, "citizen"));
        assertThrows(ResponseStatusException.class, () -> alerts.act(id,
            new AlertService.Action("APPROVE", "Checked", 0), "officer"));
        alerts.act(id, new AlertService.Action("APPROVE", "Checked", 1), "officer");
        assertEquals(1, alerts.list(true).size());
        assertEquals(1, db.queryForObject("SELECT COUNT(*) FROM alert_push_outbox WHERE alert_id = ? AND kind = 'APPROVE'", Integer.class, id));
        assertEquals(3, ((Map<?,?>) alerts.list(true).get(0).get("messages")).size());
        alerts.acknowledge(id, "citizen");
        alerts.acknowledge(id, "citizen");
        assertEquals(1, alerts.list(false).get(0).get("acknowledgements"));
        reviews.append(report, new ReportReviewService.Request("PENDING", "Recheck", 1), "reviewer");
        assertTrue(alerts.list(true).isEmpty());
        assertEquals(1, db.queryForObject("SELECT COUNT(*) FROM alert_push_outbox WHERE alert_id = ? AND kind = 'CANCEL'", Integer.class, id));
        assertEquals(3, alerts.history(id).size());
        assertThrows(ResponseStatusException.class, () -> alerts.acknowledge(id, "citizen"));
    }

    @Test
    void cancellationAndUnassignedReports() {
        alerts.onReview("absent", 1, "VERIFIED", null, "landslide");
        assertTrue(alerts.list(false).isEmpty());
        var request = new ReportRequest();
        request.setClient_report_id("cancel-test");
        request.setDevice_id("fixture");
        request.setReport_type("landslide");
        request.setLat(27.3314);
        request.setLng(88.6138);
        request.setTimestamp(1700000000000L);
        String report = (String) reports.processReport(request, null).get("report_id");
        reviews.append(report, new ReportReviewService.Request("VERIFIED", "Field check", 0), "reviewer");
        String id = (String) alerts.list(false).get(0).get("id");
        alerts.act(id, new AlertService.Action("CANCEL", "Duplicate incident", 1), "officer");
        assertTrue(alerts.list(true).isEmpty());
        assertEquals("CANCELLED", alerts.list(false).get(0).get("status"));
    }
}
