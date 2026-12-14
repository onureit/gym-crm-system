package kz.olzhas.web.security;

import kz.olzhas.exceptions.AuthenticationException;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

/** Username and password taken from an HTTP Basic "Authorization" header. */
public record BasicCredentials(String username, String password) {
    private static final String PREFIX = "Basic ";

    public static BasicCredentials parse(String header) {
        if (header == null || !header.regionMatches(true, 0, PREFIX, 0, PREFIX.length())) {
            throw new AuthenticationException("Authentication is required.");
        }
        String decoded;
        try {
            decoded = new String(Base64.getDecoder().decode(header.substring(PREFIX.length()).trim()),
                    StandardCharsets.UTF_8);
        } catch (IllegalArgumentException e) {
            throw new AuthenticationException("Malformed Authorization header.");
        }
        int separator = decoded.indexOf(':');
        if (separator <= 0) {
            throw new AuthenticationException("Malformed Authorization header.");
        }

        return new BasicCredentials(decoded.substring(0, separator), decoded.substring(separator + 1));
    }

    @Override
    public String toString() {
        return "BasicCredentials[username=" + username + ", password=****]";
    }
}
