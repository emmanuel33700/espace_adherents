package fr.espaceadh.authorization.controller;

import fr.espaceadh.security.PrePostMethodSecurityConfig;
import fr.espaceadh.security.OAuth2ResourceServerConfigJwt;
import fr.espaceadh.authorization.service.AuthentificationService;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = ControllerMigrationTest.Application.class, properties = {
        "spring.profiles.active=migration-test", "server.port=0",
        "logging.config=classpath:logback-test.xml", "logging.level.org=WARN"})
@AutoConfigureMockMvc
class ControllerMigrationTest {
    @SpringBootConfiguration
    @EnableAutoConfiguration
    @Import({AuthentificationApiController.class, PrePostMethodSecurityConfig.class,
            OAuth2ResourceServerConfigJwt.class})
    static class Application { }

    @Autowired MockMvc mvc;
    @MockitoBean AuthentificationService service;
    @MockitoBean JwtDecoder decoder;

    @BeforeEach
    void activate() {
        when(service.activerAuthentification(37)).thenReturn(true);
    }

    @Test
    void acceptsAdminGroupOrAdminScope() throws Exception {
        when(decoder.decode("admin")).thenReturn(jwt("admin", "ress-autorization-read", List.of("ADMIN")));
        when(decoder.decode("client")).thenReturn(jwt("client", "ress-autorization-admin", List.of()));
        for (String token : List.of("admin", "client")) {
            mvc.perform(put("/authentification/37/activation").header("Authorization", "Bearer " + token)
                            .contentType("application/json").content("{\"statutActivation\":true}"))
                    .andExpect(status().isOk());
        }
        verify(service, times(2)).activerAuthentification(37);
    }

    @Test
    void refusesInsufficientPermissionsAndAnonymousAccess() throws Exception {
        when(decoder.decode("member")).thenReturn(jwt("member", "ress-autorization-read", List.of("ADHERENT")));
        mvc.perform(put("/authentification/37/activation").header("Authorization", "Bearer member")
                        .contentType("application/json").content("{\"statutActivation\":true}"))
                .andExpect(status().isForbidden());
        mvc.perform(put("/authentification/37/activation")
                        .contentType("application/json").content("{\"statutActivation\":true}"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(service);
    }

    @Test
    void openApiDescriptionLoadsWithJakartaModels() throws Exception {
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/authentification/{idadh}/activation']").exists());
    }

    private Jwt jwt(String value, String scope, List<String> roles) {
        return Jwt.withTokenValue(value).header("alg", "RS256").subject("member@example.org")
                .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(600))
                .claim("scope", scope).claim("authorities", roles).build();
    }

    @Test
    void publicAccountRequestsWithoutSession() throws Exception {
        String login = "a+b@example.org";
        String account = """
                {"idAdh":37,"login":"a+b@example.org","password":"Example42"}
                """;
        mvc.perform(post("/authentification").contentType("application/json").content(account))
                .andExpect(status().isCreated());
        when(service.creerUser(any())).thenReturn(2);
        mvc.perform(post("/authentification").contentType("application/json").content(account))
                .andExpect(status().isForbidden());
        when(service.demanderReinitialisationMotDePasse(login)).thenReturn(false, true);
        for (int i = 0; i < 2; i++) {
            mvc.perform(post("/authentification/resetPassword").contentType("application/json")
                    .content("""
                            {"login":"a+b@example.org"}
                            """)).andExpect(status().isOk()).andExpect(content().string(""));
        }
        verify(service, times(2)).demanderReinitialisationMotDePasse(login);
        String key = java.util.UUID.randomUUID().toString();
        when(service.validerReinitialisationMotDePasse(eq(37), eq(key), anyString())).thenReturn(true, false);
        for (int expected : new int[]{200, 403}) {
            mvc.perform(post("/authentification/37/validerResetPassword").contentType("application/json")
                    .content("""
                            {"cleeValidation":"%s","password":"Example42"}
                            """.formatted(key))).andExpect(status().is(expected));
        }
    }
}
