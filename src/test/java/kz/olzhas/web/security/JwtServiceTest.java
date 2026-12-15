package kz.olzhas.web.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

import org.junit.Before;
import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Date;
import java.util.List;
import java.util.Optional;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

public class JwtServiceTest {
    private static final SecurityProperties PROPERTIES = new SecurityProperties(
            new SecurityProperties.Jwt("unit-test-secret-key-with-at-least-32-bytes", Duration.ofHours(1)),
            new SecurityProperties.Cors(List.of("http://localhost:3000")));

    private MutableClock clock;
    private JwtService service;

    @Before
    public void setUp() {
        clock = new MutableClock();
        service = new JwtService(PROPERTIES, new TokenBlacklist(clock), clock);
    }

    @Test
    public void generatedTokenAuthenticatesItsUser() {
        String token = service.generateToken("John.Smith");

        assertEquals(Optional.of("John.Smith"), service.authenticate(token));
        assertEquals(Duration.ofHours(1), service.getExpiration());
    }

    @Test
    public void everyTokenIsUnique() {
        assertNotEquals(service.generateToken("John.Smith"), service.generateToken("John.Smith"));
    }

    @Test
    public void expiredTokenIsRejected() {
        String token = service.generateToken("John.Smith");
        clock.advance(Duration.ofHours(1).plusSeconds(1));

        assertTrue(service.authenticate(token).isEmpty());
    }

    @Test
    public void tamperedOrMalformedTokensAreRejected() {
        String token = service.generateToken("John.Smith");

        assertTrue(service.authenticate(token.substring(0, token.length() - 2) + "xx").isEmpty());
        assertTrue(service.authenticate("not-a-token").isEmpty());
        assertTrue(service.authenticate("").isEmpty());
    }

    @Test
    public void tokenSignedWithAnotherKeyIsRejected() {
        SecurityProperties other = new SecurityProperties(
                new SecurityProperties.Jwt("another-secret-key-that-is-at-least-32-bytes", Duration.ofHours(1)),
                PROPERTIES.cors());
        String foreign = new JwtService(other, new TokenBlacklist(clock), clock).generateToken("John.Smith");

        assertTrue(service.authenticate(foreign).isEmpty());
    }

    @Test
    public void revokedTokenIsRejectedButOtherTokensStillWork() {
        String revoked = service.generateToken("John.Smith");
        String other = service.generateToken("John.Smith");

        service.revoke(revoked);

        assertTrue(service.authenticate(revoked).isEmpty());
        assertEquals(Optional.of("John.Smith"), service.authenticate(other));
    }

    @Test
    public void serviceTokenIsSignedWithTheServiceRoleAndExpiresQuickly() {
        Claims claims = Jwts.parser()
                .verifyWith(Keys.hmacShaKeyFor(PROPERTIES.jwt().secret().getBytes(StandardCharsets.UTF_8)))
                .clock(() -> Date.from(clock.instant()))
                .build()
                .parseSignedClaims(service.generateServiceToken())
                .getPayload();

        assertEquals(JwtService.SERVICE_SUBJECT, claims.getSubject());
        assertEquals("SERVICE", claims.get("role", String.class));
        assertEquals(Duration.ofMinutes(5).toMillis(),
                claims.getExpiration().getTime() - claims.getIssuedAt().getTime());
    }

    @Test
    public void revokingAnInvalidTokenDoesNothing() {
        service.revoke("not-a-token");
    }
}
