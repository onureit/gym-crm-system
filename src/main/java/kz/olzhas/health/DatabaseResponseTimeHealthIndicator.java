package kz.olzhas.health;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * Spring's own "db" indicator only says whether the database answers; this one also says whether it
 * answers fast enough. DOWN when a trivial query is slower than gym.health.database-max-response-time
 * or fails. Shown as "databaseResponseTime" under /actuator/health.
 */
@Component("databaseResponseTime")
public class DatabaseResponseTimeHealthIndicator implements HealthIndicator {
    private static final Logger LOGGER = LoggerFactory.getLogger(DatabaseResponseTimeHealthIndicator.class);

    private final JdbcTemplate jdbcTemplate;
    private final Duration maxResponseTime;

    public DatabaseResponseTimeHealthIndicator(JdbcTemplate jdbcTemplate, HealthProperties properties) {
        this.jdbcTemplate = jdbcTemplate;
        this.maxResponseTime = properties.databaseMaxResponseTime();
    }

    @Override
    public Health health() {
        long start = System.nanoTime();
        try {
            jdbcTemplate.queryForObject("SELECT 1", Integer.class);
        } catch (RuntimeException e) {
            LOGGER.error("Health check: the database query failed", e);

            return Health.down().withDetail("error", e.getClass().getSimpleName()).build();
        }
        long elapsedMs = Duration.ofNanos(System.nanoTime() - start).toMillis();

        boolean tooSlow = elapsedMs > maxResponseTime.toMillis();
        if (tooSlow) {
            LOGGER.warn("Health check: the database answered in {} ms, limit is {} ms",
                    elapsedMs, maxResponseTime.toMillis());
        }

        return (tooSlow ? Health.down() : Health.up())
                .withDetail("responseTimeMs", elapsedMs)
                .withDetail("maxResponseTimeMs", maxResponseTime.toMillis())
                .build();
    }
}
