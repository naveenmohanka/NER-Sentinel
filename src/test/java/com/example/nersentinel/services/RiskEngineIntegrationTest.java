package com.example.nersentinel.services;

import com.example.nersentinel.models.ReportRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:sentinel-test;DB_CLOSE_DELAY=-1",
    "spring.profiles.active=test"
})
class RiskEngineIntegrationTest {
    @Autowired RiskEngineService engine;
    @Autowired JdbcTemplate jdbc;
    @Autowired ImageStore images;

    @BeforeEach
    void clearReports() { jdbc.update("DELETE FROM field_reports"); }

    private ReportRequest report(double lat, double lng) {
        ReportRequest r = new ReportRequest();
        r.setClient_report_id("client-1");
        r.setDevice_id("test-device");
        r.setLat(lat);
        r.setLng(lng);
        r.setReport_type("LANDSLIDE");
        r.setTimestamp(1700000000000L);
        return r;
    }

    @Test
    void retryReturnsSameReceiptWithoutDuplicate() {
        var request = report(27.3314, 88.6138);
        var first = engine.processReport(request, null);
        var second = engine.processReport(request, null);
        assertEquals("ZONE-A", first.get("zone_id"));
        assertEquals(first.get("report_id"), second.get("report_id"));
        assertEquals(true, second.get("duplicate"));
        assertEquals(1, engine.getAllReports().size());
    }

    @Test
    void retryCannotReplaceOrDropPhotoEvidence() throws Exception {
        var bytes = new java.io.ByteArrayOutputStream();
        javax.imageio.ImageIO.write(new java.awt.image.BufferedImage(20, 20,
            java.awt.image.BufferedImage.TYPE_INT_RGB), "png", bytes);
        String original = images.save(new org.springframework.mock.web.MockMultipartFile("image", bytes.toByteArray()));
        String retry = images.save(new org.springframework.mock.web.MockMultipartFile("image", bytes.toByteArray()));
        try {
            var request = report(27.3314, 88.6138);
            var first = engine.processReport(request, original);
            assertEquals(first.get("report_id"), engine.processReport(request, retry).get("report_id"));
            assertThrows(ResponseStatusException.class, () -> engine.processReport(request, null));
        } finally {
            images.remove(original);
            images.remove(retry);
        }
    }

    @Test
    void outsideZoneIsNotAssignedToZoneA() {
        assertNull(engine.processReport(report(20, 80), null).get("zone_id"));
        assertEquals(0, engine.getZoneById("ZONE-A").getCommunity_reports());
    }

    @Test
    void rejectsInvalidCoordinatesAndConflictingIds() {
        assertThrows(ResponseStatusException.class, () -> engine.processReport(report(91, 80), null));
        engine.processReport(report(27.3314, 88.6138), null);
        assertThrows(ResponseStatusException.class, () -> engine.processReport(report(27.332, 88.6138), null));
    }

    @Test
    void reportsDoNotCreateAnUnvalidatedHazardScore() {
        assertNull(engine.getZoneById("ZONE-A").getHazard_risk());
        engine.processReport(report(27.3314, 88.6138), null);
        var zone = engine.getZoneById("ZONE-A");
        assertNull(zone.getHazard_risk());
        assertNull(zone.getExperimental_probability());
        assertEquals("UNASSESSED", zone.getOperational_priority());
        assertEquals(1, zone.getCommunity_reports());
    }
}
