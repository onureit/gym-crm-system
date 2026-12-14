package kz.olzhas.web.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import kz.olzhas.model.Trainer;
import kz.olzhas.service.Registration;
import kz.olzhas.service.TrainerService;
import kz.olzhas.service.TrainingService;
import kz.olzhas.web.dto.ActiveStatusRequest;
import kz.olzhas.web.dto.RegistrationResponse;
import kz.olzhas.web.dto.TrainerProfileResponse;
import kz.olzhas.web.dto.TrainerRegistrationRequest;
import kz.olzhas.web.dto.TrainerTrainingResponse;
import kz.olzhas.web.dto.TrainerUpdateRequest;
import kz.olzhas.web.mapper.ResponseMapper;
import kz.olzhas.web.security.AllowInactiveUser;
import kz.olzhas.web.security.JwtService;
import kz.olzhas.web.security.PublicEndpoint;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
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
@RequestMapping("/api/v1/trainers")
@Tag(name = "Trainers", description = "Trainer profiles and their trainings")
@ApiResponsesDoc
public class TrainerController {
    private final TrainerService trainerService;
    private final TrainingService trainingService;
    private final ResponseMapper mapper;
    private final JwtService jwtService;

    public TrainerController(TrainerService trainerService, TrainingService trainingService,
            ResponseMapper mapper, JwtService jwtService) {
        this.trainerService = trainerService;
        this.trainingService = trainingService;
        this.mapper = mapper;
        this.jwtService = jwtService;
    }

    @PostMapping
    @PublicEndpoint
    @Operation(summary = "Register a trainer",
            description = "Creates an active trainer and returns the generated username, "
                    + "password and an access token.")
    @ApiResponse(responseCode = "201", description = "Trainer registered")
    @ApiResponse(responseCode = "409", description = "The person is already registered as a trainee")
    public ResponseEntity<RegistrationResponse> register(
            @Valid @RequestBody TrainerRegistrationRequest request) {
        Registration<Trainer> registration = trainerService.create(
                request.firstName(), request.lastName(), request.specializationId());
        String username = registration.profile().getUsername();
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{username}").buildAndExpand(username).toUri();

        return ResponseEntity.created(location).body(mapper.toRegistration(
                username, registration.password(), jwtService.generateToken(username)));
    }

    @GetMapping("/{username}")
    @Operation(summary = "Get a trainer profile")
    @ApiResponse(responseCode = "200", description = "Trainer profile with the assigned trainees")
    public TrainerProfileResponse getProfile(@PathVariable String username) {
        return mapper.toTrainerProfile(trainerService.getByUsername(username));
    }

    @PutMapping("/{username}")
    @Operation(summary = "Update a trainer profile",
            description = "The username and the specialization cannot be changed.")
    @ApiResponse(responseCode = "200", description = "Updated trainer profile")
    public TrainerProfileResponse updateProfile(@PathVariable String username,
            @Valid @RequestBody TrainerUpdateRequest request) {
        Trainer trainer = trainerService.update(
                username, request.firstName(), request.lastName(), request.isActive());

        return mapper.toTrainerProfile(trainer);
    }

    @PatchMapping("/{username}/status")
    @AllowInactiveUser
    @Operation(summary = "Activate or deactivate a trainer",
            description = "Not idempotent: requesting the state the trainer is already in returns 409.")
    @ApiResponse(responseCode = "200", description = "Status changed")
    @ApiResponse(responseCode = "409", description = "Trainer is already in the requested state")
    public ResponseEntity<Void> changeStatus(@PathVariable String username,
            @Valid @RequestBody ActiveStatusRequest request) {
        trainerService.changeActiveStatus(username, request.isActive());

        return ResponseEntity.ok().build();
    }

    @GetMapping("/{username}/trainings")
    @Operation(summary = "Get the trainer's trainings", description = "All filters are optional.")
    @ApiResponse(responseCode = "200", description = "Trainings ordered by date")
    public List<TrainerTrainingResponse> getTrainings(@PathVariable String username,
            @Parameter(description = "Period from, inclusive", example = "2026-01-01")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate periodFrom,
            @Parameter(description = "Period to, inclusive", example = "2026-12-31")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate periodTo,
            @Parameter(description = "Trainee first name or full name", example = "John Smith")
            @RequestParam(required = false) String traineeName) {
        return mapper.toTrainerTrainings(trainingService.getTrainerTrainings(
                username, periodFrom, periodTo, traineeName));
    }
}
