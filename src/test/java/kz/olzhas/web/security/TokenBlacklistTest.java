package kz.olzhas.web.security;

import org.junit.Test;

import java.time.Duration;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class TokenBlacklistTest {

    @Test
    public void revokedIdsAreRememberedUntilTheyExpire() {
        MutableClock clock = new MutableClock();
        TokenBlacklist blacklist = new TokenBlacklist(clock);

        blacklist.revoke("a", clock.instant().plus(Duration.ofMinutes(10)));
        assertTrue(blacklist.isRevoked("a"));
        assertFalse(blacklist.isRevoked("b"));

        clock.advance(Duration.ofMinutes(10));
        blacklist.revoke("b", clock.instant().plus(Duration.ofMinutes(10)));

        assertFalse(blacklist.isRevoked("a"));
        assertTrue(blacklist.isRevoked("b"));
    }
}
