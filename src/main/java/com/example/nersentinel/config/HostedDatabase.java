package com.example.nersentinel.config;

import java.net.URI;
import java.util.Map;

/** Convert Render's private Postgres URL to separate JDBC settings. */
public final class HostedDatabase {
    private HostedDatabase() {}

    public static Map<String, Object> properties(String value) {
        if (value == null || value.isBlank()) throw invalid();
        try {
            URI uri = URI.create(value);
            if (!("postgresql".equals(uri.getScheme()) || "postgres".equals(uri.getScheme())) ||
                uri.getHost() == null || uri.getRawQuery() != null || uri.getRawFragment() != null ||
                uri.getPath() == null || !uri.getPath().matches("/[A-Za-z0-9_-]+") ||
                uri.getUserInfo() == null) throw invalid();
            String[] credentials = uri.getUserInfo().split(":", 2);
            if (credentials.length != 2 || credentials[0].isBlank() || credentials[1].isBlank())
                throw invalid();
            int port = uri.getPort() == -1 ? 5432 : uri.getPort();
            if (port < 1 || port > 65535) throw invalid();
            return Map.of(
                "spring.datasource.url", "jdbc:postgresql://" + uri.getHost() + ":" + port + uri.getRawPath(),
                "spring.datasource.username", credentials[0],
                "spring.datasource.password", credentials[1]);
        } catch (IllegalArgumentException error) {
            // URI errors can contain credentials. Never attach the original exception.
            throw invalid();
        }
    }

    private static IllegalArgumentException invalid() {
        return new IllegalArgumentException("A valid private Render PostgreSQL URL is required");
    }
}
