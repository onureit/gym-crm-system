package kz.olzhas.web.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import kz.olzhas.exceptions.ForbiddenException;
import kz.olzhas.model.User;
import kz.olzhas.service.AuthenticationService;
import kz.olzhas.service.UserService;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;

import java.util.Map;

/**
 * Authenticates every API call except the ones marked {@link PublicEndpoint}: checks the
 * username and password from the Basic "Authorization" header, rejects deactivated users and
 * makes sure a user only touches their own {username} resources.
 */
@Component
public class AuthenticationInterceptor implements HandlerInterceptor {
    public static final String AUTHENTICATED_USERNAME = "authenticatedUsername";
    private static final Logger LOGGER = LoggerFactory.getLogger(AuthenticationInterceptor.class);

    private final AuthenticationService authenticationService;
    private final UserService userService;

    public AuthenticationInterceptor(AuthenticationService authenticationService,
            UserService userService) {
        this.authenticationService = authenticationService;
        this.userService = userService;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response,
            Object handler) {
        if (!(handler instanceof HandlerMethod method)
                || method.hasMethodAnnotation(PublicEndpoint.class)) {
            return true;
        }
        BasicCredentials credentials =
                BasicCredentials.parse(request.getHeader(HttpHeaders.AUTHORIZATION));
        User user = authenticationService.authenticate(credentials.username(), credentials.password());
        if (!method.hasMethodAnnotation(AllowInactiveUser.class)) {
            userService.ensureActive(user);
        }
        ensureOwnResource(request, user.getUsername());
        request.setAttribute(AUTHENTICATED_USERNAME, user.getUsername());

        return true;
    }

    private static void ensureOwnResource(HttpServletRequest request, String caller) {
        @SuppressWarnings("unchecked")
        Map<String, String> pathVariables = (Map<String, String>)
                request.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE);
        String target = pathVariables == null ? null : pathVariables.get("username");
        if (target != null && !target.equals(caller)) {
            LOGGER.warn("User {} tried to access resources of {}", caller, target);
            throw new ForbiddenException("Access to another user's data is not allowed.");
        }
    }
}
