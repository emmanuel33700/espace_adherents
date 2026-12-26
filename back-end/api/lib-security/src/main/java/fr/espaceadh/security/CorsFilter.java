package fr.espaceadh.security;

import java.util.List;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CorsFilter extends org.springframework.web.filter.CorsFilter {
    public CorsFilter(@org.springframework.beans.factory.annotation.Value("${photo.origins:${WEB_APP_BASE_URL:http://localhost:4200}}") String origins) {
        super(configurationSource(origins));
    }

    private static UrlBasedCorsConfigurationSource configurationSource(String origins) {
        CorsConfiguration cors = new CorsConfiguration();
        cors.setAllowedOrigins(List.of("*"));
        cors.setAllowedMethods(List.of("POST", "PUT", "GET", "OPTIONS", "DELETE"));
        cors.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        cors.setMaxAge(3600L);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        CorsConfiguration photos = new CorsConfiguration(cors);
        photos.setAllowedOrigins(List.of(origins.split(",")));
        photos.setAllowedMethods(List.of("GET", "PUT", "OPTIONS"));
        source.registerCorsConfiguration("/adherent/*/photo", photos);
        source.registerCorsConfiguration("/**", cors);
        return source;
    }
}
