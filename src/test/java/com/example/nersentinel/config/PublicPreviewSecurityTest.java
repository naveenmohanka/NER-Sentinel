package com.example.nersentinel.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
    "spring.profiles.active=public-preview", "spring.datasource.url=jdbc:h2:mem:public-preview",
    "sentinel.environment.enabled=false", "sentinel.push.enabled=false"
})
class PublicPreviewSecurityTest {
    @Value("${local.server.port}") int port;
    private final HttpClient client = HttpClient.newHttpClient();

    private int status(String path, boolean post) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/v1/" + path));
        if (post) request.POST(HttpRequest.BodyPublishers.ofString("{}"))
            .header("Content-Type", "application/json");
        return client.send(request.build(), HttpResponse.BodyHandlers.discarding()).statusCode();
    }

    @Test void onlyPublicReadRoutesAreAvailable() throws Exception {
        assertEquals(200, status("zones", false));
        assertEquals(200, status("roads/network", false));
        for (String path : new String[]{"reports", "alerts", "alerts/inbox", "roads/plan"})
            assertEquals(403, status(path, false), path);
        assertEquals(403, status("reports", true));
        assertEquals(403, status("alerts", true));
    }
}
