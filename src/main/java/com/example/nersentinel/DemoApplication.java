package com.example.nersentinel;

import com.example.nersentinel.config.HostedDatabase;
import com.example.nersentinel.config.HostedSettings;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.core.env.MapPropertySource;

@SpringBootApplication
public class DemoApplication {
    public static void main(String[] args) {
        var application = new SpringApplication(DemoApplication.class);
        String profiles = System.getenv().getOrDefault("SPRING_PROFILES_ACTIVE", "");
        boolean render = java.util.Arrays.stream(profiles.split(","))
            .anyMatch(profile -> profile.trim().equals("render"));
        boolean publicPreview = java.util.Arrays.stream(profiles.split(","))
            .anyMatch(profile -> profile.trim().equals("public-preview"));
        if (render) {
            HostedSettings.validate(System.getenv("OIDC_ISSUER_URI"), System.getenv("OIDC_AUDIENCE"),
                System.getenv("CORS_ORIGINS"));
        }
        if (render || publicPreview) {
            var database = HostedDatabase.properties(System.getenv("RENDER_DATABASE_URL"));
            application.addInitializers(context -> context.getEnvironment().getPropertySources()
                .addFirst(new MapPropertySource("renderDatabase", database)));
        }
        application.run(args);
    }
}
