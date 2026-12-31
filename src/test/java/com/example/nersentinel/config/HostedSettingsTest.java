package com.example.nersentinel.config;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HostedSettingsTest {
    @Test void acceptsHttpsIssuerAndExactOrigins() {
        assertDoesNotThrow(() -> HostedSettings.validate("https://id.example.org/realms/sentinel",
            "ner-sentinel", "https://dashboard.example.org, https://other.example.org"));
    }

    @Test void rejectsMissingAndUnsafeValues() {
        for (String origin : new String[]{null, "", "*", "http://dashboard.example.org",
            "https://dashboard.example.org/path", "https://user@dashboard.example.org"}) {
            assertThrows(IllegalArgumentException.class, () ->
                HostedSettings.validate("https://id.example.org", "audience", origin));
        }
        assertThrows(IllegalArgumentException.class, () ->
            HostedSettings.validate("http://id.example.org", "audience", "https://dashboard.example.org"));
        assertThrows(IllegalArgumentException.class, () ->
            HostedSettings.validate("https://id.example.org", "", "https://dashboard.example.org"));
    }
}
