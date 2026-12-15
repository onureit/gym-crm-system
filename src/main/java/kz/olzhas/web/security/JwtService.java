package kz.olzhas.web.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtBuilder;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;
import java.util.UUID;

import javax.crypto.SecretKey;

@Service
public class JwtService {
    public static final String SERVICE_SUBJECT = "gym-crm";
    private static final Duration SERVICE_TOKEN_EXPIRATION = Duration.ofMinutes(5);
    private static final Logger LOGGER = LoggerFactory.getLogger(JwtService.class);

    private final SecretKey key;
    private final Duration expiration;
    private final Clock clock;
    private final JwtParser parser;
    private final TokenBlacklist blacklist;

    public JwtService(SecurityProperties properties, TokenBlacklist blacklist, Clock clock) {
        this.key = Keys.hmacShaKeyFor(properties.jwt().secret().getBytes(StandardCharsets.UTF_8));
        this.expiration = properties.jwt().expiration();
        this.clock = clock;
        this.blacklist = blacklist;
        this.parser = Jwts.parser()
                .verifyWith(key)
                .clock(() -> Date.from(clock.instant()))
                .build();
    }

    public String generateToken(String username) {
        return builder(username, expiration).compact();
    }

    public String generateServiceToken() {
        return builder(SERVICE_SUBJECT, SERVICE_TOKEN_EXPIRATION).claim("role", "SERVICE").compact();
    }

    private JwtBuilder builder(String subject, Duration validity) {
        Instant now = clock.instant();

        return Jwts.builder()
                .id(UUID.randomUUID().toString())
                .subject(subject)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(validity)))
                .signWith(key);
    }

    public Duration getExpiration() {
        return expiration;
    }

    public Optional<String> authenticate(String token) {
        return parse(token)
                .filter(claims -> !blacklist.isRevoked(claims.getId()))
                .map(Claims::getSubject);
    }

    public void revoke(String token) {
        parse(token).ifPresent(claims -> {
            blacklist.revoke(claims.getId(), claims.getExpiration().toInstant());
            LOGGER.info("User {} logged out", claims.getSubject());
        });
    }

    private Optional<Claims> parse(String token) {
        try {
            return Optional.of(parser.parseSignedClaims(token).getPayload());
        } catch (JwtException | IllegalArgumentException e) {
            LOGGER.debug("Rejected token: {}", e.getClass().getSimpleName());

            return Optional.empty();
        }
    }
}
