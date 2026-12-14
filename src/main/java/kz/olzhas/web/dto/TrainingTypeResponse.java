package kz.olzhas.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Training type reference")
public record TrainingTypeResponse(
        @Schema(example = "1") Long id,
        @Schema(example = "YOGA") String trainingType) {
}
