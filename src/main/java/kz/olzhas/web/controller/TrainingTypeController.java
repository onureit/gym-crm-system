package kz.olzhas.web.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

import kz.olzhas.service.TrainingTypeService;
import kz.olzhas.web.dto.TrainingTypeResponse;
import kz.olzhas.web.mapper.ResponseMapper;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/training-types")
@Tag(name = "Training types", description = "Constant list of training types")
@ApiResponsesDoc
public class TrainingTypeController {
    private final TrainingTypeService trainingTypeService;
    private final ResponseMapper mapper;

    public TrainingTypeController(TrainingTypeService trainingTypeService, ResponseMapper mapper) {
        this.trainingTypeService = trainingTypeService;
        this.mapper = mapper;
    }

    @GetMapping
    @Operation(summary = "Get all training types")
    @ApiResponse(responseCode = "200", description = "Training types with their ids")
    public List<TrainingTypeResponse> getAll() {
        return mapper.toTrainingTypes(trainingTypeService.getAll());
    }
}
