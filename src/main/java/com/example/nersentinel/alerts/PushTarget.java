package com.example.nersentinel.alerts;

import java.util.Map;
import java.util.HashMap;
import org.springframework.core.env.Environment;

final class PushTarget {
    private final String token;
    private PushTarget(String token) { this.token = token; }

    static PushTarget from(Environment env, String project) {
        boolean rehearsal = env.getProperty("sentinel.push.rehearsal", Boolean.class, false);
        String address = env.getProperty("sentinel.push.rehearsal-token", "");
        if (!rehearsal) {
            if (!address.isEmpty()) throw new IllegalStateException("Single-device target requires rehearsal mode");
            return new PushTarget("");
        }
        if (!env.matchesProfiles("dev | test") || env.matchesProfiles("prod") ||
            !"ner-sentinel-pilot-test".equals(project) ||
            !"127.0.0.1".equals(env.getProperty("server.address")) ||
            !env.getProperty("spring.datasource.url", "").matches("jdbc:h2:mem:rehearsal_[a-f0-9]{32}") ||
            !address.matches("[A-Za-z0-9_:.=-]{20,4096}")) {
            throw new IllegalStateException("Rehearsal requires an isolated local database and one valid test installation");
        }
        return new PushTarget(address);
    }

    Map<String, Object> message(Map<String, String> data) {
        if (token.isEmpty()) {
            return Map.of("topic", "ner_sentinel_pilot", "data", data,
                "android", Map.of("priority", "normal", "ttl", "300s"));
        }
        var temporary = new HashMap<>(data);
        if (temporary.containsKey("expires_at")) {
            long expiry = Long.parseLong(temporary.get("expires_at"));
            temporary.put("expires_at", Long.toString(Math.min(expiry, System.currentTimeMillis() + 180000)));
        }
        return Map.of("token", token, "data", temporary, "android", Map.of("priority", "normal",
            "ttl", "90s", "restricted_package_name", "com.kiit.nersentinel"));
    }
}
