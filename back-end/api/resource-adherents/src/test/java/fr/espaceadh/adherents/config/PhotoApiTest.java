package fr.espaceadh.adherents.config;

import fr.espaceadh.adherents.controller.AdherentApiController;
import fr.espaceadh.adherents.dto.*;
import fr.espaceadh.adherents.service.*;
import fr.espaceadh.lib.mail.GestionMail;
import fr.espaceadh.security.OAuth2ResourceServerConfigJwt;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.util.List;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.*;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.test.context.junit.jupiter.web.SpringJUnitWebConfig;
import org.springframework.test.web.servlet.*;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringJUnitWebConfig(PhotoApiTest.Config.class)
class PhotoApiTest {
    @TempDir static Path directory;
    @Configuration @EnableWebMvc @EnableWebSecurity
    @Import({AdherentMethodSecurityConfig.class, AdherentApiController.class})
    static class Config {
        @Bean SecurityFilterChain chain(HttpSecurity http) throws Exception {
            return new OAuth2ResourceServerConfigJwt().apiSecurity(http);
        }
        @Bean JwtDecoder decoder() {
            return token -> {
                if (token.equals("bad")) throw new BadJwtException("invalid");
                return Jwt.withTokenValue(token).header("alg","RS256").subject(token)
                        .claim("scope", token.equals("limited") ? "other" : token.equals("readonly") ? "ress-adherent-read" : "ress-adherent-read ress-adherent-write")
                        .claim("authorities",token.equals("board") ? "ADHERENT CONSEIL" : token.equals("boardOnly") ? "CONSEIL" : "ADHERENT").build();
            };
        }
        @org.springframework.web.context.annotation.RequestScope
        @Bean PhotoService photos(AdherentService members) throws IOException {
            return new PhotoService(members, directory.toRealPath().toString());
        }
        @Bean AdherentService members() { return mock(AdherentService.class); }
        @Bean GestionMail mail() { return mock(GestionMail.class); }
        @Bean AdherentPurgeBatchService purge() { return mock(AdherentPurgeBatchService.class); }
        @Bean AdherentEvenementsService events() { return mock(AdherentEvenementsService.class); }
        @Bean AdherentListeDiffusionService lists() { return mock(AdherentListeDiffusionService.class); }
    }

    @Autowired AdherentService members;
    @Autowired WebApplicationContext context;
    @Autowired org.springframework.security.web.FilterChainProxy security;
    MockMvc mvc;
    AdherentDto member = new AdherentDto();
    static final String URL = "/adherent/37/photo";

    @BeforeEach void setup() throws Exception {
        reset(members);
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .addFilters(new fr.espaceadh.security.CorsFilter("http://localhost:4200"), security).build();
        member.setId(37L);
        member.setEmail("owner");
        member.setLienPhotoProfil("old.jpg");
        Files.write(directory.resolve("old.jpg"), jpeg(2));
        when(members.recupererAdherent(37L)).thenReturn(member);
        var viewer = new AdherentDto();
        viewer.setId(2L);
        when(members.recupererAdherent("other")).thenReturn(viewer);
    }

    byte[] jpeg(int width) throws Exception {
        var out = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(width,2,BufferedImage.TYPE_INT_RGB),"jpg",out);
        return out.toByteArray();
    }

    ResultActions read(String user) throws Exception {
        return mvc.perform(get(URL).accept("image/png").header("Authorization","Bearer "+user));
    }

    void check(String user,int width) throws Exception {
        byte[] bytes = read(user).andExpect(status().isOk()).andExpect(content().contentType("image/png"))
                .andExpect(header().string("Cache-Control","private, no-store"))
                .andExpect(header().string("X-Content-Type-Options","nosniff"))
                .andReturn().getResponse().getContentAsByteArray();
        assertThat(bytes).startsWith((byte)137,(byte)80,(byte)78,(byte)71);
        assertThat(ImageIO.read(new ByteArrayInputStream(bytes)).getWidth()).isEqualTo(width);
    }

    @Test void visibility() throws Exception {
        check("owner",2);
        check("board",2);
        read("boardOnly").andExpect(status().isForbidden());
        member.setPublicContact(true);
        member.setAdhesionSaisonCourante(true);
        check("other",2);
        member.setPublicContact(false);
        read("other").andExpect(status().isNotFound());
        var link = new LienAdherentsDto();
        link.setIdAdhRepresentant(2L);
        link.setIdAdhRepresente(37L);
        when(members.getLiensAdherent(2L)).thenReturn(List.of(link));
        check("other",2);
        when(members.getLiensAdherent(2L)).thenReturn(List.of());
        read("other").andExpect(status().isNotFound());
    }

    @Test void errors() throws Exception {
        mvc.perform(get(URL).param("access_token","owner")).andExpect(status().isUnauthorized())
                .andExpect(header().exists("WWW-Authenticate"));
        read("bad").andExpect(status().isUnauthorized()).andExpect(header().exists("WWW-Authenticate"));
        read("limited").andExpect(status().isForbidden());
        for (String id : List.of("abc","0","-1","9223372036854775808"))
            mvc.perform(get("/adherent/"+id+"/photo").header("Authorization","Bearer owner")).andExpect(status().isBadRequest());
        mvc.perform(get("/adherent/42/photo").header("Authorization","Bearer owner")).andExpect(status().isNotFound());
        Files.createSymbolicLink(directory.resolve("link"),directory.resolve("old.jpg"));
        for (String key : List.of("","missing","../old.jpg","link")) {
            member.setLienPhotoProfil(key);
            read("owner").andExpect(status().isNotFound()).andExpect(content().bytes(new byte[0]));
        }
        mvc.perform(options(URL).header("Origin","http://localhost:4200")
                .header("Access-Control-Request-Method","GET").header("Access-Control-Request-Headers","Authorization"))
                .andExpect(status().isOk()).andExpect(header().string("Access-Control-Allow-Origin","http://localhost:4200"));
    }

    ResultActions upload(String user,byte[] data) throws Exception {
        return mvc.perform(multipart(HttpMethod.PUT,URL).file(new MockMultipartFile("file",data))
                .param("fileName","../attack").header("Authorization","Bearer "+user));
    }

    @Test void replace() throws Exception {
        member.setLienPhotoProfil(null);
        when(members.updateLienPhotoAdherent(eq(37L),anyString())).thenAnswer(call -> {
            member.setLienPhotoProfil(call.getArgument(1));
            return true;
        });
        upload("readonly",jpeg(1)).andExpect(status().isForbidden());
        upload("owner",new byte[10 * 1024 * 1024 + 1]).andExpect(status().isBadRequest());
        upload("other",jpeg(1)).andExpect(status().isForbidden());
        upload("owner",new byte[10]).andExpect(status().isBadRequest());
        upload("owner",jpeg(4097)).andExpect(status().isBadRequest());
        for (int width : List.of(3,4)) {
            upload("owner",jpeg(width)).andExpect(status().isOk()).andExpect(content().bytes(new byte[0]));
            assertThat(member.getLienPhotoProfil()).matches("[a-f0-9-]{36}\\.png");
            check("owner",width);
        }
    }
}
