package com.example.nersentinel.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
    "spring.profiles.active=prod,dev",
    "spring.datasource.url=jdbc:h2:mem:mixed-security;DB_CLOSE_DELAY=-1",
    "sentinel.issuer=https://issuer.example",
    "sentinel.audience=ner-test",
    "sentinel.environment.enabled=false"
})
class MixedProfileSecurityTest {
    @Value("${local.server.port}") int port;
    @MockitoBean JwtDecoder decoder;
    private final HttpClient client = HttpClient.newHttpClient();

    private HttpResponse<String> request(String path, String token, String body) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/v1/" + path));
        if (token != null) request.header("Authorization", "Bearer " + token);
        if (body != null) request.header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(body));
        return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    @Test void productionStillRequiresScopesAndRecordsJwtSubject() throws Exception {
        when(decoder.decode("operator")).thenReturn(Jwt.withTokenValue("operator")
            .header("alg", "RS256").subject("real-operator")
            .claim("scope", "reports.read reports.write reports.review").build());
        assertEquals(200, request("zones", null, null).statusCode());
        assertEquals(401, request("reports", null, null).statusCode());
        String report = """
            {"client_report_id":"mixed-profile","device_id":"test","report_type":"landslide",
             "lat":27.3314,"lng":88.6138,"timestamp":1700000000000}
            """;
        assertEquals(401, request("reports", null, report).statusCode());
        var receipt = request("reports", "operator", report);
        assertEquals(200, receipt.statusCode());
        String id = new tools.jackson.databind.ObjectMapper().readTree(receipt.body()).get("report_id").asString();
        var decision = request("reports/" + id + "/reviews", "operator",
            "{\"status\":\"VERIFIED\",\"expected_version\":0,\"reason\":\"Test exercise\"}");
        assertEquals(200, decision.statusCode());
        assertEquals("real-operator", new tools.jackson.databind.ObjectMapper()
            .readTree(decision.body()).get("reviewer").asString());
    }
}
