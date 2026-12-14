package kz.olzhas.web.security;

import kz.olzhas.TestData;
import kz.olzhas.exceptions.AuthenticationException;
import kz.olzhas.exceptions.ForbiddenException;
import kz.olzhas.model.User;
import kz.olzhas.service.UserService;
import kz.olzhas.web.controller.TraineeController;
import kz.olzhas.web.controller.TrainingTypeController;
import kz.olzhas.web.dto.ActiveStatusRequest;
import kz.olzhas.web.dto.TraineeRegistrationRequest;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerMapping;

import java.util.List;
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
    @Mock private UserService userService;
    private AuthenticationInterceptor interceptor;
    private MockHttpServletRequest request;
    private User user;

    @Before
    public void setUp() {
        interceptor = new AuthenticationInterceptor(userService);
        request = new MockHttpServletRequest();
        user = TestData.trainee("John", "Smith").getUser();
    }

    @After
    public void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    public void publicEndpointsSkipTheChecks() throws Exception {
        assertTrue(handle(handler(TraineeController.class, "register", TraineeRegistrationRequest.class)));
        verifyNoInteractions(userService);
    }

    @Test
    public void nonControllerHandlersAreIgnored() {
        assertTrue(interceptor.preHandle(request, new MockHttpServletResponse(), new Object()));
        verifyNoInteractions(userService);
    }

    @Test
    public void authenticatedUserIsRemembered() throws Exception {
        authenticateAs("John.Smith");

        assertTrue(handle(handler(TrainingTypeController.class, "getAll")));
        assertEquals("John.Smith", request.getAttribute(AuthenticationInterceptor.AUTHENTICATED_USERNAME));
        verify(userService).ensureActive(user);
    }

    @Test
    public void missingAuthenticationIsRejected() {
        assertThrows(AuthenticationException.class,
                () -> handle(handler(TrainingTypeController.class, "getAll")));
    }

    @Test
    public void anonymousAuthenticationIsRejected() {
        SecurityContextHolder.getContext().setAuthentication(new AnonymousAuthenticationToken(
                "key", "anonymousUser", AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS")));

        assertThrows(AuthenticationException.class,
                () -> handle(handler(TrainingTypeController.class, "getAll")));
        verifyNoInteractions(userService);
    }

    @Test
    public void deactivatedUsersAreRejected() throws Exception {
        authenticateAs("John.Smith");
        doThrow(new ForbiddenException("User John.Smith is deactivated.")).when(userService).ensureActive(user);

        assertThrows(ForbiddenException.class, () -> handle(handler(TrainingTypeController.class, "getAll")));
        assertNull(request.getAttribute(AuthenticationInterceptor.AUTHENTICATED_USERNAME));
    }

    @Test
    public void deactivatedUsersMayStillChangeTheirStatus() throws Exception {
        authenticateAs("John.Smith");
        pathUsername("John.Smith");

        assertTrue(handle(handler(TraineeController.class, "changeStatus", String.class, ActiveStatusRequest.class)));
        verify(userService, never()).ensureActive(user);
    }

    @Test
    public void accessToAnotherUsersResourceIsForbidden() throws Exception {
        authenticateAs("John.Smith");
        pathUsername("Jane.Doe");

        assertThrows(ForbiddenException.class,
                () -> handle(handler(TraineeController.class, "getProfile", String.class)));
    }

    @Test
    public void accessToOwnResourceIsAllowed() throws Exception {
        authenticateAs("John.Smith");
        pathUsername("John.Smith");

        assertTrue(handle(handler(TraineeController.class, "getProfile", String.class)));
    }

    private void authenticateAs(String username) {
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(username, "token", List.of()));
        when(userService.getByUsername(username)).thenReturn(user);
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
