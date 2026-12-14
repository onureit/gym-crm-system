package kz.olzhas.web.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class LoginAttemptService {
    public static final int MAX_FAILED_ATTEMPTS = 3;
    public static final Duration BLOCK_DURATION = Duration.ofMinutes(5);
    private static final Logger LOGGER = LoggerFactory.getLogger(LoginAttemptService.class);

    private final Map<String, Attempts> attempts = new ConcurrentHashMap<>();
    private final Clock clock;

    public LoginAttemptService(Clock clock) {
        this.clock = clock;
    }

    public boolean isBlocked(String username) {
        Attempts current = attempts.get(username);

        return current != null && current.isBlockedAt(clock.instant());
    }

    public void loginFailed(String username) {
        Instant now = clock.instant();
        Attempts updated = attempts.compute(username, (key, current) -> {
            int failures = current == null || current.blockExpiredAt(now) ? 1 : current.failures() + 1;

            return new Attempts(failures,
                    failures >= MAX_FAILED_ATTEMPTS ? now.plus(BLOCK_DURATION) : null);
        });
        if (updated.blockedUntil() != null) {
            LOGGER.warn("User {} is blocked until {} after {} failed logins",
                    username, updated.blockedUntil(), updated.failures());
        }
    }

    public void loginSucceeded(String username) {
        attempts.remove(username);
    }

    private record Attempts(int failures, Instant blockedUntil) {
        boolean isBlockedAt(Instant now) {
            return blockedUntil != null && now.isBefore(blockedUntil);
        }

        boolean blockExpiredAt(Instant now) {
            return blockedUntil != null && !now.isBefore(blockedUntil);
        }
    }
}
