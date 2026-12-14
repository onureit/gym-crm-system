package kz.olzhas.health;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * Thresholds of the custom health indicators, set under "gym.health" in application.yml.
 *
 * @param databaseMaxResponseTime slowest acceptable answer to a trivial database query
 * @param memoryMaxHeapUsage      highest acceptable share of the heap in use, from 0 to 1
 */
@ConfigurationProperties(prefix = "gym.health")
public record HealthProperties(Duration databaseMaxResponseTime, double memoryMaxHeapUsage) {
}
