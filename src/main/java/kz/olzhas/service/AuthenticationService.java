package kz.olzhas.service;

import kz.olzhas.exceptions.AuthenticationException;
import kz.olzhas.exceptions.UserBlockedException;
import kz.olzhas.metrics.GymMetrics;
import kz.olzhas.web.security.JwtService;
import kz.olzhas.web.security.LoginAttemptService;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

@Service
public class AuthenticationService {
    private static final Logger LOGGER = LoggerFactory.getLogger(AuthenticationService.class);

    private final AuthenticationManager authenticationManager;
    private final LoginAttemptService loginAttempts;
    private final JwtService jwtService;
    private final GymMetrics metrics;

    public AuthenticationService(AuthenticationManager authenticationManager,
            LoginAttemptService loginAttempts, JwtService jwtService, GymMetrics metrics) {
        this.authenticationManager = authenticationManager;
        this.loginAttempts = loginAttempts;
        this.jwtService = jwtService;
        this.metrics = metrics;
    }

    public String login(String username, String password) {
        if (loginAttempts.isBlocked(username)) {
            metrics.authenticationAttempt(false);
            LOGGER.warn("Login rejected: user {} is temporarily blocked", username);
            throw new UserBlockedException("User " + username + " is blocked for "
                    + LoginAttemptService.BLOCK_DURATION.toMinutes() + " minutes after "
                    + LoginAttemptService.MAX_FAILED_ATTEMPTS + " failed logins.");
        }
        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(username, password));
        } catch (org.springframework.security.core.AuthenticationException e) {
            loginAttempts.loginFailed(username);
            metrics.authenticationAttempt(false);
            LOGGER.warn("Login failed for username: {}", username);
            throw new AuthenticationException("Invalid username or password.");
        }
        loginAttempts.loginSucceeded(username);
        metrics.authenticationAttempt(true);
        LOGGER.info("User {} logged in", username);

        return jwtService.generateToken(authentication.getName());
    }
}
