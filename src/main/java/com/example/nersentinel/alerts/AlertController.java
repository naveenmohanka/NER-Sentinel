package com.example.nersentinel.alerts;

import org.springframework.core.env.Environment;
import com.example.nersentinel.config.SecurityConfig;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/api/v1/alerts")
public class AlertController {
    private final AlertService alerts;
    private final boolean local;
    public AlertController(AlertService alerts, Environment env) {
        this.alerts = alerts;
        local = SecurityConfig.localAccess(env);
    }
    private String actor(Jwt jwt) { return local ? "local-demo" : jwt == null ? null : jwt.getSubject(); }
    @GetMapping("/inbox") public List<Map<String,Object>> inbox() { return alerts.list(true); }
    @GetMapping public List<Map<String,Object>> queue() { return alerts.list(false); }
    @GetMapping("/{id}/history") public List<Map<String,Object>> history(@PathVariable String id) { return alerts.history(id); }
    @PostMapping("/{id}/actions") public void action(@PathVariable String id, @RequestBody AlertService.Action action,
                                                     @AuthenticationPrincipal Jwt jwt) {
        alerts.act(id, action, actor(jwt));
    }
    @PostMapping("/{id}/ack") public void ack(@PathVariable String id, @AuthenticationPrincipal Jwt jwt) {
        alerts.acknowledge(id, actor(jwt));
    }
}
