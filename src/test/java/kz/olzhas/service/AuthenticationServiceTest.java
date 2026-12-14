package kz.olzhas.service;

import kz.olzhas.TestData;
import kz.olzhas.exceptions.AuthenticationException;
import kz.olzhas.exceptions.UserBlockedException;
import kz.olzhas.metrics.GymMetrics;
import kz.olzhas.web.security.JwtService;
import kz.olzhas.web.security.LoginAttemptService;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@RunWith(MockitoJUnitRunner.StrictStubs.class)
public class AuthenticationServiceTest {
    @Mock private AuthenticationManager authenticationManager;
    @Mock private LoginAttemptService loginAttempts;
    @Mock private JwtService jwtService;
    @Mock private GymMetrics metrics;
    private AuthenticationService service;

    @Before
    public void setUp() {
        service = new AuthenticationService(authenticationManager, loginAttempts, jwtService, metrics);
    }

    @Test
    public void loginReturnsATokenWhenTheCredentialsMatch() {
        when(authenticationManager.authenticate(any())).thenReturn(
                UsernamePasswordAuthenticationToken.authenticated("John.Smith", null, List.of()));
        when(jwtService.generateToken("John.Smith")).thenReturn("token");

        assertEquals("token", service.login("John.Smith", TestData.PASSWORD));
        verify(loginAttempts).loginSucceeded("John.Smith");
        verify(metrics).authenticationAttempt(true);
    }

    @Test
    public void loginRejectsWrongCredentialsAndCountsTheFailure() {
        when(authenticationManager.authenticate(any())).thenThrow(new BadCredentialsException("bad"));

        AuthenticationException e = assertThrows(AuthenticationException.class,
                () -> service.login("John.Smith", "wrong"));
        assertEquals("Invalid username or password.", e.getMessage());
        verify(loginAttempts).loginFailed("John.Smith");
        verify(metrics).authenticationAttempt(false);
        verifyNoInteractions(jwtService);
    }

    @Test
    public void loginRejectsABlockedUserWithoutCheckingThePassword() {
        when(loginAttempts.isBlocked("John.Smith")).thenReturn(true);

        UserBlockedException e = assertThrows(UserBlockedException.class,
                () -> service.login("John.Smith", TestData.PASSWORD));
        assertEquals("User John.Smith is blocked for 5 minutes after 3 failed logins.", e.getMessage());
        verify(metrics).authenticationAttempt(false);
        verifyNoInteractions(authenticationManager, jwtService);
    }
}
