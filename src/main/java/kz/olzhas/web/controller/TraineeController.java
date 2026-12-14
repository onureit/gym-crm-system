package kz.olzhas.web.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import kz.olzhas.model.Trainee;
import kz.olzhas.service.Registration;
import kz.olzhas.service.TraineeService;
import kz.olzhas.service.TrainingService;
import kz.olzhas.web.dto.ActiveStatusRequest;
import kz.olzhas.web.dto.RegistrationResponse;
import kz.olzhas.web.dto.TraineeProfileResponse;
import kz.olzhas.web.dto.TraineeRegistrationRequest;
import kz.olzhas.web.dto.TraineeTrainingResponse;
import kz.olzhas.web.dto.TraineeUpdateRequest;
import kz.olzhas.web.dto.TrainerAssignmentRequest;
import kz.olzhas.web.dto.TrainerSummaryResponse;
import kz.olzhas.web.mapper.ResponseMapper;
import kz.olzhas.web.security.AllowInactiveUser;
import kz.olzhas.web.security.JwtService;
import kz.olzhas.web.security.PublicEndpoint;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1/trainees")
@Tag(name = "Trainees", description = "Trainee profiles, their trainers and trainings")
@ApiResponsesDoc
public class TraineeController {
    private final TraineeService traineeService;
    private final TrainingService trainingService;
    private final ResponseMapper mapper;
    private final JwtService jwtService;

    public TraineeController(TraineeService traineeService, TrainingService trainingService,
            ResponseMapper mapper, JwtService jwtService) {
        this.traineeService = traineeService;
        this.trainingService = trainingService;
        this.mapper = mapper;
        this.jwtService = jwtService;
    }

    @PostMapping
    @PublicEndpoint
    @Operation(summary = "Register a trainee",
            description = "Creates an active trainee and returns the generated username, "
                    + "password and an access token.")
    @ApiResponse(responseCode = "201", description = "Trainee registered")
    @ApiResponse(responseCode = "409", description = "The person is already registered as a trainer")
    public ResponseEntity<RegistrationResponse> register(
            @Valid @RequestBody TraineeRegistrationRequest request) {
        Registration<Trainee> registration = traineeService.create(request.firstName(),
                request.lastName(), request.dateOfBirth(), request.address());
        String username = registration.profile().getUsername();
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{username}").buildAndExpand(username).toUri();

        return ResponseEntity.created(location).body(mapper.toRegistration(
                username, registration.password(), jwtService.generateToken(username)));
    }

    @GetMapping("/{username}")
    @Operation(summary = "Get a trainee profile")
    @ApiResponse(responseCode = "200", description = "Trainee profile with the assigned trainers")
    public TraineeProfileResponse getProfile(@PathVariable String username) {
        return mapper.toTraineeProfile(traineeService.getByUsername(username));
    }

    @PutMapping("/{username}")
    @Operation(summary = "Update a trainee profile", description = "The username cannot be changed.")
    @ApiResponse(responseCode = "200", description = "Updated trainee profile")
    public TraineeProfileResponse updateProfile(@PathVariable String username,
            @Valid @RequestBody TraineeUpdateRequest request) {
        Trainee trainee = traineeService.update(username, request.firstName(), request.lastName(),
                request.dateOfBirth(), request.address(), request.isActive());

        return mapper.toTraineeProfile(trainee);
    }

    @DeleteMapping("/{username}")
    @Operation(summary = "Delete a trainee profile",
            description = "Hard delete; the trainee's trainings are deleted as well.")
    @ApiResponse(responseCode = "200", description = "Trainee deleted")
    public ResponseEntity<Void> delete(@PathVariable String username) {
        traineeService.delete(username);

        return ResponseEntity.ok().build();
    }

    @PatchMapping("/{username}/status")
    @AllowInactiveUser
    @Operation(summary = "Activate or deactivate a trainee",
            description = "Not idempotent: requesting the state the trainee is already in returns 409.")
    @ApiResponse(responseCode = "200", description = "Status changed")
    @ApiResponse(responseCode = "409", description = "Trainee is already in the requested state")
    public ResponseEntity<Void> changeStatus(@PathVariable String username,
            @Valid @RequestBody ActiveStatusRequest request) {
        traineeService.changeActiveStatus(username, request.isActive());

        return ResponseEntity.ok().build();
    }

    @GetMapping("/{username}/unassigned-trainers")
    @Operation(summary = "Get active trainers not assigned to the trainee")
    @ApiResponse(responseCode = "200", description = "Active trainers the trainee does not have yet")
    public List<TrainerSummaryResponse> getUnassignedTrainers(@PathVariable String username) {
        return mapper.toTrainerSummaries(traineeService.getUnassignedActiveTrainers(username));
    }

    @PutMapping("/{username}/trainers")
    @Operation(summary = "Replace the trainee's trainers list",
            description = "The given list becomes the complete list of the trainee's trainers.")
    @ApiResponse(responseCode = "200", description = "The trainee's new trainers list")
    @ApiResponse(responseCode = "409", description = "A trainer in the list is inactive")
    public List<TrainerSummaryResponse> updateTrainers(@PathVariable String username,
            @Valid @RequestBody TrainerAssignmentRequest request) {
        return mapper.toTrainerSummaries(
                traineeService.updateTrainers(username, request.trainerUsernames()));
    }

    @GetMapping("/{username}/trainings")
    @Operation(summary = "Get the trainee's trainings", description = "All filters are optional.")
    @ApiResponse(responseCode = "200", description = "Trainings ordered by date")
    public List<TraineeTrainingResponse> getTrainings(@PathVariable String username,
            @Parameter(description = "Period from, inclusive", example = "2026-01-01")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate periodFrom,
            @Parameter(description = "Period to, inclusive", example = "2026-12-31")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate periodTo,
            @Parameter(description = "Trainer first name or full name", example = "Jane Doe")
            @RequestParam(required = false) String trainerName,
            @Parameter(description = "Training type name", example = "YOGA")
            @RequestParam(required = false) String trainingType) {
        return mapper.toTraineeTrainings(trainingService.getTraineeTrainings(
                username, periodFrom, periodTo, trainerName, trainingType));
    }
}
