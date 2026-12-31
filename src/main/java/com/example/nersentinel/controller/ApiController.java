package com.example.nersentinel.controller;

import com.example.nersentinel.models.ReportRequest;
import com.example.nersentinel.models.Zone;
import com.example.nersentinel.services.RiskEngineService;
import com.example.nersentinel.services.ImageStore;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1")
public class ApiController {
    private final RiskEngineService riskService;
    private final ImageStore images;

    public ApiController(RiskEngineService riskService, ImageStore images) {
        this.riskService = riskService;
        this.images = images;
    }

    @GetMapping("/zones")
    public List<Zone> getZones() { return riskService.getAllZones(); }

    @GetMapping("/zones/{zoneId}")
    public Zone getZone(@PathVariable("zoneId") String id) {
        Zone zone = riskService.getZoneById(id);
        if (zone == null) throw new org.springframework.web.server.ResponseStatusException(
            org.springframework.http.HttpStatus.NOT_FOUND, "Zone not found");
        return zone;
    }

    @GetMapping("/reports")
    public List<Map<String, Object>> getReports() { return riskService.getAllReports(); }

    @PostMapping(value = "/reports", consumes = MediaType.APPLICATION_JSON_VALUE)
    public Map<String, Object> createJson(@RequestBody ReportRequest request) {
        return riskService.processReport(request, null);
    }

    @PostMapping(value = {"/reports", "/reports/upload"}, consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, Object> createMultipart(@ModelAttribute ReportRequest request,
            @RequestParam(value = "image", required = false) MultipartFile image) {
        String key = images.save(image);
        try {
            Map<String, Object> receipt = riskService.processReport(request, key);
            if (Boolean.TRUE.equals(receipt.get("duplicate"))) images.remove(key);
            return receipt;
        } catch (RuntimeException error) {
            images.remove(key);
            throw error;
        }
    }
}
