package com.example.nersentinel.environment;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class EnvironmentalService {
    private static final Logger log = LoggerFactory.getLogger(EnvironmentalService.class);
    private final OpenMeteoClient client;
    private final boolean enabled;
    private final Map<String, EnvironmentalSnapshot> snapshots = new ConcurrentHashMap<>();

    public EnvironmentalService(OpenMeteoClient client, @Value("${sentinel.environment.enabled:false}") boolean enabled) {
        this.client = client;
        this.enabled = enabled;
    }

    @Scheduled(fixedDelayString = "${sentinel.environment.refresh-ms:1800000}")
    public void refresh() {
        if (!enabled) return;
        // Zone centres are fixed server-side; callers cannot use this as a proxy.
        refresh("ZONE-A", 27.3314, 88.6138);
        refresh("ZONE-B", 27.3250, 88.5940);
        refresh("ZONE-C", 27.3100, 88.5900);
    }

    private void refresh(String zone, double lat, double lng) {
        try {
            snapshots.put(zone, client.fetch(lat, lng));
        } catch (RuntimeException error) {
            snapshots.computeIfPresent(zone, (key, old) -> old.withStatus("CACHED"));
            log.warn("Environmental refresh failed for {} ({})", zone, error.getClass().getSimpleName());
        }
    }

    public EnvironmentalSnapshot get(String zone) {
        if (!enabled) return EnvironmentalSnapshot.unavailable("DISABLED");
        var snapshot = snapshots.get(zone);
        if (snapshot == null) return EnvironmentalSnapshot.unavailable("UNAVAILABLE");
        if (snapshot.retrieved_at() != null &&
            Instant.now().getEpochSecond() - snapshot.retrieved_at() > 7200) return snapshot.withStatus("STALE");
        return snapshot;
    }
}
