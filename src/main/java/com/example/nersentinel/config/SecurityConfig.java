package com.example.nersentinel.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import java.util.List;
import static org.springframework.security.authorization.AuthorizationManagers.allOf;
import static org.springframework.security.authorization.AuthorityAuthorizationManager.hasAuthority;

@Configuration
public class SecurityConfig {
    /** Explicit production always takes precedence over local convenience profiles. */
    public static boolean localAccess(Environment environment) {
        return !environment.matchesProfiles("prod | public-preview") && environment.matchesProfiles("dev | test");
    }

    @Bean
    @Profile("prod | (public-preview & (dev | test)) | (!dev & !test & !public-preview)")
    SecurityFilterChain production(HttpSecurity http) throws Exception {
        return http.cors(cors -> {}).csrf(csrf -> csrf.disable())
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                // Preserve the original 400/404/409 on internal error dispatch. Direct /error requests stay denied.
                .dispatcherTypeMatchers(jakarta.servlet.DispatcherType.ERROR).permitAll()
                .requestMatchers(HttpMethod.GET, "/api/v1/zones", "/api/v1/zones/*",
                    "/api/v1/evidence/gangtok", "/api/v1/roads/network").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/v1/alerts/inbox").hasAuthority("SCOPE_alerts.receive")
                .requestMatchers(HttpMethod.POST, "/api/v1/alerts/*/ack").hasAuthority("SCOPE_alerts.receive")
                .requestMatchers("/api/v1/alerts/delivery", "/api/v1/alerts/delivery/*/retry")
                    .hasAuthority("SCOPE_alerts.manage")
                .requestMatchers("/api/v1/alerts", "/api/v1/alerts/*/history", "/api/v1/alerts/*/actions")
                    .hasAuthority("SCOPE_alerts.manage")
                .requestMatchers(HttpMethod.GET, "/api/v1/reports", "/api/v1/roads/plan").hasAuthority("SCOPE_reports.read")
                .requestMatchers("/api/v1/reports/*/reviews", "/api/v1/reports/*/preview",
                    "/api/v1/reports/*/clearances")
                    .access(allOf(hasAuthority("SCOPE_reports.read"), hasAuthority("SCOPE_reports.review")))
                .requestMatchers(HttpMethod.POST, "/api/v1/reports", "/api/v1/reports/upload")
                    .hasAuthority("SCOPE_reports.write")
                .anyRequest().denyAll())
            .oauth2ResourceServer(oauth -> oauth.jwt(jwt -> {})).build();
    }

    @Bean
    @Profile("prod | (public-preview & (dev | test)) | (!dev & !test & !public-preview)")
    JwtDecoder jwtDecoder(@Value("${sentinel.issuer}") String issuer,
                          @Value("${sentinel.audience}") String audience) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withIssuerLocation(issuer).build();
        var audienceValidator = new JwtClaimValidator<List<String>>("aud",
            audiences -> audiences != null && audiences.contains(audience));
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
            JwtValidators.createDefaultWithIssuer(issuer), audienceValidator));
        return decoder;
    }

    @Bean
    @Profile("(dev | test) & !prod & !public-preview")
    SecurityFilterChain development(HttpSecurity http) throws Exception {
        return http.cors(cors -> {}).csrf(csrf -> csrf.disable())
            .authorizeHttpRequests(auth -> auth.anyRequest().permitAll()).build();
    }

    /** Hosted public preview exposes only the same public read endpoints as production. */
    @Bean
    @Profile("public-preview & !prod & !dev & !test")
    SecurityFilterChain publicPreview(HttpSecurity http) throws Exception {
        return http.cors(cors -> {}).csrf(csrf -> csrf.disable())
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                .dispatcherTypeMatchers(jakarta.servlet.DispatcherType.ERROR).permitAll()
                .requestMatchers(HttpMethod.GET, "/api/v1/zones", "/api/v1/zones/*",
                    "/api/v1/evidence/gangtok", "/api/v1/roads/network").permitAll()
                .anyRequest().denyAll()).build();
    }
}
