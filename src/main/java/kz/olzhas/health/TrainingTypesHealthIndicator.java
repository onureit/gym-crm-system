package kz.olzhas.health;

import kz.olzhas.model.TrainingType;
import kz.olzhas.service.TrainingTypeService;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * The constant training types list is reference data the application cannot work without:
 * trainers need it for their specialization and trainings for their type. DOWN when it is empty.
 * Shown as "trainingTypes" under /actuator/health.
 */
@Component("trainingTypes")
public class TrainingTypesHealthIndicator implements HealthIndicator {
    private static final Logger LOGGER = LoggerFactory.getLogger(TrainingTypesHealthIndicator.class);

    private final TrainingTypeService trainingTypeService;

    public TrainingTypesHealthIndicator(TrainingTypeService trainingTypeService) {
        this.trainingTypeService = trainingTypeService;
    }

    @Override
    public Health health() {
        List<String> names = trainingTypeService.getAll().stream().map(TrainingType::getName).toList();
        if (names.isEmpty()) {
            LOGGER.warn("Health check: the training types table is empty");

            return Health.down().withDetail("reason", "No training types are configured").build();
        }

        return Health.up().withDetail("count", names.size()).withDetail("types", names).build();
    }
}
