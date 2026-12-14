package kz.olzhas.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Access token issued at login")
public record TokenResponse(
        @Schema(description = "JWT to send as 'Authorization: Bearer <token>'") String token,
        @Schema(example = "Bearer") String tokenType,
        @Schema(example = "3600", description = "Seconds until the token expires") long expiresIn) {
}
