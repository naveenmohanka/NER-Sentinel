package com.example.nersentinel.environment;

import org.junit.jupiter.api.Test;
import java.time.Instant;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class OpenMeteoClientTest {
    private Map<String, Object> weather(long hour, boolean gap) {
        List<Long> time = new ArrayList<>();
        List<Double> rain = new ArrayList<>(), showers = new ArrayList<>();
        for (int i = -71; i <= 24; i++) {
            time.add(hour + i * 3600L);
            rain.add(gap && i == -2 ? null : 1.0);
            showers.add(0.5);
        }
        return Map.of("hourly_units", Map.of("rain", "mm", "showers", "mm"),
            "hourly", Map.of("time", time, "rain", rain, "showers", showers));
    }

    @Test
    void sumsPrecedingHoursAndForecastSeparately() {
        Instant now = Instant.parse("2026-06-01T12:15:00Z");
        long hour = Instant.parse("2026-06-01T12:00:00Z").getEpochSecond();
        var s = OpenMeteoClient.parse(weather(hour, false), Map.of("elevation", List.of(1200)), now);
        assertEquals("FRESH", s.status());
        assertEquals(36.0, s.liquid_24h_mm().doubleValue(), 0.00001);
        assertEquals(108.0, s.liquid_72h_mm().doubleValue(), 0.00001);
        assertEquals(36.0, s.forecast_liquid_24h_mm().doubleValue(), 0.00001);
        assertTrue(s.usable());
    }

    @Test
    void missingHoursOrElevationCannotProduceModelInput() {
        Instant now = Instant.parse("2026-06-01T12:00:00Z");
        var s = OpenMeteoClient.parse(weather(now.getEpochSecond(), true), null, now);
        assertNull(s.liquid_24h_mm());
        assertNull(s.elevation_m());
        assertFalse(s.usable());
    }
}
