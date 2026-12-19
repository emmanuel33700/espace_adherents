package fr.espaceadh.security;

import org.springframework.web.util.UriComponentsBuilder;

public final class AccountLinks {
    private AccountLinks() {}

    public static String activation(String url, String mail, long id) {
        return link(url, "mail", mail, id);
    }

    public static String reset(String url, String key, long id) {
        return link(url, "key", key, id);
    }

    private static String link(String url, String name, String value, long id) {
        return UriComponentsBuilder.fromUriString(url.replaceAll("/+$", ""))
                .queryParam(name, "{value}").queryParam("id", "{id}")
                .encode().buildAndExpand(value, id).toUriString();
    }
}
