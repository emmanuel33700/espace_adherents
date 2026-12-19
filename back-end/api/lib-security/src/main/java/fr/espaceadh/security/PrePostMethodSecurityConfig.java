package fr.espaceadh.security;

import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;

@Configuration
@EnableMethodSecurity(prePostEnabled = true)
public class PrePostMethodSecurityConfig extends MethodSecurityConfig {
}
