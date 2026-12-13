package kz.olzhas.metrics;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;

import org.junit.Before;
import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class GymMetricsTest {
    private MeterRegistry registry;
    private GymMetrics metrics;

    @Before
    public void setUp() {
        registry = new SimpleMeterRegistry();
        metrics = new GymMetrics(registry);
    }

    @Test
    public void fixedCountersStartAtZero() {
        assertEquals(0, count("gym.registrations", "role", "trainee"), 0);
        assertEquals(0, count("gym.registrations", "role", "trainer"), 0);
        assertEquals(0, count("gym.authentication.attempts", "result", "failure"), 0);
        assertEquals(0, count("gym.user.status.changes", "status", "activated"), 0);
    }

    @Test
    public void registrationsAreCountedPerRole() {
        metrics.userRegistered(GymMetrics.Role.TRAINEE);
        metrics.userRegistered(GymMetrics.Role.TRAINEE);
        metrics.userRegistered(GymMetrics.Role.TRAINER);

        assertEquals(2, count("gym.registrations", "role", "trainee"), 0);
        assertEquals(1, count("gym.registrations", "role", "trainer"), 0);
    }

    @Test
    public void trainingsAreCountedPerType() {
        metrics.trainingCreated("YOGA");
        metrics.trainingCreated("YOGA");
        metrics.trainingCreated("LIFTING");

        assertEquals(2, count("gym.trainings.added", "training_type", "YOGA"), 0);
        assertEquals(1, count("gym.trainings.added", "training_type", "LIFTING"), 0);
    }

    @Test
    public void authenticationAttemptsAreCountedPerResult() {
        metrics.authenticationAttempt(true);
        metrics.authenticationAttempt(false);
        metrics.authenticationAttempt(false);

        assertEquals(1, count("gym.authentication.attempts", "result", "success"), 0);
        assertEquals(2, count("gym.authentication.attempts", "result", "failure"), 0);
    }

    @Test
    public void statusChangesAreCountedPerDirection() {
        metrics.userStatusChanged(false);
        metrics.userStatusChanged(true);
        metrics.userStatusChanged(false);

        assertEquals(1, count("gym.user.status.changes", "status", "activated"), 0);
        assertEquals(2, count("gym.user.status.changes", "status", "deactivated"), 0);
    }

    private double count(String name, String tagKey, String tagValue) {
        return registry.get(name).tag(tagKey, tagValue).counter().count();
    }
}
