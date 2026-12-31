package com.example.nersentinel.environment;

import org.junit.jupiter.api.Test;
import java.time.Instant;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.Mockito.*;

class EnvironmentalServiceTest {
    @Test
    void failureNeverLeavesCachedDataMarkedFresh() {
        var client = mock(OpenMeteoClient.class);
        var snapshot = new EnvironmentalSnapshot("test", "FRESH", Instant.now().getEpochSecond(),
            1L, 2.0, 3.0, 4.0, 5.0);
        when(client.fetch(anyDouble(), anyDouble())).thenReturn(snapshot).thenThrow(new RuntimeException());
        var service = new EnvironmentalService(client, true);
        service.refresh();
        assertEquals("FRESH", service.get("ZONE-A").status());
        service.refresh();
        assertEquals("CACHED", service.get("ZONE-A").status());
        assertFalse(service.get("ZONE-A").usable());
    }
}
