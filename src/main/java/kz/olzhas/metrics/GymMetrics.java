package kz.olzhas.metrics;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;

import org.springframework.stereotype.Component;

@Component
public class GymMetrics {
    public enum Role { TRAINEE, TRAINER }

    private static final String REGISTRATIONS = "gym.registrations";
    private static final String TRAININGS_ADDED = "gym.trainings.added";
    private static final String AUTHENTICATION_ATTEMPTS = "gym.authentication.attempts";
    private static final String STATUS_CHANGES = "gym.user.status.changes";

    private final MeterRegistry registry;
    private final Counter traineeRegistrations;
    private final Counter trainerRegistrations;
    private final Counter successfulLogins;
    private final Counter failedLogins;
    private final Counter activations;
    private final Counter deactivations;

    public GymMetrics(MeterRegistry registry) {
        this.registry = registry;
        this.traineeRegistrations = counter(REGISTRATIONS, "Registered users", "role", "trainee");
        this.trainerRegistrations = counter(REGISTRATIONS, "Registered users", "role", "trainer");
        this.successfulLogins = counter(AUTHENTICATION_ATTEMPTS, "Credential checks", "result", "success");
        this.failedLogins = counter(AUTHENTICATION_ATTEMPTS, "Credential checks", "result", "failure");
        this.activations = counter(STATUS_CHANGES, "Activation changes", "status", "activated");
        this.deactivations = counter(STATUS_CHANGES, "Activation changes", "status", "deactivated");
    }

    public void userRegistered(Role role) {
        (role == Role.TRAINEE ? traineeRegistrations : trainerRegistrations).increment();
    }

    public void trainingCreated(String trainingType) {
        counter(TRAININGS_ADDED, "Trainings added", "training_type", trainingType).increment();
    }

    public void authenticationAttempt(boolean success) {
        (success ? successfulLogins : failedLogins).increment();
    }

    public void userStatusChanged(boolean active) {
        (active ? activations : deactivations).increment();
    }

    private Counter counter(String name, String description, String tagKey, String tagValue) {
        return Counter.builder(name).description(description).tag(tagKey, tagValue).register(registry);
    }
}
