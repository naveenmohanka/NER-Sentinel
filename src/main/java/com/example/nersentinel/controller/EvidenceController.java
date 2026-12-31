package com.example.nersentinel.controller;

import com.example.nersentinel.environment.RegionalEvidence;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

@RestController
public class EvidenceController {
    private final RegionalEvidence evidence;

    public EvidenceController(RegionalEvidence evidence) { this.evidence = evidence; }

    @GetMapping("/api/v1/evidence/gangtok")
    public JsonNode gangtok() { return evidence.snapshot(); }
}
