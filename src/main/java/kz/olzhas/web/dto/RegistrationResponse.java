package kz.olzhas.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Generated credentials of a newly registered user")
public record RegistrationResponse(
        @Schema(example = "John.Smith") String username,
        @Schema(example = "aB3dE6gH9k") String password) {
}
