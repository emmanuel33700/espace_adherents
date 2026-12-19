package fr.espaceadh.config;

import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.oauth2.server.resource.web.access.BearerTokenAccessDeniedHandler;
import org.springframework.security.web.csrf.CsrfException;
import javax.sql.DataSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.provisioning.JdbcUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import fr.espaceadh.security.LegacyJwtAuthenticationConverter;

@Configuration
public class WebSecurityConfig {
    @Bean
    @Order(2)
    SecurityFilterChain applicationSecurity(HttpSecurity http) throws Exception {
        var apiDenied = new BearerTokenAccessDeniedHandler();
        return http.cors(Customizer.withDefaults())
                .csrf(csrf -> csrf.ignoringRequestMatchers("/oauth/token"))
                .authorizeHttpRequests(requests -> requests
                        .requestMatchers("/oauth/token_key", "/error", "/auth/account.css", "/auth/open-sans.woff2",
                                "/login", "/logout", "/signed-out").permitAll()
                        .anyRequest().authenticated())
                .addFilterBefore(new LoginFieldsFilter(), UsernamePasswordAuthenticationFilter.class)
                .formLogin(form -> form.loginPage("/login").permitAll()
                        .failureHandler((request, response, failure) -> {
                            String error = failure instanceof AuthenticationServiceException ? "service" : "credentials";
                            response.sendRedirect(request.getContextPath() + "/login?error=" + error);
                        }))
                .logout(logout -> logout.logoutSuccessUrl("/signed-out"))
                .exceptionHandling(errors -> errors.accessDeniedHandler((request, response, failure) -> {
                    String path = request.getRequestURI().substring(request.getContextPath().length());
                    if (failure instanceof CsrfException && "POST".equals(request.getMethod())
                            && (path.equals("/login") || path.equals("/logout"))) {
                        response.setStatus(403);
                        response.setContentType("text/html;charset=UTF-8");
                        response.getWriter().write("""
                                <!doctype html><html lang="fr"><meta charset="utf-8"><title>Session expirée</title>
                                <p role="alert">Votre session a expiré. Veuillez réessayer.</p>
                                <a href="">Réessayer</a></html>
                                """);
                    } else {
                        apiDenied.handle(request, response, failure);
                    }
                }))
                .oauth2ResourceServer(resource -> resource.jwt(jwt ->
                        jwt.jwtAuthenticationConverter(new LegacyJwtAuthenticationConverter())))
                .build();
    }

    @Bean
    DataSource dataSource(Environment env) {
        DriverManagerDataSource source = new DriverManagerDataSource();
        source.setDriverClassName(env.getRequiredProperty("jdbc.driverClassName"));
        source.setUrl(env.getRequiredProperty("jdbc.url"));
        source.setUsername(env.getRequiredProperty("jdbc.user"));
        source.setPassword(env.getRequiredProperty("jdbc.pass"));
        return source;
    }

    @Bean
    UserDetailsService userDetailsService(DataSource dataSource) {
        JdbcUserDetailsManager users = new JdbcUserDetailsManager(dataSource);
        users.setUsersByUsernameQuery("SELECT username, password, enabled FROM users WHERE username = ?");
        users.setAuthoritiesByUsernameQuery("SELECT username, authority FROM authorities WHERE username = ?");
        return users;
    }

    @Bean
    BCryptPasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    AuthenticationManager authenticationManager(UserDetailsService users, BCryptPasswordEncoder encoder) {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider(users);
        provider.setPasswordEncoder(encoder);
        return new ProviderManager(provider);
    }
}
