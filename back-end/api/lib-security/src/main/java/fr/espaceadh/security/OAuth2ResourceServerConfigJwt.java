package fr.espaceadh.security;

import org.springframework.http.HttpMethod;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.interfaces.RSAPublicKey;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.converter.RsaKeyConverters;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@Import(CorsFilter.class)
public class OAuth2ResourceServerConfigJwt {
    @Bean
    public SecurityFilterChain apiSecurity(HttpSecurity http) throws Exception {
        return http.cors(Customizer.withDefaults())
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(requests -> requests
                        .requestMatchers(HttpMethod.PUT, "/adherent/*/photo").hasAuthority("SCOPE_ress-adherent-write")
                        .requestMatchers("/adherent/*/photo").hasAuthority("SCOPE_ress-adherent-read")
                        .anyRequest().permitAll())
                .oauth2ResourceServer(resource -> resource.jwt(jwt -> jwt.jwtAuthenticationConverter(new LegacyJwtAuthenticationConverter())))
                .build();
    }

    @Bean
    public JwtDecoder jwtDecoder(Environment env) throws java.io.IOException {
        Path key = Path.of(env.getRequiredProperty("key.public"));
        if (!key.isAbsolute()) {
            Path envFile = Path.of(env.getProperty("ENV_FILE", ".env")).toAbsolutePath();
            key = envFile.getParent().resolve(key).normalize();
        }
        var resource = Files.exists(key)
                ? new org.springframework.core.io.FileSystemResource(key)
                : new org.springframework.core.io.ClassPathResource(env.getRequiredProperty("key.public"));
        try (var input = resource.getInputStream()) {
            RSAPublicKey publicKey = RsaKeyConverters.x509().convert(input);
            return NimbusJwtDecoder.withPublicKey(publicKey).build();
        }
    }
}
