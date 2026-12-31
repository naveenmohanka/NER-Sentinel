package com.example.nersentinel.controller;

import com.example.nersentinel.roads.RoadOperations;
import com.example.nersentinel.repository.FieldReportRepository;
import com.example.nersentinel.services.ImageStore;
import com.example.nersentinel.services.ReportReviewService;
import com.example.nersentinel.services.ReportReviewService.Decision;
import com.example.nersentinel.services.ReportReviewService.Request;
import org.springframework.core.env.Environment;
import com.example.nersentinel.config.SecurityConfig;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/reports/{id}")
public class ReviewController {
    private final ReportReviewService reviews;
    private final FieldReportRepository reports;
    private final ImageStore images;
    private final boolean local;
    private final RoadOperations roads;

    public ReviewController(ReportReviewService reviews, FieldReportRepository reports,
                            ImageStore images, Environment environment, RoadOperations roads) {
        this.roads = roads;
        this.reviews = reviews;
        this.reports = reports;
        this.images = images;
        this.local = SecurityConfig.localAccess(environment);
    }

    @GetMapping("/reviews")
    public List<Decision> history(@PathVariable String id) {
        return reviews.history(id);
    }

    @PostMapping(value = "/reviews", consumes = MediaType.APPLICATION_JSON_VALUE)
    public Decision decide(@PathVariable String id, @RequestBody Request request,
                           @AuthenticationPrincipal Jwt token) {
        String subject = token == null ? null : token.getSubject();
        return reviews.append(id, request, local ? "local-demo" : subject);
    }

    @GetMapping("/clearances")
    public List<RoadOperations.Clearance> clearances(@PathVariable String id) {
        return roads.clearances(id);
    }

    @PostMapping(value = "/clearances", consumes = MediaType.APPLICATION_JSON_VALUE)
    public RoadOperations.Clearance clear(@PathVariable String id, @RequestBody RoadOperations.Release input,
                                          @AuthenticationPrincipal Jwt token) {
        String subject = token == null ? null : token.getSubject();
        return roads.clear(id, input, local ? "local-demo" : subject);
    }

    @GetMapping(value = "/preview", produces = MediaType.IMAGE_JPEG_VALUE)
    public ResponseEntity<byte[]> preview(@PathVariable String id) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
            .contentType(MediaType.IMAGE_JPEG).body(images.preview(reports.imageKey(id)));
    }
}
