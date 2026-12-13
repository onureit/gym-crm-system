package kz.olzhas.health;

import kz.olzhas.TestTypes;
import kz.olzhas.service.TrainingTypeService;

import org.junit.Test;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.Status;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.core.JdbcTemplate;

import java.lang.management.MemoryMXBean;
import java.lang.management.MemoryUsage;
import java.time.Duration;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class HealthIndicatorsTest {
    private static final long MB = 1024 * 1024;
    private static final HealthProperties PROPERTIES = new HealthProperties(Duration.ofMillis(500), 0.90);

    @Test
    public void trainingTypesAreUpWhenTheListIsFilled() {
        TrainingTypeService service = mock(TrainingTypeService.class);
        when(service.getAll()).thenReturn(List.of(TestTypes.YOGA, TestTypes.LIFTING));

        Health health = new TrainingTypesHealthIndicator(service).health();

        assertEquals(Status.UP, health.getStatus());
        assertEquals(2, health.getDetails().get("count"));
        assertEquals(List.of("YOGA", "LIFTING"), health.getDetails().get("types"));
    }

    @Test
    public void trainingTypesAreDownWhenTheListIsEmpty() {
        TrainingTypeService service = mock(TrainingTypeService.class);
        when(service.getAll()).thenReturn(List.of());

        assertEquals(Status.DOWN, new TrainingTypesHealthIndicator(service).health().getStatus());
    }

    @Test
    public void databaseIsUpWhenItAnswersInTime() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.queryForObject("SELECT 1", Integer.class)).thenReturn(1);

        Health health = new DatabaseResponseTimeHealthIndicator(jdbc, PROPERTIES).health();

        assertEquals(Status.UP, health.getStatus());
        assertEquals(500L, health.getDetails().get("maxResponseTimeMs"));
    }

    @Test
    public void databaseIsDownWhenItIsTooSlow() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.queryForObject("SELECT 1", Integer.class)).thenAnswer(call -> {
            Thread.sleep(5);
            return 1;
        });
        HealthProperties strict = new HealthProperties(Duration.ZERO, 0.90);

        assertEquals(Status.DOWN, new DatabaseResponseTimeHealthIndicator(jdbc, strict).health().getStatus());
    }

    @Test
    public void databaseIsDownWhenTheQueryFails() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.queryForObject("SELECT 1", Integer.class))
                .thenThrow(new DataAccessResourceFailureException("connection refused"));

        Health health = new DatabaseResponseTimeHealthIndicator(jdbc, PROPERTIES).health();

        assertEquals(Status.DOWN, health.getStatus());
        assertEquals("DataAccessResourceFailureException", health.getDetails().get("error"));
    }

    @Test
    public void memoryIsUpBelowTheLimit() {
        Health health = new MemoryHealthIndicator(heap(400 * MB, 1000 * MB, 1000 * MB), PROPERTIES).health();

        assertEquals(Status.UP, health.getStatus());
        assertEquals(40L, health.getDetails().get("heapUsagePercent"));
    }

    @Test
    public void memoryIsDownAboveTheLimit() {
        Health health = new MemoryHealthIndicator(heap(950 * MB, 1000 * MB, 1000 * MB), PROPERTIES).health();

        assertEquals(Status.DOWN, health.getStatus());
    }

    @Test
    public void memoryUsesTheCommittedSizeWhenTheHeapHasNoLimit() {
        Health health = new MemoryHealthIndicator(heap(100 * MB, 200 * MB, -1), PROPERTIES).health();

        assertEquals(50L, health.getDetails().get("heapUsagePercent"));
        assertEquals(200L, health.getDetails().get("heapMaxMb"));
    }

    @Test
    public void memoryIndicatorReadsTheRealJvm() {
        assertEquals(Status.UP, new MemoryHealthIndicator(new HealthProperties(Duration.ZERO, 1.0)).health().getStatus());
    }

    private static MemoryMXBean heap(long used, long committed, long max) {
        MemoryMXBean memory = mock(MemoryMXBean.class);
        when(memory.getHeapMemoryUsage()).thenReturn(new MemoryUsage(0, used, committed, max));

        return memory;
    }
}
