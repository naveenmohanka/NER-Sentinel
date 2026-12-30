package com.example.nersentinel.alerts;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.JsonNode;
import java.net.URI;
import java.net.http.*;
import java.util.Map;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
    "spring.profiles.active=test", "spring.datasource.url=jdbc:h2:mem:push-flow",
    "sentinel.push.enabled=true", "sentinel.push.interval-ms=600000",
    "sentinel.environment.enabled=false"
})
class PushWorkflowIntegrationTest {
    @Value("${local.server.port}") int port;
    @Autowired PushWorker worker;
    @MockitoBean FcmSender sender;
    final ObjectMapper json = new ObjectMapper();
    final HttpClient http = HttpClient.newHttpClient();

    JsonNode api(String path, Object payload, int expected) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/v1/" + path));
        if (payload != null) request.header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(payload)));
        var result = http.send(request.build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(expected, result.statusCode());
        return result.body().isEmpty() ? null : json.readTree(result.body());
    }

    @Test void reportReviewApprovalWorkerInboxAndCancellation() throws Exception {
        var receipt = api("reports", Map.of("client_report_id", UUID.randomUUID().toString(),
            "device_id", "synthetic-test", "lat", 27.3314, "lng", 88.6138,
            "report_type", "road_blockage", "timestamp", System.currentTimeMillis()), 200);
        String report = receipt.get("report_id").asString();
        api("reports/" + report + "/reviews",
            Map.of("status", "VERIFIED", "expected_version", 0, "reason", "Synthetic exercise"), 200);
        var candidate = api("alerts", null, 200).get(0);
        String alert = candidate.get("id").asString();
        long expires = candidate.get("expiresAt").asLong();
        assertEquals("PENDING", candidate.get("status").asString());
        assertEquals(0, api("alerts/inbox", null, 200).size());
        worker.tick();
        verifyNoInteractions(sender);

        api("alerts/" + alert + "/actions", Map.of("action", "APPROVE", "version", 1, "reason", "Exercise"), 200);
        // Stale repeat must not enqueue a second approval.
        api("alerts/" + alert + "/actions", Map.of("action", "APPROVE", "version", 1, "reason", "Exercise"), 409);
        worker.tick();
        worker.tick();
        verify(sender, times(1)).send(alert, 2, "APPROVE", expires);
        assertEquals(alert, api("alerts/inbox", null, 200).get(0).get("id").asString());
        api("alerts/" + alert + "/ack", Map.of(), 200);
        assertEquals(1, api("alerts", null, 200).get(0).get("acknowledgements").asInt());
        assertEquals("SENT", api("alerts/delivery", null, 200).get(0).get("state").asString());

        api("alerts/" + alert + "/actions", Map.of("action", "CANCEL", "version", 2, "reason", "End exercise"), 200);
        worker.tick();
        verify(sender, times(1)).send(alert, 3, "CANCEL", expires);
        assertEquals(0, api("alerts/inbox", null, 200).size());
        verifyNoMoreInteractions(sender);
    }
}
