package com.example.nersentinel.alerts;

import com.google.auth.oauth2.GoogleCredentials;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.Map;
import java.util.List;

/** Sends opaque identifiers to the opt-in pilot topic. */
@Component
@ConditionalOnProperty(name = "sentinel.push.enabled", havingValue = "true")
public class FcmSender {
    private final String project;
    private final ObjectMapper mapper;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private GoogleCredentials credentials;

    public FcmSender(@Value("${sentinel.push.project-id}") String project, ObjectMapper mapper) {
        if (!project.matches("[a-z][a-z0-9-]{4,28}[a-z0-9]"))
            throw new IllegalArgumentException("A valid FCM project ID is required");
        this.project = project;
        this.mapper = mapper;
    }

    private synchronized String token() throws Exception {
        if (credentials == null) credentials = GoogleCredentials.getApplicationDefault()
            .createScoped(List.of("https://www.googleapis.com/auth/firebase.messaging"));
        credentials.refreshIfExpired();
        return credentials.getAccessToken().getTokenValue();
    }

    public void send(String alert, int revision, String kind, long expires) throws Exception {
        var data = Map.of("alert_id", alert, "revision", Integer.toString(revision),
            "kind", kind, "expires_at", Long.toString(expires));
        var message = Map.of("topic", "ner_sentinel_pilot", "data", data,
            "android", Map.of("priority", "normal", "ttl", "300s"));
        String body = mapper.writeValueAsString(Map.of("message", message));
        var request = HttpRequest.newBuilder(URI.create("https://fcm.googleapis.com/v1/projects/" + project + "/messages:send"))
            .timeout(Duration.ofSeconds(20)).header("Authorization", "Bearer " + token())
            .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body)).build();
        int code = http.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
        if (code / 100 != 2) throw new IllegalStateException("FCM HTTP " + code);
    }
}