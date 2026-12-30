package com.example.nersentinel.environment;

import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

@Component
public class OpenMeteoClient {
    private final RestClient client;

    public OpenMeteoClient() {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(5));
        factory.setReadTimeout(Duration.ofSeconds(10));
        client = RestClient.builder().requestFactory(factory).build();
    }

    public EnvironmentalSnapshot fetch(double lat, double lng) {
        var weatherUri = UriComponentsBuilder.fromUriString("https://api.open-meteo.com/v1/forecast")
            .queryParam("latitude", lat).queryParam("longitude", lng)
            .queryParam("hourly", "rain,showers").queryParam("past_days", 4)
            .queryParam("forecast_days", 2).queryParam("timeformat", "unixtime")
            .queryParam("timezone", "GMT").build().toUri();
        Map<?, ?> weather = client.get().uri(weatherUri).retrieve().body(Map.class);
        var elevationUri = UriComponentsBuilder.fromUriString("https://api.open-meteo.com/v1/elevation")
            .queryParam("latitude", lat).queryParam("longitude", lng).build().toUri();
        Map<?, ?> elevation = null;
        try {
            elevation = client.get().uri(elevationUri).retrieve().body(Map.class);
        } catch (org.springframework.web.client.RestClientException ignored) {
            // Weather remains visible while the elevation-dependent model stays unavailable.
        }
        return parse(weather, elevation, Instant.now());
    }

    static EnvironmentalSnapshot parse(Map<?, ?> weather, Map<?, ?> elevation, Instant now) {
        if (weather == null ||
            !(weather.get("hourly") instanceof Map<?, ?> hourly) ||
            !(weather.get("hourly_units") instanceof Map<?, ?> units) ||
            !"mm".equals(units.get("rain")) || !"mm".equals(units.get("showers")) ||
            !(hourly.get("time") instanceof List<?> times) ||
            !(hourly.get("rain") instanceof List<?> rain) ||
            !(hourly.get("showers") instanceof List<?> showers) ||
            times.size() != rain.size() || times.size() != showers.size())
            throw new IllegalArgumentException("Incomplete environmental response");

        Double height = null;
        if (elevation != null && elevation.get("elevation") instanceof List<?> heights &&
            heights.size() == 1 && heights.get(0) instanceof Number h && Double.isFinite(h.doubleValue()))
            height = h.doubleValue();
        long hour = now.truncatedTo(ChronoUnit.HOURS).getEpochSecond();
        double past24 = 0, past72 = 0, future24 = 0;
        int countPast24 = 0, countPast72 = 0, countFuture = 0;
        var seen = new java.util.HashSet<Long>();
        for (int i = 0; i < times.size(); i++) {
            if (!(times.get(i) instanceof Number t) ||
                !(rain.get(i) instanceof Number r) || !(showers.get(i) instanceof Number s)) continue;
            long time = t.longValue();
            if (time % 3600 != 0 || !seen.add(time)) throw new IllegalArgumentException("Invalid hourly timestamps");
            double value = r.doubleValue() + s.doubleValue();
            if (!Double.isFinite(value) || r.doubleValue() < 0 || s.doubleValue() < 0) continue;
            // Hourly rain and showers describe the preceding hour.
            if (time > hour - 72 * 3600 && time <= hour) {
                past72 += value; countPast72++;
                if (time > hour - 24 * 3600) { past24 += value; countPast24++; }
            }
            if (time > hour && time <= hour + 24 * 3600) { future24 += value; countFuture++; }
        }
        return new EnvironmentalSnapshot("Open-Meteo model estimates / forecast; Copernicus DEM via Open-Meteo",
            countPast24 == 24 && countPast72 == 72 && countFuture == 24 && height != null ? "FRESH" : "INCOMPLETE",
            now.getEpochSecond(), hour, countPast24 == 24 ? past24 : null,
            countPast72 == 72 ? past72 : null, countFuture == 24 ? future24 : null, height);
    }
}
