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
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@RunWith(MockitoJUnitRunner.StrictStubs.class)
public class UserServiceTest {
    @Mock private UserDao userDao;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private GymMetrics metrics;
    private UserService service;
    private User user;

    @Before
    public void setUp() {
        service = new UserService(userDao, passwordEncoder, metrics);
        user = TestData.trainee("John", "Smith").getUser();
    }

    @Test
    public void getByUsernameReturnsTheUser() {
        when(userDao.findByUsername("John.Smith")).thenReturn(Optional.of(user));

        assertSame(user, service.getByUsername("John.Smith"));
    }

    @Test
    public void getByUsernameRejectsAnUnknownUser() {
        when(userDao.findByUsername("Nobody")).thenReturn(Optional.empty());

        assertThrows(AuthenticationException.class, () -> service.getByUsername("Nobody"));
    }

    @Test
    public void hashPasswordUsesTheEncoder() {
        when(passwordEncoder.encode("raw")).thenReturn("hashed");

        assertEquals("hashed", service.hashPassword("raw"));
    }

    @Test
    public void changePasswordStoresTheNewPasswordHashed() {
        when(userDao.findByUsername("John.Smith")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches(TestData.PASSWORD, TestData.PASSWORD)).thenReturn(true);
        when(passwordEncoder.encode("newPass123")).thenReturn("hashed");

        service.changePassword("John.Smith", TestData.PASSWORD, "newPass123");

        assertEquals("hashed", user.getPassword());
        verify(userDao).update(user);
    }

    @Test
    public void changePasswordRequiresTheOldPassword() {
        when(userDao.findByUsername("John.Smith")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong", TestData.PASSWORD)).thenReturn(false);

        AuthenticationException e = assertThrows(AuthenticationException.class,
                () -> service.changePassword("John.Smith", "wrong", "newPass123"));
        assertEquals("Old password is incorrect.", e.getMessage());
        verify(userDao, never()).update(user);
    }

    @Test
    public void changePasswordRejectsAMissingOldPassword() {
        when(userDao.findByUsername("John.Smith")).thenReturn(Optional.of(user));

        assertThrows(AuthenticationException.class,
                () -> service.changePassword("John.Smith", null, "newPass123"));
        verifyNoInteractions(passwordEncoder);
    }

    @Test
    public void changePasswordRejectsABlankPasswordBeforeLookingUpTheUser() {
        assertThrows(ValidationException.class,
                () -> service.changePassword("John.Smith", TestData.PASSWORD, " "));
        verifyNoInteractions(userDao, passwordEncoder);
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
