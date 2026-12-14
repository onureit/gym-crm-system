package kz.olzhas.web.security;

import org.junit.Before;
import org.junit.Test;

import java.time.Duration;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class LoginAttemptServiceTest {
    private static final String USER = "John.Smith";

    private MutableClock clock;
    private LoginAttemptService service;

    @Before
    public void setUp() {
        clock = new MutableClock();
        service = new LoginAttemptService(clock);
    }

    @Test
    public void userIsNotBlockedBeforeTheThirdFailure() {
        service.loginFailed(USER);
        service.loginFailed(USER);

        assertFalse(service.isBlocked(USER));
    }

    @Test
    public void thirdFailureBlocksTheUserForFiveMinutes() {
        failThreeTimes();

        assertTrue(service.isBlocked(USER));
        clock.advance(Duration.ofMinutes(4).plusSeconds(59));
        assertTrue(service.isBlocked(USER));
        clock.advance(Duration.ofSeconds(1));
        assertFalse(service.isBlocked(USER));
    }

    @Test
    public void afterTheBlockExpiresCountingStartsAgain() {
        failThreeTimes();
        clock.advance(LoginAttemptService.BLOCK_DURATION);

        service.loginFailed(USER);

        assertFalse(service.isBlocked(USER));
    }

    @Test
    public void successfulLoginResetsTheFailures() {
        service.loginFailed(USER);
        service.loginFailed(USER);
        service.loginSucceeded(USER);
        service.loginFailed(USER);

        assertFalse(service.isBlocked(USER));
    }

    @Test
    public void blockingOneUserDoesNotAffectOthers() {
        failThreeTimes();

        assertFalse(service.isBlocked("Jane.Doe"));
    }

    private void failThreeTimes() {
        for (int i = 0; i < LoginAttemptService.MAX_FAILED_ATTEMPTS; i++) {
            service.loginFailed(USER);
        }
    }
}
