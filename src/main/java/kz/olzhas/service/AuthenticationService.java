package kz.olzhas.service;

import kz.olzhas.dao.UserDao;
import kz.olzhas.exceptions.AuthenticationException;
import kz.olzhas.metrics.GymMetrics;
import kz.olzhas.model.User;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/** Checks username and password matching for any user, trainee or trainer. */
@Service
@Transactional(readOnly = true)
public class AuthenticationService {
    private static final Logger LOGGER = LoggerFactory.getLogger(AuthenticationService.class);
    private static final String INVALID_CREDENTIALS = "Invalid username or password.";

    private final UserDao userDao;
    private final GymMetrics metrics;

    public AuthenticationService(UserDao userDao, GymMetrics metrics) {
        this.userDao = userDao;
        this.metrics = metrics;
    }

    public User authenticate(String username, String password) {
        if (username == null || password == null) {
            throw fail(username);
        }
        User user = userDao.findByUsername(username)
                .filter(found -> passwordMatches(found.getPassword(), password))
                .orElseThrow(() -> fail(username));
        metrics.authenticationAttempt(true);
        LOGGER.debug("User {} authenticated", username);

        return user;
    }

    /** Constant-time comparison, so response timing does not reveal how much of a password matched. */
    private static boolean passwordMatches(String expected, String actual) {
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8), actual.getBytes(StandardCharsets.UTF_8));
    }

    private AuthenticationException fail(String username) {
        metrics.authenticationAttempt(false);
        LOGGER.warn("Authentication failed for username: {}", username);

        return new AuthenticationException(INVALID_CREDENTIALS);
    }
}
