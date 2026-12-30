package com.example.nersentinel.environment;

/** Times are Unix seconds in UTC. Rain and showers are liquid precipitation in mm. */
public record EnvironmentalSnapshot(
    String source, String status, Long retrieved_at, Long valid_hour,
    Double liquid_24h_mm, Double liquid_72h_mm, Double forecast_liquid_24h_mm,
    Double elevation_m
) {
    public static EnvironmentalSnapshot unavailable(String status) {
        return new EnvironmentalSnapshot("Open-Meteo", status, null, null, null, null, null, null);
    }

    public EnvironmentalSnapshot withStatus(String status) {
        return new EnvironmentalSnapshot(source, status, retrieved_at, valid_hour,
            liquid_24h_mm, liquid_72h_mm, forecast_liquid_24h_mm, elevation_m);
    }

    public boolean usable() {
        return "FRESH".equals(status) && liquid_24h_mm != null && liquid_72h_mm != null &&
            forecast_liquid_24h_mm != null && elevation_m != null;
    }
}
