package fr.espaceadh.utilitaire.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import fr.espaceadh.utilitaire.dto.DocumentDto;
import fr.espaceadh.utilitaire.service.DocumentService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.Resource;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.file.Files;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;

@Disabled("Le téléchargement binaire via getFichier reste à implémenter")
class DocumentsDownloadTest {
    @TempDir Path directory;
    DocumentsApiController controller;
    DocumentService service;
    DocumentDto document;

    @BeforeEach void setup() {
        controller = new DocumentsApiController(new ObjectMapper(), new MockHttpServletRequest());
        service = (DocumentService) java.lang.reflect.Proxy.newProxyInstance(
                DocumentService.class.getClassLoader(), new Class<?>[]{DocumentService.class},
                (proxy, method, args) -> method.getName().equals("getDocument") && Long.valueOf(42L).equals(args[0]) ? document : null);
        ReflectionTestUtils.setField(controller, "documentService", service);
        ReflectionTestUtils.setField(controller, "env", new MockEnvironment().withProperty("folder.path.document", directory.toString()));
        document = new DocumentDto();
        document.setFichier(true);
        document.setIdAuthority(1);
        document.setNonFichier("guide.pdf");
        login("ADHERENT");
    }
    void login(String role) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("user", "", AuthorityUtils.createAuthorityList(role)));
    }
    @AfterEach void clear() { SecurityContextHolder.clearContext(); }

    @Test void downloadsBinaryWithoutCaching() throws Exception {
        Files.writeString(directory.resolve("guide.pdf"), "contenu");
        var response = controller.getFichier(42L);
        assertEquals(200, response.getStatusCode().value());
        assertEquals("no-store", response.getHeaders().getCacheControl());
        assertTrue(response.getHeaders().getContentDisposition().isAttachment());
        Resource resource = assertInstanceOf(Resource.class, response.getBody());
        try (var stream = resource.getInputStream()) {
            assertEquals("contenu", new String(stream.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8));
        }
    }
    @Test void deniesInsufficientAndUnknownLevels() {
        document.setIdAuthority(2);
        assertEquals(403, controller.getFichier(42L).getStatusCode().value());
        document.setIdAuthority(0);
        assertEquals(403, controller.getFichier(42L).getStatusCode().value());
    }
    @Test void higherLevelCanDownload() throws Exception {
        login("ADMIN");
        document.setIdAuthority(4);
        downloadsBinaryWithoutCaching();
    }
    @Test void missingDocumentAndFileReturn404() {
        assertEquals(404, controller.getFichier(99L).getStatusCode().value());
        assertEquals(404, controller.getFichier(42L).getStatusCode().value());
        document.setFichier(false);
        assertEquals(404, controller.getFichier(42L).getStatusCode().value());
    }
    @Test void blocksTraversalAndTemporaryFiles() {
        for (String name : new String[]{"../secret", "/etc/passwd", "..\\secret", "42.tmp", ".env"}) {
            document.setNonFichier(name);
            assertEquals(404, controller.getFichier(42L).getStatusCode().value(), name);
        }
    }
    @Test void blocksSymbolicLinksOutsideStorage() throws Exception {
        Path outside = Files.createTempFile("document-external", ".txt");
        try {
            Files.createSymbolicLink(directory.resolve("guide.pdf"), outside);
            assertEquals(404, controller.getFichier(42L).getStatusCode().value());
        } finally { Files.deleteIfExists(outside); }
    }
}
