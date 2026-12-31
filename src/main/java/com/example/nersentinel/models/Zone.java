package com.example.nersentinel.models;

import com.example.nersentinel.environment.EnvironmentalSnapshot;
import java.util.List;
import java.util.Map;

public class Zone {
    private String zone_id;
    private Integer baseline_susceptibility;
    private Double rainfall_risk;
    private Double hazard_risk;
    private int community_reports;
    private int evidence_confidence;
    private String operational_priority;
    private Map<String, Double> center;
    private List<Map<String, Double>> polygon;
    private List<String> reasoning;
    private long updated_at;

    private EnvironmentalSnapshot environment;
    private String assessment_mode = "UNASSESSED";
    private Double experimental_probability;
    private String model_version;


    public EnvironmentalSnapshot getEnvironment() { return environment; }
    public void setEnvironment(EnvironmentalSnapshot value) { environment = value; }
    public String getAssessment_mode() { return assessment_mode; }
    public void setAssessment_mode(String value) { assessment_mode = value; }
    public Double getExperimental_probability() { return experimental_probability; }
    public void setExperimental_probability(Double value) { experimental_probability = value; }
    public String getModel_version() { return model_version; }
    public void setModel_version(String value) { model_version = value; }
    public String getSusceptibility_source() {
        return baseline_susceptibility == null ? "UNAVAILABLE" : "NASA_GSFC_GLOBAL_2017";
    }
    public String getSusceptibility_scale() { return "CENTRE_PIXEL_ORDINAL_1_TO_5"; }

    public Zone() {
    }

    public Zone(String zone_id, Integer baseline_susceptibility, Double rainfall_risk, Double hazard_risk,
                int community_reports, int evidence_confidence, String operational_priority,
                Map<String, Double> center, List<Map<String, Double>> polygon, List<String> reasoning, long updated_at) {
        this.zone_id = zone_id;
        this.baseline_susceptibility = baseline_susceptibility;
        this.rainfall_risk = rainfall_risk;
        this.hazard_risk = hazard_risk;
        this.community_reports = community_reports;
        this.evidence_confidence = evidence_confidence;
        this.operational_priority = operational_priority;
        this.center = center;
        this.polygon = polygon;
        this.reasoning = reasoning;
        this.updated_at = updated_at;
    }

    public String getZone_id() {
        return zone_id;
    }

    public void setZone_id(String zone_id) {
        this.zone_id = zone_id;
    }

    public Integer getBaseline_susceptibility() {
        return baseline_susceptibility;
    }

    public void setBaseline_susceptibility(Integer baseline_susceptibility) {
        this.baseline_susceptibility = baseline_susceptibility;
    }

    public Double getRainfall_risk() {
        return rainfall_risk;
    }

    public void setRainfall_risk(Double rainfall_risk) {
        this.rainfall_risk = rainfall_risk;
    }

    public Double getHazard_risk() {
        return hazard_risk;
    }

    public void setHazard_risk(Double hazard_risk) {
        this.hazard_risk = hazard_risk;
    }

    public int getCommunity_reports() {
        return community_reports;
    }

    public void setCommunity_reports(int community_reports) {
        this.community_reports = community_reports;
    }

    public int getEvidence_confidence() {
        return evidence_confidence;
    }

    public void setEvidence_confidence(int evidence_confidence) {
        this.evidence_confidence = evidence_confidence;
    }

    public String getOperational_priority() {
        return operational_priority;
    }

    public void setOperational_priority(String operational_priority) {
        this.operational_priority = operational_priority;
    }

    public Map<String, Double> getCenter() {
        return center;
    }

    public void setCenter(Map<String, Double> center) {
        this.center = center;
    }

    public List<Map<String, Double>> getPolygon() {
        return polygon;
    }

    public void setPolygon(List<Map<String, Double>> polygon) {
        this.polygon = polygon;
    }

    public List<String> getReasoning() {
        return reasoning;
    }

    public void setReasoning(List<String> reasoning) {
        this.reasoning = reasoning;
    }

    public long getUpdated_at() {
        return updated_at;
    }

    public void setUpdated_at(long updated_at) {
        this.updated_at = updated_at;
    }
}