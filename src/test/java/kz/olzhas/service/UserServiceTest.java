package kz.olzhas.service;

import kz.olzhas.TestData;
import kz.olzhas.dao.UserDao;
import kz.olzhas.exceptions.AuthenticationException;
import kz.olzhas.exceptions.ConflictException;
import kz.olzhas.exceptions.ForbiddenException;
import kz.olzhas.exceptions.ValidationException;
import kz.olzhas.metrics.GymMetrics;
import kz.olzhas.model.User;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@RunWith(MockitoJUnitRunner.StrictStubs.class)
public class UserServiceTest {
    @Mock private UserDao userDao;
    @Mock private AuthenticationService authenticationService;
    @Mock private GymMetrics metrics;
    private UserService service;
    private User user;

    @Before
    public void setUp() {
        service = new UserService(userDao, authenticationService, metrics);
        user = TestData.trainee("John", "Smith").getUser();
    }

    @Test
    public void changePasswordStoresTheNewPassword() {
        when(authenticationService.authenticate("John.Smith", TestData.PASSWORD)).thenReturn(user);

        service.changePassword("John.Smith", TestData.PASSWORD, "newPass123");

        assertEquals("newPass123", user.getPassword());
        verify(userDao).update(user);
    }

    @Test
    public void changePasswordRequiresTheOldPassword() {
        when(authenticationService.authenticate("John.Smith", "wrong"))
                .thenThrow(new AuthenticationException("Invalid username or password."));

        assertThrows(AuthenticationException.class,
                () -> service.changePassword("John.Smith", "wrong", "newPass123"));
        verifyNoInteractions(userDao);
    }

    @Test
    public void changePasswordRejectsABlankPasswordBeforeAuthenticating() {
        assertThrows(ValidationException.class,
                () -> service.changePassword("John.Smith", TestData.PASSWORD, " "));
        verifyNoInteractions(authenticationService, userDao);
    }

    @Test
    public void changePasswordIsForbiddenForDeactivatedUsers() {
        user.setActive(false);
        when(authenticationService.authenticate("John.Smith", TestData.PASSWORD)).thenReturn(user);

        assertThrows(ForbiddenException.class,
                () -> service.changePassword("John.Smith", TestData.PASSWORD, "newPass123"));
        verify(userDao, never()).update(user);
    }

    @Test
    public void changeActiveStatusSwitchesTheState() {
        service.changeActiveStatus(user, false);
        assertFalse(user.isActive());

        service.changeActiveStatus(user, true);
        assertTrue(user.isActive());
        verify(metrics).userStatusChanged(false);
        verify(metrics).userStatusChanged(true);
    }

    @Test
    public void changeActiveStatusIsNotIdempotent() {
        service.changeActiveStatus(user, false);

        ConflictException e = assertThrows(ConflictException.class,
                () -> service.changeActiveStatus(user, false));
        assertEquals("User John.Smith is already inactive.", e.getMessage());
        assertFalse(user.isActive());
    }

    @Test
    public void ensureActiveAcceptsActiveAndRejectsInactiveUsers() {
        service.ensureActive(user);

        user.setActive(false);
        assertThrows(ForbiddenException.class, () -> service.ensureActive(user));
    }
}
