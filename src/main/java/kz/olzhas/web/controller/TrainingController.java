package kz.olzhas.web.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import kz.olzhas.exceptions.ForbiddenException;
import kz.olzhas.service.TrainingService;
import kz.olzhas.web.dto.TrainingCreateRequest;
import kz.olzhas.web.security.AuthenticationInterceptor;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Trainings can only be added through the API: there is no update or delete endpoint. */
@RestController
@RequestMapping("/api/v1/trainings")
@Tag(name = "Trainings", description = "Adding trainings")
@ApiResponsesDoc
public class TrainingController {
    private final TrainingService trainingService;

    public TrainingController(TrainingService trainingService) {
        this.trainingService = trainingService;
    }

    @PostMapping
    @Operation(summary = "Add a training",
            description = "The caller must be the training's trainee or trainer. "
                    + "The training type is the trainer's specialization.")
    @ApiResponse(responseCode = "200", description = "Training added")
    @ApiResponse(responseCode = "409", description = "The trainee or the trainer is inactive")
    public ResponseEntity<Void> create(
            @Parameter(hidden = true)
            @RequestAttribute(AuthenticationInterceptor.AUTHENTICATED_USERNAME) String caller,
            @Valid @RequestBody TrainingCreateRequest request) {
        if (!caller.equals(request.traineeUsername()) && !caller.equals(request.trainerUsername())) {
            throw new ForbiddenException("Only the training's trainee or trainer can add it.");
        }
        trainingService.create(request.traineeUsername(), request.trainerUsername(),
                request.trainingName(), request.trainingDate(), request.trainingDuration());

        return ResponseEntity.ok().build();
    }
}
