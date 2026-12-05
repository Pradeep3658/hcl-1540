package com.campus.Config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.Arrays;
import java.util.List;
import java.net.URI;

@Configuration
public class CorsConfig {

    @Value("${CORS_ALLOWED_ORIGINS}")
    private String allowedOrigins;

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {

        CorsConfiguration config = new CorsConfiguration();

        List<String> origins = Arrays.stream(allowedOrigins.split(","))
                .map(String::trim)
                .filter(origin -> !origin.isEmpty())
                .toList();
        if (origins.isEmpty() || origins.stream().anyMatch(origin -> origin.contains("*"))) {
            throw new IllegalStateException("CORS_ALLOWED_ORIGINS must contain exact origins");
        }
        origins.forEach(CorsConfig::validateOrigin);
        config.setAllowedOrigins(origins);

        config.setAllowedMethods(
                List.of("GET", "POST", "PUT",
                        "DELETE", "PATCH", "OPTIONS")
        );

        config.setAllowedHeaders(List.of("Authorization", "Content-Type", "Accept", "Origin", "X-Requested-With"));
        config.setAllowCredentials(false);
        config.setMaxAge(300L);

        UrlBasedCorsConfigurationSource source =
                new UrlBasedCorsConfigurationSource();

        source.registerCorsConfiguration("/**", config);

        return source;
    }

    private static void validateOrigin(String origin) {
        URI parsed;
        try { parsed = URI.create(origin); }
        catch (IllegalArgumentException ex) { throw new IllegalStateException("CORS origin is invalid"); }
        boolean localHttp = "http".equals(parsed.getScheme())
                && ("localhost".equals(parsed.getHost()) || "127.0.0.1".equals(parsed.getHost()));
        if (!parsed.isAbsolute() || parsed.getHost() == null || parsed.getUserInfo() != null
                || parsed.getQuery() != null || parsed.getFragment() != null
                || !(parsed.getPath().isEmpty() || "/".equals(parsed.getPath()))
                || !("https".equals(parsed.getScheme()) || localHttp)) {
            throw new IllegalStateException("CORS origins must be HTTPS exact origins (HTTP is allowed only for localhost development)");
        }
    }
}
