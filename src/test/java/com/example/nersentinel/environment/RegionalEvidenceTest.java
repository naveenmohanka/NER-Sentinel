package com.example.nersentinel.environment;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.beans.factory.annotation.Value;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
    "spring.datasource.url=jdbc:h2:mem:regional-test;DB_CLOSE_DELAY=-1",
    "spring.profiles.active=test",
    "sentinel.environment.enabled=false"
})
class RegionalEvidenceTest {
    @Value("${local.server.port}") int port;

    @Test
    void servesBundledEvidenceAndLeavesPriorityUnassessed() throws Exception {
        var client = HttpClient.newHttpClient();
        var mapper = new ObjectMapper();
        String api = "http://localhost:" + port + "/api/v1/";
        var response = client.send(HttpRequest.newBuilder(URI.create(api + "evidence/gangtok")).build(),
            HttpResponse.BodyHandlers.ofString());
        assertEquals(200, response.statusCode());
        var body = mapper.readTree(response.body());
        assertEquals(9, body.get("records").size());
        assertEquals(5, body.get("runs").size());
        assertEquals(15, body.get("grid").get("rows").size());
        var zones = client.send(HttpRequest.newBuilder(URI.create(api + "zones")).build(),
            HttpResponse.BodyHandlers.ofString());
        assertEquals(200, zones.statusCode());
        var first = mapper.readTree(zones.body()).get(0);
        assertEquals("ZONE-A", first.get("zone_id").asString());
        assertEquals(5, first.get("baseline_susceptibility").asInt());
        assertEquals("NASA_GSFC_GLOBAL_2017", first.get("susceptibility_source").asString());
        assertEquals("UNASSESSED", first.get("operational_priority").asString());
        assertTrue(first.get("hazard_risk").isNull());
    }

    @Test
    void samplesFromNorthWestAndDoesNotClampMissingCells() {
        var grid = new RegionalEvidence.Grid(80, 28, 0.5,
            List.of(List.of(1, 2), List.of(3, 0)));
        assertEquals(1, grid.at(28, 80));
        assertEquals(2, grid.at(27.8, 80.6));
        assertEquals(3, grid.at(27.5, 80));
        assertNull(grid.at(27.5, 80.5));
        assertNull(grid.at(27, 80));
        assertNull(grid.at(28, 81));
        assertNull(grid.at(28, 79.9999));
        assertNull(grid.at(Double.NaN, 80));
    }
}
