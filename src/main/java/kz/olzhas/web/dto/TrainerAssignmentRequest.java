package kz.olzhas.web.dto;

import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.List;

@Schema(description = "The complete new list of the trainee's trainers")
public record TrainerAssignmentRequest(
        @ArraySchema(schema = @Schema(example = "Jane.Doe"), arraySchema = @Schema(
                requiredMode = Schema.RequiredMode.REQUIRED))
        @NotNull List<@NotBlank String> trainerUsernames) {
}
