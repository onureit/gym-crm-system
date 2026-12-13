package kz.olzhas.web.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import kz.olzhas.service.UserService;
import kz.olzhas.web.dto.PasswordChangeRequest;
import kz.olzhas.web.security.PublicEndpoint;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Authentication", description = "Login and password change for trainees and trainers")
@ApiResponsesDoc
public class AuthController {
    private final UserService userService;

    public AuthController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/login")
    @Operation(summary = "Log in",
            description = "Checks the username and password sent in the Basic Authorization header. "
                    + "Credentials are sent as a header, not query parameters, so they never appear in URLs or logs.")
    @ApiResponse(responseCode = "200", description = "Username and password match")
    public ResponseEntity<Void> login() {
        return ResponseEntity.ok().build();
    }

    @PutMapping("/password")
    @PublicEndpoint
    @Operation(summary = "Change password",
            description = "Authenticated by the old password in the body; works for trainees and trainers.")
    @ApiResponse(responseCode = "200", description = "Password changed")
    public ResponseEntity<Void> changePassword(@Valid @RequestBody PasswordChangeRequest request) {
        userService.changePassword(request.username(), request.oldPassword(), request.newPassword());

        return ResponseEntity.ok().build();
    }
}
