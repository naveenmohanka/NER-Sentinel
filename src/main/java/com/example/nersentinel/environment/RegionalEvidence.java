package com.example.nersentinel.environment;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.util.List;

/** The static NASA ordinal rank is sampled at the zone centre only. */
@Service
public final class RegionalEvidence {
    private final JsonNode snapshot;
    private final Grid grid;

    @com.fasterxml.jackson.annotation.JsonIgnoreProperties(ignoreUnknown = true)
    public record Grid(double west, double north, double step, List<List<Integer>> rows) {
        public Integer at(double lat, double lng) {
            if (!Double.isFinite(lat) || !Double.isFinite(lng) || step <= 0) return null;
            int col = (int) Math.floor((lng - west) / step);
            int row = (int) Math.floor((north - lat) / step);
            if (row < 0 || row >= rows.size() || col < 0 || col >= rows.get(row).size()) return null;
            Integer value = rows.get(row).get(col);
            return value != null && value >= 1 && value <= 5 ? value : null;
        }
    }

    public RegionalEvidence(ObjectMapper mapper) throws IOException {
        try (var input = new ClassPathResource("gangtok.json").getInputStream()) {
            snapshot = mapper.readTree(input);
        }
        var data = snapshot.get("grid");
        grid = mapper.treeToValue(data, Grid.class);
    }

    public JsonNode snapshot() { return snapshot; }
    public Integer rank(double lat, double lng) { return grid.at(lat, lng); }
}
