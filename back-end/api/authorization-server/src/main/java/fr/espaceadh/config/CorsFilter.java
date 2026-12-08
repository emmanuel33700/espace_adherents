package fr.espaceadh.config;

import java.net.URI;
import java.util.Arrays;
import java.util.List;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CorsFilter extends org.springframework.web.filter.CorsFilter {
    public CorsFilter(Environment env) {
        super(configurationSource(env));
    }

    static String[] webRedirectUris(Environment env) {
        return env.getProperty("oauth2.web.redirect.uris", String[].class,
                new String[]{"http://localhost:4200/auth/callback"});
    }

    private static UrlBasedCorsConfigurationSource configurationSource(Environment env) {
        CorsConfiguration cors = new CorsConfiguration();
        cors.setAllowedOrigins(List.of("*"));
        cors.setAllowedMethods(List.of("POST", "PUT", "GET", "OPTIONS", "DELETE"));
        cors.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        cors.setMaxAge(3600L);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        CorsConfiguration tokenCors = new CorsConfiguration();
        tokenCors.setAllowedOrigins(Arrays.stream(webRedirectUris(env))
                .map(URI::create)
                .map(uri -> uri.getScheme() + "://" + uri.getRawAuthority())
                .distinct().toList());
        for (String origin : env.getProperty("oauth2.web.legacy.origins", String[].class, new String[0])) {
            tokenCors.addAllowedOrigin(origin);
        }
        tokenCors.setAllowedMethods(List.of("POST", "OPTIONS", "DELETE"));
        tokenCors.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        tokenCors.setMaxAge(3600L);
        source.registerCorsConfiguration("/oauth/token", tokenCors);
        source.registerCorsConfiguration("/**", cors);
        return source;
    }
}
