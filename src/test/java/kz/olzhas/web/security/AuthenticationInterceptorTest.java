package kz.olzhas.web.security;

import kz.olzhas.TestData;
import kz.olzhas.exceptions.AuthenticationException;
import kz.olzhas.exceptions.ForbiddenException;
import kz.olzhas.model.User;
import kz.olzhas.service.AuthenticationService;
import kz.olzhas.service.UserService;
import kz.olzhas.web.controller.AuthController;
import kz.olzhas.web.controller.TraineeController;
import kz.olzhas.web.dto.ActiveStatusRequest;
import kz.olzhas.web.dto.TraineeRegistrationRequest;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerMapping;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@RunWith(MockitoJUnitRunner.StrictStubs.class)
public class AuthenticationInterceptorTest {
    @Mock private AuthenticationService authenticationService;
    @Mock private UserService userService;
    private AuthenticationInterceptor interceptor;
    private MockHttpServletRequest request;
    private User user;

    @Before
    public void setUp() {
        interceptor = new AuthenticationInterceptor(authenticationService, userService);
        request = new MockHttpServletRequest();
        user = TestData.trainee("John", "Smith").getUser();
    }

    @Test
    public void publicEndpointsSkipAuthentication() throws Exception {
        assertTrue(handle(handler(TraineeController.class, "register", TraineeRegistrationRequest.class)));
        verifyNoInteractions(authenticationService, userService);
    }

    @Test
    public void nonControllerHandlersAreIgnored() {
        assertTrue(interceptor.preHandle(request, new MockHttpServletResponse(), new Object()));
        verifyNoInteractions(authenticationService);
    }

    @Test
    public void validCredentialsAreAcceptedAndRemembered() throws Exception {
        loginAs("John.Smith", TestData.PASSWORD);

        assertTrue(handle(handler(AuthController.class, "login")));
        assertEquals("John.Smith", request.getAttribute(AuthenticationInterceptor.AUTHENTICATED_USERNAME));
        verify(userService).ensureActive(user);
    }

    @Test
    public void missingCredentialsAreRejected() {
        assertThrows(AuthenticationException.class, () -> handle(handler(AuthController.class, "login")));
        verifyNoInteractions(authenticationService);
    }

    @Test
    public void deactivatedUsersAreRejected() throws Exception {
        loginAs("John.Smith", TestData.PASSWORD);
        doThrow(new ForbiddenException("User John.Smith is deactivated.")).when(userService).ensureActive(user);

        assertThrows(ForbiddenException.class, () -> handle(handler(AuthController.class, "login")));
        assertNull(request.getAttribute(AuthenticationInterceptor.AUTHENTICATED_USERNAME));
    }

    @Test
    public void deactivatedUsersMayStillChangeTheirStatus() throws Exception {
        loginAs("John.Smith", TestData.PASSWORD);
        pathUsername("John.Smith");

        assertTrue(handle(handler(TraineeController.class, "changeStatus", String.class, ActiveStatusRequest.class)));
        verify(userService, never()).ensureActive(user);
    }

    @Test
    public void accessToAnotherUsersResourceIsForbidden() throws Exception {
        loginAs("John.Smith", TestData.PASSWORD);
        pathUsername("Jane.Doe");

        assertThrows(ForbiddenException.class,
                () -> handle(handler(TraineeController.class, "getProfile", String.class)));
    }

    @Test
    public void accessToOwnResourceIsAllowed() throws Exception {
        loginAs("John.Smith", TestData.PASSWORD);
        pathUsername("John.Smith");

        assertTrue(handle(handler(TraineeController.class, "getProfile", String.class)));
    }

    private void loginAs(String username, String password) {
        String token = Base64.getEncoder().encodeToString(
                (username + ":" + password).getBytes(StandardCharsets.UTF_8));
        request.addHeader("Authorization", "Basic " + token);
        when(authenticationService.authenticate(username, password)).thenReturn(user);
    }

    private void pathUsername(String username) {
        request.setAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE, Map.of("username", username));
    }

    private boolean handle(HandlerMethod handler) {
        return interceptor.preHandle(request, new MockHttpServletResponse(), handler);
    }

    private static HandlerMethod handler(Class<?> controller, String method, Class<?>... parameterTypes)
            throws NoSuchMethodException {
        return new HandlerMethod(mock(controller), controller.getMethod(method, parameterTypes));
    }
}
