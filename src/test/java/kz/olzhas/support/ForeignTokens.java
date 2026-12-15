package kz.olzhas.support;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

/** Tokens that look like Gym CRM tokens but were not issued by it, for security scenarios. */
public final class ForeignTokens {
    public static final String MALFORMED = "not-a-jwt";
    private static final String OTHER_KEY = "another-secret-key-with-at-least-32-bytes!";

    private ForeignTokens() {
    }

    /** A well-formed token for {@code subject}, valid for five minutes, but signed with a key Gym CRM does not use. */
    public static String signedWithAnotherKey(String subject) {
        return Jwts.builder()
                .id(UUID.randomUUID().toString())
                .subject(subject)
                .issuedAt(new Date())
                .expiration(Date.from(Instant.now().plusSeconds(300)))
                .signWith(Keys.hmacShaKeyFor(OTHER_KEY.getBytes(StandardCharsets.UTF_8)))
                .compact();
    }

    /** Maps the wording used in the feature files to a token; "no token" is {@code null}. */
    public static String describedAs(String description, String subject) {
        return switch (description) {
            case "no token" -> null;
            case "a malformed token" -> MALFORMED;
            case "a token signed with another key" -> signedWithAnotherKey(subject);
            default -> throw new IllegalArgumentException("Unknown token: " + description);
        };
    }
}
