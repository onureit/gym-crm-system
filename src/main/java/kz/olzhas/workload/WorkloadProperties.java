package kz.olzhas.workload;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "gym.workload")
public record WorkloadProperties(String serviceId, Duration connectTimeout, Duration readTimeout) {
}
