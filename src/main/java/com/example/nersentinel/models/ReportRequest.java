package com.example.nersentinel.models;

public class ReportRequest {
    private String client_report_id;
    private String device_id;
    private Double lat;
    private Double lng;
    private String report_type;
    private long timestamp;
    private boolean offline_synced;

    public String getClient_report_id() { return client_report_id; }
    public void setClient_report_id(String value) { client_report_id = value; }
    public String getDevice_id() { return device_id; }
    public void setDevice_id(String value) { device_id = value; }
    public Double getLat() { return lat; }
    public void setLat(Double value) { lat = value; }
    public Double getLng() { return lng; }
    public void setLng(Double value) { lng = value; }
    public String getReport_type() { return report_type; }
    public void setReport_type(String value) { report_type = value; }
    public long getTimestamp() { return timestamp; }
    public void setTimestamp(long value) { timestamp = value; }
    public boolean isOffline_synced() { return offline_synced; }
    public void setOffline_synced(boolean value) { offline_synced = value; }
}
