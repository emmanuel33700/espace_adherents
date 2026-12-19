package fr.espaceadh.config;

import fr.espaceadh.dao.AuthorizationDao;
import fr.espaceadh.dto.Authorization;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = AuthorizationServerApplication.class, properties = {
        "WEB_APP_BASE_URL=https://dev.jalle-astro.fr/site/",
        "OAUTH2_WEB_REDIRECT_URIS=http://localhost:4200/auth/callback,https://dev.jalle-astro.fr/auth/callback",
        "spring.profiles.active=migration-test", "server.port=0",
        "logging.config=classpath:logback-test.xml", "oauth2.issuer=http://localhost/authorization-server",
        "oauth2.desktop.clientid=desktop", "oauth2.desktop.clientsecret=desktop-secret",
        "oauth2.desktop.accesstoken.validity=3600", "oauth2.desktop.refreshtoken.validity=36000",
        "oauth2.ress-adh.clientid=resource", "oauth2.ress-adh.clientsecret=resource-secret",
        "oauth2.ress-adh.accesstoken.validity=3600", "oauth2.ress-adh.refreshtoken.validity=36000",
        "jks.alias=mytest", "jks.keypass=mypass"
})
@AutoConfigureMockMvc
class AuthorizationMigrationTest {
    @org.springframework.test.context.DynamicPropertySource
    static void configureKeyStore(org.springframework.test.context.DynamicPropertyRegistry properties)
            throws Exception {
        String configured = System.getProperty("test.keystore");
        if (configured != null) {
            properties.add("jks.keystore", () -> configured);
            return;
        }
        var directory = java.nio.file.Files.createTempDirectory("oauth-test-");
        var store = directory.resolve("test.jks");
        directory.toFile().deleteOnExit();
        store.toFile().deleteOnExit();
        var keytool = java.nio.file.Path.of(System.getProperty("java.home"), "bin", "keytool");
        int status = new ProcessBuilder(keytool.toString(), "-genkeypair", "-keyalg", "RSA",
                "-alias", "mytest", "-storepass", "mypass", "-keypass", "mypass",
                "-dname", "CN=test", "-keystore", store.toString(), "-storetype", "JKS")
                .inheritIO().start().waitFor();
        if (status != 0) {
            throw new IllegalStateException("Échec de keytool, code " + status);
        }
        properties.add("jks.keystore", store::toString);
    }

    @Autowired MockMvc mvc;
    @Autowired JwtDecoder decoder;
    @Autowired ObjectMapper json;
    @Autowired org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder encoder;
    @MockitoBean DataSource dataSource;
    @MockitoBean UserDetailsService users;
    @MockitoBean AuthorizationDao dao;

    @BeforeEach
    void mockMember() {
        when(users.loadUserByUsername("member@example.org")).thenReturn(User.withUsername("member@example.org")
                .password(encoder.encode("member-password")).authorities("ADMIN", "CONSEIL").build());
        Authorization member = new Authorization();
        member.setIdAdherent("37");
        when(dao.getAuthorisation("member@example.org")).thenReturn(member);
    }

    @Test
    void rendersFrenchLoginUnderContextPath() throws Exception {
        String html = mvc.perform(get("/authorization-server/login?error=arbitrary").contextPath("/authorization-server")
                        .locale(java.util.Locale.ENGLISH)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(html).contains("lang=\"fr\"", "action=\"/authorization-server/login\"", "name=\"_csrf\"",
                "/authorization-server/auth/account.css", "https://dev.jalle-astro.fr/site/auth/requestreset",
                "autocomplete=\"username\"", "autocomplete=\"current-password\"", "JALLE ASTRONOMIE")
                .doesNotContain("arbitrary");
        mvc.perform(get("/auth/account.css")).andExpect(status().isOk());
        mvc.perform(get("/auth/open-sans.woff2")).andExpect(status().isOk());
    }

    @Test
    void frenchErrorsAndCsrf() throws Exception {
        for (String path : java.util.List.of("/login", "/logout")) {
            mvc.perform(post(path)).andExpect(status().isForbidden())
                    .andExpect(content().string(org.hamcrest.Matchers.containsString("Votre session a expiré. Veuillez réessayer.")));
        }
        mvc.perform(post("/login").with(csrf())).andExpect(redirectedUrl("/login?error=email-password"));
        String html = mvc.perform(get("/login?error=email-password")).andReturn().getResponse().getContentAsString();
        assertThat(html).contains("Saisissez votre adresse e-mail.", "Saisissez votre mot de passe.",
                "aria-describedby=\"email-error\"", "aria-describedby=\"password-error\"", "role=\"alert\"");
        mvc.perform(post("/login").with(csrf()).param("username", "bad").param("password", "private"))
                .andExpect(redirectedUrl("/login?error=format"));
        mvc.perform(get("/login?error=format")).andExpect(content().string(
                org.hamcrest.Matchers.containsString("Saisissez une adresse e-mail valide.")));
        when(users.loadUserByUsername("offline@example.org")).thenThrow(new IllegalStateException("internal"));
        mvc.perform(post("/login").with(csrf()).param("username", "offline@example.org").param("password", "private"))
                .andExpect(redirectedUrl("/login?error=service"));
        assertThat(mvc.perform(get("/login?error=service")).andReturn().getResponse().getContentAsString())
                .contains("La connexion est momentanément indisponible. Veuillez réessayer plus tard.")
                .doesNotContain("internal", "private");
    }

    @Test
    void unknownAndDisabledMembersGetTheSameError() throws Exception {
        when(users.loadUserByUsername("unknown@example.org")).thenThrow(
                new org.springframework.security.core.userdetails.UsernameNotFoundException("unknown"));
        when(users.loadUserByUsername("disabled@example.org")).thenReturn(
                User.withUsername("disabled@example.org").password(encoder.encode("secret"))
                        .disabled(true).authorities("MEMBER").build());
        for (String name : java.util.List.of("unknown@example.org", "disabled@example.org")) {
            mvc.perform(post("/login").with(csrf()).param("username", name).param("password", "secret"))
                    .andExpect(redirectedUrl("/login?error=credentials"));
        }
    }

    @Test
    void logoutRequiresConfirmationAndInvalidatesSession() throws Exception {
        var session = new org.springframework.mock.web.MockHttpSession();
        mvc.perform(post("/login").session(session).with(csrf()).param("username", "member@example.org")
                .param("password", "member-password")).andExpect(status().is3xxRedirection());
        String html = mvc.perform(get("/authorization-server/logout").contextPath("/authorization-server")
                .session(session)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(html).contains("action=\"/authorization-server/logout\"", "name=\"_csrf\"", "Se déconnecter");
        assertThat(session.getAttribute("SPRING_SECURITY_CONTEXT")).isNotNull();
        var token = java.util.regex.Pattern.compile("name=\"_csrf\"[^>]*value=\"([^\"]+)\"").matcher(html);
        assertThat(token.find()).isTrue();
        mvc.perform(post("/authorization-server/logout").contextPath("/authorization-server")
                        .session(session).param("_csrf", token.group(1)))
                .andExpect(redirectedUrl("/authorization-server/signed-out"));
        assertThat(session.isInvalid()).isTrue();
        assertThat(mvc.perform(get("/signed-out")).andExpect(status().isOk()).andReturn().getResponse().getContentAsString())
                .contains("Vous êtes déconnecté de votre espace adhérent.", "Se reconnecter", "href=\"https://dev.jalle-astro.fr/site/\"");
    }

    @Test
    void rejectsUnregisteredPreproductionCallbackWithTrailingSlash() throws Exception {
        mvc.perform(get("/oauth/authorize").queryParam("client_id", "espaceAdh-web")
                        .queryParam("response_type", "code").queryParam("scope", "ress-adherent-read")
                        .queryParam("redirect_uri", "https://dev.jalle-astro.fr/auth/callback/")
                        .queryParam("state", "test-state")
                        .queryParam("code_challenge", "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM")
                        .queryParam("code_challenge_method", "S256")
                        .with(user(users.loadUserByUsername("member@example.org"))))
                .andExpect(status().isBadRequest())
                .andExpect(header().doesNotExist("Location"));
    }

    @Test
    void publicClientRequiresPkceAndIssuesMemberJwt() throws Exception {
        String callback = "https://dev.jalle-astro.fr/auth/callback";
        String verifier = "dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk";
        var authorize = get("/oauth/authorize").queryParam("client_id", "espaceAdh-web")
                .queryParam("response_type", "code").queryParam("scope", "ress-adherent-read")
                .queryParam("redirect_uri", callback).queryParam("state", "test-state")
                .with(user(users.loadUserByUsername("member@example.org")));
        mvc.perform(authorize).andExpect(result ->
                assertThat(result.getResponse().getRedirectedUrl())
                        .contains("invalid_request", "code_challenge"));
        var redirect = mvc.perform(authorize
                        .queryParam("code_challenge", "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM")
                        .queryParam("code_challenge_method", "S256"))
                .andExpect(status().is3xxRedirection()).andReturn().getResponse().getRedirectedUrl();
        var query = org.springframework.web.util.UriComponentsBuilder.fromUriString(redirect).build().getQueryParams();
        assertThat(query.getFirst("state")).isEqualTo("test-state");
        String code = query.getFirst("code");
        assertThat(code).isNotBlank();
        mvc.perform(exchangeCode(code, verifier + "x", callback)).andExpect(status().is4xxClientError());
        mvc.perform(exchangeCode(code, verifier, callback + "/wrong")).andExpect(status().is4xxClientError());
        // A failed redirect_uri check can invalidate the authorization code.
        redirect = mvc.perform(authorize).andReturn().getResponse().getRedirectedUrl();
        code = org.springframework.web.util.UriComponentsBuilder.fromUriString(redirect)
                .build().getQueryParams().getFirst("code");
        var response = mvc.perform(exchangeCode(code, verifier, callback)).andExpect(status().isOk())
                .andExpect(jsonPath("refresh_token").doesNotExist()).andReturn().getResponse();
        var jwt = decoder.decode(json.readTree(response.getContentAsString()).get("access_token").asText());
        assertThat(jwt.getClaimAsString("idAdherent")).isEqualTo("37");
        assertThat(jwt.getClaimAsString("authorities")).contains("ADMIN", "CONSEIL");
        assertThat(jwt.getClaimAsStringList("scope")).containsExactly("ress-adherent-read");
        mvc.perform(exchangeCode(code, verifier, callback)).andExpect(status().is4xxClientError());
    }

    @Test
    void resumesAuthorizationAfterSpringLogin() throws Exception {
        var request = mvc.perform(get("/authorization-server/oauth/authorize")
                        .contextPath("/authorization-server").accept("text/html")
                        .queryParam("response_type", "code").queryParam("client_id", "espaceAdh-web")
                        .queryParam("redirect_uri", "http://localhost:4200/auth/callback")
                        .queryParam("state", "login-state").queryParam("scope", "ress-adherent-read")
                        .queryParam("code_challenge", "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM")
                        .queryParam("code_challenge_method", "S256"))
                .andExpect(redirectedUrl("/authorization-server/login"))
                .andReturn().getRequest();
        var session = (org.springframework.mock.web.MockHttpSession) request.getSession(false);
        mvc.perform(post("/authorization-server/login").contextPath("/authorization-server")
                        .session(session).with(csrf()).param("username", "member@example.org")
                        .param("password", "wrong"))
                .andExpect(redirectedUrl("/authorization-server/login?error=credentials"));
        mvc.perform(get("/authorization-server/login?error=credentials").contextPath("/authorization-server")
                        .session(session).locale(java.util.Locale.ENGLISH))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Adresse e-mail ou mot de passe incorrect.")));
        var resumed = mvc.perform(post("/authorization-server/login").contextPath("/authorization-server")
                        .session(session).with(csrf()).param("username", "member@example.org")
                        .param("password", "member-password"))
                .andExpect(status().is3xxRedirection()).andReturn().getResponse().getRedirectedUrl();
        assertThat(resumed).startsWith("http://localhost/authorization-server/oauth/authorize?");
        mvc.perform(get(java.net.URI.create(resumed)).contextPath("/authorization-server").session(session))
                .andExpect(redirectedUrlPattern("http://localhost:4200/auth/callback?code=*&state=login-state"));
    }

    @Test
    void tokenCorsUsesFrontendOrigins() throws Exception {
        mvc.perform(options("/authorization-server/oauth/token").contextPath("/authorization-server")
                        .header("Origin", "http://localhost:4200")
                        .header("Access-Control-Request-Method", "POST")
                        .header("Access-Control-Request-Headers", "Content-Type"))
                .andExpect(status().isOk()).andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:4200"));
        mvc.perform(options("/authorization-server/oauth/token").contextPath("/authorization-server")
                        .header("Origin", "https://unregistered.example")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isForbidden());
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder exchangeCode(
            String code, String verifier, String callback) {
        return post("/oauth/token").contentType("application/x-www-form-urlencoded")
                .param("grant_type", "authorization_code").param("client_id", "espaceAdh-web")
                .param("code", code).param("code_verifier", verifier).param("redirect_uri", callback);
    }

    @Test
    void passwordGrantIssuesSignedJwtAndRefreshesIt() throws Exception {
        var response = mvc.perform(post("/oauth/token").with(httpBasic("desktop", "desktop-secret"))
                        .param("grant_type", "password").param("username", "member@example.org")
                        .param("password", "member-password").param("scope", "ress-adherent-read"))
                .andExpect(status().isOk()).andExpect(jsonPath("idAdherent").value("37"))
                .andExpect(jsonPath("authorities").value("ADMIN CONSEIL"))
                .andExpect(jsonPath("refresh_token").isNotEmpty())
                .andReturn().getResponse();
        var body = json.readTree(response.getContentAsString());
        var jwt = decoder.decode(body.get("access_token").asText());
        assertThat(jwt.getClaimAsString("user_name")).isEqualTo("member@example.org");
        assertThat(jwt.getClaimAsString("idAdherent")).isEqualTo("37");
        assertThat(jwt.getClaimAsString("authorities")).contains("ADMIN", "CONSEIL");
        assertThat(jwt.getClaimAsStringList("scope")).containsExactly("ress-adherent-read");
        mvc.perform(post("/oauth/token").with(httpBasic("desktop", "desktop-secret"))
                        .param("grant_type", "refresh_token").param("refresh_token", body.get("refresh_token").asText()))
                .andExpect(status().isOk()).andExpect(jsonPath("access_token").isNotEmpty())
                .andExpect(jsonPath("idAdherent").value("37"));
    }

    @Test
    void clientCredentialsGrantKeepsItsScopes() throws Exception {
        var response = mvc.perform(post("/oauth/token").with(httpBasic("resource", "resource-secret"))
                        .param("grant_type", "client_credentials"))
                .andExpect(status().isOk()).andReturn().getResponse();
        var jwt = decoder.decode(json.readTree(response.getContentAsString()).get("access_token").asText());
        assertThat(jwt.getSubject()).isEqualTo("resource");
        assertThat(jwt.getClaimAsStringList("scope")).contains("ress-autorization-admin");
        assertThat(jwt.getClaims()).doesNotContainKey("idAdherent");
    }

    @Test
    void rejectsWrongPasswordUnauthorizedClientAndScopes() throws Exception {
        mvc.perform(post("/oauth/token").with(httpBasic("desktop", "wrong-secret"))
                        .param("grant_type", "password").param("username", "member@example.org").param("password", "member-password"))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("error").value("invalid_client"));
        mvc.perform(post("/oauth/token").with(httpBasic("desktop", "desktop-secret"))
                        .param("grant_type", "password").param("username", "member@example.org").param("password", "wrong"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("error").value("invalid_grant"));
        mvc.perform(post("/oauth/token").with(httpBasic("resource", "resource-secret"))
                        .param("grant_type", "password").param("username", "member@example.org").param("password", "member-password"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("error").value("unauthorized_client"));
        mvc.perform(post("/oauth/token").with(httpBasic("desktop", "desktop-secret"))
                        .param("grant_type", "password").param("username", "member@example.org")
                        .param("password", "member-password").param("scope", "ress-autorization-admin"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("error").value("invalid_scope"));
    }

    @Test
    void publishesOnlyThePublicSigningKey() throws Exception {
        mvc.perform(get("/oauth/token_key")).andExpect(status().isOk())
                .andExpect(jsonPath("$.value").value(org.hamcrest.Matchers.containsString("BEGIN PUBLIC KEY")));
        mvc.perform(get("/oauth/jwks")).andExpect(status().isOk())
                .andExpect(jsonPath("$.keys[0].n").exists()).andExpect(jsonPath("$.keys[0].d").doesNotExist());
    }

    @Test
    void historicalDeleteRevokesTheCurrentAuthorization() throws Exception {
        var response = mvc.perform(post("/oauth/token").with(httpBasic("desktop", "desktop-secret"))
                        .param("grant_type", "password").param("username", "member@example.org").param("password", "member-password"))
                .andExpect(status().isOk()).andReturn().getResponse();
        var body = json.readTree(response.getContentAsString());
        mvc.perform(delete("/oauth/token").header("Authorization", "Bearer " + body.get("access_token").asText()))
                .andExpect(status().isOk());
        mvc.perform(post("/oauth/token").with(httpBasic("desktop", "desktop-secret"))
                        .param("grant_type", "refresh_token").param("refresh_token", body.get("refresh_token").asText()))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("error").value("invalid_grant"));
    }

    @Test
    void revocationInvalidatesRefreshToken() throws Exception {
        var response = mvc.perform(post("/oauth/token").with(httpBasic("desktop", "desktop-secret"))
                        .param("grant_type", "password").param("username", "member@example.org").param("password", "member-password"))
                .andExpect(status().isOk()).andReturn().getResponse();
        String refresh = json.readTree(response.getContentAsString()).get("refresh_token").asText();
        mvc.perform(post("/oauth/revoke").with(httpBasic("desktop", "desktop-secret"))
                        .param("token", refresh).param("token_type_hint", "refresh_token"))
                .andExpect(status().isOk());
        mvc.perform(post("/oauth/token").with(httpBasic("desktop", "desktop-secret"))
                        .param("grant_type", "refresh_token").param("refresh_token", refresh))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("error").value("invalid_grant"));
    }
}
