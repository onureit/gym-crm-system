package kz.olzhas.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

@Schema(description = "Trainee registration data")
public record TraineeRegistrationRequest(
        @Schema(example = "John", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank @Size(max = 255) String firstName,
        @Schema(example = "Smith", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank @Size(max = 255) String lastName,
        @Schema(example = "1995-04-15")
        @PastOrPresent LocalDate dateOfBirth,
        @Schema(example = "10 Main Street")
        @Size(max = 255) String address) {
}
