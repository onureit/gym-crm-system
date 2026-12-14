package kz.olzhas.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Password change of any user")
public record PasswordChangeRequest(
        @Schema(example = "John.Smith", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank String username,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank String oldPassword,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank @Size(min = 6, max = 255) String newPassword) {
}
