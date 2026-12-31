package com.example.nersentinel.services;

import com.example.nersentinel.models.ReportRequest;
import com.example.nersentinel.environment.EnvironmentalService;
import com.example.nersentinel.environment.RegionalEvidence;
import com.example.nersentinel.modeling.ExperimentalModel;
import com.example.nersentinel.models.Zone;
import com.example.nersentinel.repository.FieldReportRepository;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.*;

@Service
public class RiskEngineService {
    private final FieldReportRepository reports;
    private final ImageStore images;
    private final Map<String, Zone> zones = new LinkedHashMap<>();

    private final EnvironmentalService environment;
    private final ExperimentalModel model;
    private final RegionalEvidence evidence;

    public RiskEngineService(FieldReportRepository reports, ImageStore images, EnvironmentalService environment,
                             ExperimentalModel model, RegionalEvidence evidence) {
        this.evidence = evidence;
        this.reports = reports;
        this.images = images;
        this.environment = environment;
        this.model = model;
        // Illustrative rectangles for the Gangtok demonstration only.
        addZone("ZONE-A", 27.3314, 88.6138, 27.320, 27.340, 88.600, 88.625);
        addZone("ZONE-B", 27.3250, 88.5940, 27.315, 27.335, 88.585, 88.599);
        addZone("ZONE-C", 27.3100, 88.5900, 27.300, 27.314, 88.580, 88.599);
    }

    private void addZone(String id, double lat, double lng,
                         double south, double north, double west, double east) {
        Zone zone = new Zone(id, evidence.rank(lat, lng), null, null, 0, 0, "UNASSESSED",
            Map.of("lat", lat, "lng", lng),
            List.of(Map.of("lat", south, "lng", west), Map.of("lat", south, "lng", east),
                    Map.of("lat", north, "lng", east), Map.of("lat", north, "lng", west)),
            List.of(), System.currentTimeMillis() / 1000);
        zones.put(id, zone);
    }

    static boolean contains(Zone zone, double lat, double lng) {
        boolean inside = false;
        var polygon = zone.getPolygon();
        for (int i = 0, j = polygon.size() - 1; i < polygon.size(); j = i++) {
            double yi = polygon.get(i).get("lat"), yj = polygon.get(j).get("lat");
            double xi = polygon.get(i).get("lng"), xj = polygon.get(j).get("lng");
            if ((yi > lat) != (yj > lat) && lng < (xj - xi) * (lat - yi) / (yj - yi) + xi)
                inside = !inside;
        }
        return inside;
    }

    private String findZone(double lat, double lng) {
        return zones.values().stream().filter(z -> contains(z, lat, lng))
            .map(Zone::getZone_id).findFirst().orElse(null);
    }

    public List<Map<String, Object>> getAllReports() { return reports.findAll(); }

    public synchronized List<Zone> getAllZones() {
        zones.values().forEach(this::refresh);
        return new ArrayList<>(zones.values());
    }

    public synchronized Zone getZoneById(String id) {
        Zone zone = zones.get(id);
        if (zone != null) refresh(zone);
        return zone;
    }

    private void refresh(Zone zone) {
        int count = reports.countInZone(zone.getZone_id());
        var snapshot = environment.get(zone.getZone_id());
        var prediction = model.predict(snapshot);
        zone.setEnvironment(snapshot);
        zone.setRainfall_risk(null);
        zone.setHazard_risk(null);
        zone.setCommunity_reports(count);
        zone.setEvidence_confidence(0);
        zone.setOperational_priority("UNASSESSED");
        zone.setExperimental_probability(prediction.isPresent() ? prediction.getAsDouble() : null);
        zone.setModel_version(prediction.isPresent() ? model.version() : null);
        zone.setAssessment_mode(prediction.isPresent() ? "EXPERIMENTAL_MODEL" : "UNASSESSED");
        zone.setReasoning(List.of(zone.getBaseline_susceptibility() == null
            ? "No susceptibility data at centre"
            : "NASA global susceptibility at centre (1-5): " + zone.getBaseline_susceptibility(),
            "Environmental status: " + snapshot.status(),
            "Field reports received (all review states): " + count,
            "No operational hazard classification or automatic warning"));
    }

    public Map<String, Object> processReport(ReportRequest request, String imageKey) {
        validate(request);
        String clientId = request.getClient_report_id();
        if (clientId == null || clientId.isBlank()) clientId = UUID.randomUUID().toString();
        if (clientId.length() > 80) throw badRequest("Client report ID is too long");
        long captured = request.getTimestamp() < 100_000_000_000L
            ? request.getTimestamp() * 1000 : request.getTimestamp();
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("report_id", UUID.randomUUID().toString());
        row.put("client_report_id", clientId);
        row.put("device_id", request.getDevice_id());
        row.put("lat", request.getLat());
        row.put("lng", request.getLng());
        row.put("report_type", request.getReport_type());
        row.put("timestamp", captured);
        row.put("offline_synced", request.isOffline_synced());
        row.put("zone_id", findZone(request.getLat(), request.getLng()));
        row.put("image_url", imageKey);
        row.put("received_at", System.currentTimeMillis());
        try {
            reports.insert(row);
        } catch (DuplicateKeyException duplicate) {
            Map<String, Object> existing = reports.findByClientId(clientId);
            if (existing == null) throw duplicate;
            if (!Objects.equals(existing.get("lat"), row.get("lat")) ||
                !Objects.equals(existing.get("lng"), row.get("lng")) ||
                !Objects.equals(existing.get("report_type"), row.get("report_type")) ||
                !Objects.equals(existing.get("timestamp"), row.get("timestamp")) ||
                !Objects.equals(existing.get("device_id"), row.get("device_id"))) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Client report ID already used");
            }
            if (!images.sameContent((String) existing.get("image_url"), imageKey))
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Client report ID has different photo evidence");
            return receipt(existing, true);
        }
        return receipt(row, false);
    }

    private Map<String, Object> receipt(Map<String, Object> row, boolean duplicate) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("report_id", row.get("report_id"));
        result.put("zone_id", row.get("zone_id"));
        result.put("sync_status", "synced");
        result.put("duplicate", duplicate);
        result.put("image_url", row.get("image_url"));
        return result;
    }

    private void validate(ReportRequest r) {
        if (r == null || r.getLat() == null || r.getLng() == null ||
            !Double.isFinite(r.getLat()) || !Double.isFinite(r.getLng()) ||
            Math.abs(r.getLat()) > 90 || Math.abs(r.getLng()) > 180)
            throw badRequest("Valid latitude and longitude required");
        if (r.getDevice_id() == null || r.getDevice_id().isBlank() || r.getDevice_id().length() > 160 ||
            r.getReport_type() == null || r.getReport_type().isBlank() || r.getReport_type().length() > 80 ||
            r.getTimestamp() <= 0 || r.getTimestamp() > 10_000_000_000_000L)
            throw badRequest("Valid device, report type and timestamp required");
    }

    private ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
