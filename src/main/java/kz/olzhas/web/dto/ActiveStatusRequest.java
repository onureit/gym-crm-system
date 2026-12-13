package kz.olzhas.web.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

@Schema(description = "Requested activation state")
public record ActiveStatusRequest(
        @Schema(example = "false", requiredMode = Schema.RequiredMode.REQUIRED)
        @JsonProperty("isActive") @NotNull Boolean isActive) {
}
