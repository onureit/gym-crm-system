package kz.olzhas.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "Username and password of a trainee or trainer")
public record LoginRequest(
        @Schema(example = "John.Smith", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank String username,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank String password) {
}
