package kz.olzhas.web.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(description = "Full replacement of a trainer profile; the username comes from the path")
public record TrainerUpdateRequest(
        @Schema(example = "Jane", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank @Size(max = 255) String firstName,
        @Schema(example = "Doe", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank @Size(max = 255) String lastName,
        @Schema(description = "Read-only: the specialization cannot be changed and this value is ignored",
                accessMode = Schema.AccessMode.READ_ONLY, example = "1")
        Long specializationId,
        @Schema(example = "true", requiredMode = Schema.RequiredMode.REQUIRED)
        @JsonProperty("isActive") @NotNull Boolean isActive) {
}
