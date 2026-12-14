package kz.olzhas.service;

import kz.olzhas.TestData;
import kz.olzhas.dao.UserDao;
import kz.olzhas.exceptions.AuthenticationException;
import kz.olzhas.metrics.GymMetrics;
import kz.olzhas.model.User;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;

import java.util.Optional;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@RunWith(MockitoJUnitRunner.StrictStubs.class)
public class AuthenticationServiceTest {
    @Mock private UserDao userDao;
    @Mock private GymMetrics metrics;
    private AuthenticationService service;
    private User user;

    @Before
    public void setUp() {
        service = new AuthenticationService(userDao, metrics);
        user = TestData.trainee("John", "Smith").getUser();
    }

    @Test
    public void authenticateReturnsTheUserWhenThePasswordMatches() {
        when(userDao.findByUsername("John.Smith")).thenReturn(Optional.of(user));

        assertSame(user, service.authenticate("John.Smith", TestData.PASSWORD));
        verify(metrics).authenticationAttempt(true);
    }

    @Test
    public void authenticateRejectsAWrongPassword() {
        when(userDao.findByUsername("John.Smith")).thenReturn(Optional.of(user));

        AuthenticationException e = assertThrows(AuthenticationException.class,
                () -> service.authenticate("John.Smith", "wrong"));
        assertEquals("Invalid username or password.", e.getMessage());
        verify(metrics).authenticationAttempt(false);
    }

    @Test
    public void authenticateRejectsAnUnknownUserWithTheSameMessage() {
        when(userDao.findByUsername("Nobody")).thenReturn(Optional.empty());

        AuthenticationException e = assertThrows(AuthenticationException.class,
                () -> service.authenticate("Nobody", TestData.PASSWORD));
        assertEquals("Invalid username or password.", e.getMessage());
    }

    @Test
    public void authenticateRejectsMissingCredentialsWithoutQuerying() {
        assertThrows(AuthenticationException.class, () -> service.authenticate(null, "x"));
        assertThrows(AuthenticationException.class, () -> service.authenticate("John.Smith", null));
        verifyNoInteractions(userDao);
    }
}
