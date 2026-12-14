package kz.olzhas.health;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "gym.health")
public record HealthProperties(Duration databaseMaxResponseTime, double memoryMaxHeapUsage) {
}
