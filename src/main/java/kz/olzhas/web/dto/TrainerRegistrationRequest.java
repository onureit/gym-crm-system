package kz.olzhas.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(description = "Trainer registration data")
public record TrainerRegistrationRequest(
        @Schema(example = "Jane", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank @Size(max = 255) String firstName,
        @Schema(example = "Doe", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank @Size(max = 255) String lastName,
        @Schema(description = "Training type id, see GET /api/v1/training-types", example = "1",
                requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull Long specializationId) {
}
