package fr.espaceadh.security;

import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class AccountLinksTest {
    @Test
    void preservesDeploymentPathAndDecodesOnce() {
        String base = "https://example.org/site/auth/";
        URI activation = URI.create(AccountLinks.activation(base + "register//", "a+b@example.org", 37));
        assertEquals("/site/auth/register", activation.getPath());
        assertEquals("mail=a+b@example.org&id=37", URLDecoder.decode(activation.getRawQuery(), StandardCharsets.UTF_8));
        URI reset = URI.create(AccountLinks.reset(base + "validreinitpwd/", "a+b&c", 37));
        assertEquals("/site/auth/validreinitpwd", reset.getPath());
        assertEquals("key=a%2Bb%26c&id=37", reset.getRawQuery());
        assertEquals("key=a+b&c&id=37", URLDecoder.decode(reset.getRawQuery(), StandardCharsets.UTF_8));
    }
}
