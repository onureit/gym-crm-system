package kz.olzhas.web.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import kz.olzhas.exceptions.ForbiddenException;
import kz.olzhas.service.AuthenticationService;
import kz.olzhas.service.UserService;
import kz.olzhas.web.dto.LoginRequest;
import kz.olzhas.web.dto.PasswordChangeRequest;
import kz.olzhas.web.dto.TokenResponse;
import kz.olzhas.web.security.AuthenticationInterceptor;
import kz.olzhas.web.security.JwtService;
import kz.olzhas.web.security.PublicEndpoint;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Authentication", description = "Login, logout and password change for trainees and trainers")
@ApiResponsesDoc
public class AuthController {
    private final AuthenticationService authenticationService;
    private final UserService userService;
    private final JwtService jwtService;

    public AuthController(AuthenticationService authenticationService, UserService userService,
            JwtService jwtService) {
        this.authenticationService = authenticationService;
        this.userService = userService;
        this.jwtService = jwtService;
    }

    @PostMapping("/login")
    @PublicEndpoint
    @Operation(summary = "Log in",
            description = "Checks the username and password and returns a JWT. After 3 failed attempts "
                    + "the user is blocked for 5 minutes. Log out with POST /api/v1/auth/logout.")
    @ApiResponse(responseCode = "200", description = "Logged in")
    @ApiResponse(responseCode = "429", description = "User is blocked after too many failed logins")
    public TokenResponse login(@Valid @RequestBody LoginRequest request) {
        String token = authenticationService.login(request.username(), request.password());

        return new TokenResponse(token, "Bearer", jwtService.getExpiration().toSeconds());
    }

    @PutMapping("/password")
    @Operation(summary = "Change password", description = "Users can change only their own password.")
    @ApiResponse(responseCode = "200", description = "Password changed")
    public ResponseEntity<Void> changePassword(
            @Parameter(hidden = true)
            @RequestAttribute(AuthenticationInterceptor.AUTHENTICATED_USERNAME) String caller,
            @Valid @RequestBody PasswordChangeRequest request) {
        if (!caller.equals(request.username())) {
            throw new ForbiddenException("Users can change only their own password.");
        }
        userService.changePassword(request.username(), request.oldPassword(), request.newPassword());

        return ResponseEntity.ok().build();
    }
}
