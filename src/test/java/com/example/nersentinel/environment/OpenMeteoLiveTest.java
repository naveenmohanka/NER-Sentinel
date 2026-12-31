package com.example.nersentinel.environment;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named = "SENTINEL_LIVE_SMOKE", matches = "true")
class OpenMeteoLiveTest {
    @Test
    void publicForecastAndElevationAreUsable() {
        var snapshot = new OpenMeteoClient().fetch(27.3314, 88.6138);
        assertTrue(snapshot.usable(), "Provider returned incomplete environmental inputs");
        assertNotNull(snapshot.retrieved_at());
    }
}
