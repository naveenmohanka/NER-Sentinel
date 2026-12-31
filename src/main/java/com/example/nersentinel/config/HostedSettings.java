package com.example.nersentinel.config;

import java.net.URI;

/** Fail closed when the hosted profile lacks its public security configuration. */
public final class HostedSettings {
    private HostedSettings() {}

    public static void validate(String issuer, String audience, String origins) {
        requireHttps(issuer, false);
        if (audience == null || audience.isBlank()) throw invalid();
        if (origins == null || origins.isBlank()) throw invalid();
        for (String origin : origins.split(",", -1)) requireHttps(origin.trim(), true);
    }

    private static void requireHttps(String value, boolean origin) {
        try {
            URI uri = URI.create(value);
            if (!"https".equals(uri.getScheme()) || uri.getHost() == null ||
                uri.getUserInfo() != null || uri.getQuery() != null || uri.getFragment() != null ||
                (origin && uri.getRawPath() != null && !uri.getRawPath().isEmpty())) throw invalid();
        } catch (RuntimeException error) {
            throw invalid();
        }
    }

    private static IllegalArgumentException invalid() {
        return new IllegalArgumentException("Hosted OIDC issuer, audience and exact HTTPS CORS origins are required");
    }
}
