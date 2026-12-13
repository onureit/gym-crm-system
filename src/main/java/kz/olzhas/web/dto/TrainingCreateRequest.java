package kz.olzhas.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

@Schema(description = "New training; its type is the trainer's specialization")
public record TrainingCreateRequest(
        @Schema(example = "John.Smith", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank String traineeUsername,
        @Schema(example = "Jane.Doe", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank String trainerUsername,
        @Schema(example = "Morning yoga", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank @Size(max = 255) String trainingName,
        @Schema(example = "2026-12-20", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull LocalDate trainingDate,
        @Schema(description = "Duration in minutes", example = "60",
                requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull @Positive Integer trainingDuration) {
}
