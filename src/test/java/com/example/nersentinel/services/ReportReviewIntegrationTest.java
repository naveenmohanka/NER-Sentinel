package com.example.nersentinel.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
    "spring.profiles.active=prod", "spring.datasource.url=jdbc:h2:mem:reviews;DB_CLOSE_DELAY=-1",
    "sentinel.issuer=https://issuer.example", "sentinel.audience=ner-test",
    "sentinel.environment.enabled=false"
})
class ReportReviewIntegrationTest {
    @Value("${local.server.port}") int port;
    @MockitoBean JwtDecoder decoder;
    final HttpClient client = HttpClient.newHttpClient();
    final ObjectMapper mapper = new ObjectMapper();
    String path;
    String report;

    private Jwt token(String scopes) {
        return Jwt.withTokenValue("fixture").header("alg", "RS256").subject("operator-1")
            .claim("scope", scopes).build();
    }

    @BeforeEach
    void submitReport() throws Exception {
        when(decoder.decode("reader")).thenReturn(token("reports.read"));
        when(decoder.decode("writer")).thenReturn(token("reports.write"));
        when(decoder.decode("partial")).thenReturn(token("reports.review"));
        when(decoder.decode("officer")).thenReturn(token("alerts.manage"));
        when(decoder.decode("citizen")).thenReturn(token("alerts.receive"));
        when(decoder.decode("both")).thenReturn(token("reports.read reports.review"));
        report = """
            {"client_report_id":"%s","device_id":"mobile","report_type":"LANDSLIDE",
            "lat":27.3314,"lng":88.6138,"timestamp":1700000000000}
            """.formatted(UUID.randomUUID());
        var receipt = send("", "writer", report);
        assertEquals(200, receipt.statusCode());
        path = "/" + json(receipt).get("report_id").asString();
    }

    private JsonNode json(HttpResponse<String> response) {
        return mapper.readTree(response.body());
    }

    private HttpRequest request(String suffix, String role, String body) {
        var api = "http://localhost:" + port + "/api/v1/reports";
        var req = HttpRequest.newBuilder(URI.create(api + suffix));
        if (role != null) req.header("Authorization", "Bearer " + role);
        if (body != null) req.header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body));
        return req.build();
    }

    private HttpResponse<String> send(String suffix, String role, String body) throws Exception {
        return client.send(request(suffix, role, body), HttpResponse.BodyHandlers.ofString());
    }

    private String decision(String status, int version) {
        return """
            {"status":"%s","expected_version":%d,"reason":"Checked field notes","reviewer":"spoof"}
            """.formatted(status, version);
    }

    @Test
    void previewAndDecisionsRequireBothScopes() throws Exception {
        assertEquals(401, send(path + "/reviews", null, null).statusCode());
        assertEquals(200, send("", "reader", null).statusCode());
        for (String role : List.of("reader", "writer", "partial")) {
            assertEquals(403, send(path + "/reviews", role, null).statusCode());
            assertEquals(403, send(path + "/clearances", role, null).statusCode());
            assertEquals(403, send(path + "/clearances", role, decision("VERIFIED", 1)).statusCode());
            assertEquals(403, send(path + "/preview", role, null).statusCode());
            assertEquals(403, send(path + "/reviews", role, decision("VERIFIED", 0)).statusCode());
        }
        assertEquals(404, send(path + "/preview", "both", null).statusCode());
        assertEquals(404, send("/absent/reviews", "both", decision("REJECTED", 0)).statusCode());
    }

    @Test
    void correctedDecisionsHaveHistoryAndMobileRetryPreservesVersion() throws Exception {
        String url = path + "/reviews";
        assertEquals(0, json(send(url, "both", null)).size());
        assertEquals(400, send(url, "both", decision("INVALID", 0)).statusCode());
        assertEquals(400, send(url, "both", decision("VERIFIED", 0).replace("Checked field notes", " ")).statusCode());
        assertEquals(409, send(url, "both", decision("PENDING", 0)).statusCode());
        assertEquals(200, send(url, "both", decision("VERIFIED", 0)).statusCode());
        assertEquals(409, send(url, "both", decision("REJECTED", 1)).statusCode());
        assertEquals(200, send(url, "both", decision("PENDING", 1)).statusCode());
        assertEquals(200, send(url, "both", decision("REJECTED", 2)).statusCode());
        var retry = json(send("", "writer", report));
        assertTrue(retry.get("duplicate").asBoolean());
        assertEquals(path, "/" + retry.get("report_id").asString());
        var history = json(send(url, "both", null));
        assertEquals(3, history.size());
        assertEquals("operator-1", history.get(0).get("reviewer").asString());
        assertEquals("VERIFIED", history.get(2).get("status").asString());
        assertEquals("PENDING", history.get(1).get("status").asString());
        for (JsonNode row : json(send("", "reader", null))) {
            if (path.equals("/" + row.get("report_id").asString())) {
                assertEquals(3, row.get("review_version").asInt());
                assertEquals("REJECTED", row.get("review_status").asString());
                return;
            }
        }
        fail("Report missing from the queue");
    }

    @Test
    void authenticatedRoadPlanningAndClearance() throws Exception {
        var url = "http://localhost:" + port + "/api/v1/roads/plan?from=603492781&to=1430261902";
        var req = HttpRequest.newBuilder(URI.create(url));
        assertEquals(401, client.send(req.build(), HttpResponse.BodyHandlers.ofString()).statusCode());
        req.header("Authorization", "Bearer reader");
        assertEquals(200, client.send(req.build(), HttpResponse.BodyHandlers.ofString()).statusCode());
        var newRoad = report.replace("LANDSLIDE", "ROAD_BLOCKED")
            .replace(mapper.readTree(report).get("client_report_id").asString(), UUID.randomUUID().toString());
        String id = "/" + json(send("", "writer", newRoad)).get("report_id").asString();
        String release = "{\"expected_version\":1,\"reason\":\"Crew confirmed reopening\"}";
        assertEquals(409, send(id + "/clearances", "both", release).statusCode());
        assertEquals(200, send(id + "/reviews", "both", decision("VERIFIED", 0)).statusCode());
        assertEquals(400, send(id + "/clearances", "both", release.replace("Crew confirmed reopening", " ")).statusCode());
        var result = send(id + "/clearances", "both", release);
        assertEquals(200, result.statusCode());
        assertEquals("operator-1", json(result).get("reviewer").asString());
        assertEquals(409, send(id + "/clearances", "both", release).statusCode());
    }

    @Test
    void alertScopesAreSeparated() throws Exception {
        String base = "http://localhost:" + port + "/api/v1/alerts";
        for (String endpoint : List.of("", "/inbox")) {
            var plain = HttpRequest.newBuilder(URI.create(base + endpoint)).build();
            assertEquals(401, client.send(plain, HttpResponse.BodyHandlers.ofString()).statusCode());
            for (String role : List.of("reader", "officer", "citizen")) {
                var req = HttpRequest.newBuilder(URI.create(base + endpoint))
                    .header("Authorization", "Bearer " + role).build();
                boolean allowed = endpoint.isEmpty() ? role.equals("officer") : role.equals("citizen");
                assertEquals(allowed ? 200 : 403, client.send(req, HttpResponse.BodyHandlers.ofString()).statusCode());
            }
        }
    }

    @Test
    void concurrentDecisionsProduceOneConflict() throws Exception {
        String url = path + "/reviews";
        var writes = List.of("VERIFIED", "REJECTED").stream().map(status ->
            client.sendAsync(request(url, "both", decision(status, 0)), HttpResponse.BodyHandlers.ofString())).toList();
        assertEquals(List.of(200, 409), writes.stream().map(CompletableFuture::join)
            .map(HttpResponse::statusCode).sorted().toList());
        assertEquals(1, json(send(url, "both", null)).size());
    }
}
