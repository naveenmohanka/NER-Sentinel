package com.example.nersentinel.alerts;

import com.google.auth.oauth2.GoogleCredentials;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.Map;
import java.util.List;

@Component
@ConditionalOnProperty(name = "sentinel.push.enabled", havingValue = "true")
public class FcmSender {
    private final String project;
    private final PushTarget target;
    private final ObjectMapper mapper;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private GoogleCredentials credentials;

    public FcmSender(@Value("${sentinel.push.project-id}") String project, ObjectMapper mapper, Environment env) {
        if (!project.matches("[a-z][a-z0-9-]{4,28}[a-z0-9]"))
            throw new IllegalArgumentException("A valid FCM project ID is required");
        this.project = project;
        this.mapper = mapper;
        this.target = PushTarget.from(env, project);
    }

    private synchronized Map<String, List<String>> headers(URI uri) throws Exception {
        if (credentials == null) credentials = GoogleCredentials.getApplicationDefault()
            .createScoped(List.of("https://www.googleapis.com/auth/firebase.messaging"));
        // Includes ADC quota-project metadata where configured.
        return credentials.getRequestMetadata(uri);
    }

    public void send(String alert, int revision, String kind, long expires) throws Exception {
        var data = Map.of("alert_id", alert, "revision", Integer.toString(revision),
            "kind", kind, "expires_at", Long.toString(expires));
        var message = target.message(data);
        String body = mapper.writeValueAsString(Map.of("message", message));
        var uri = URI.create("https://fcm.googleapis.com/v1/projects/" + project + "/messages:send");
        var request = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(20))
            .header("Content-Type", "application/json");
        headers(uri).forEach((name, values) -> values.forEach(value -> request.header(name, value)));
        var response = http.send(request.POST(HttpRequest.BodyPublishers.ofString(body)).build(),
            HttpResponse.BodyHandlers.discarding());
        if (response.statusCode() / 100 != 2) {
            throw PushDeliveryException.forStatus(response.statusCode(),
                response.headers().firstValue("Retry-After").orElse(null), System.currentTimeMillis());
        }
    }
}
