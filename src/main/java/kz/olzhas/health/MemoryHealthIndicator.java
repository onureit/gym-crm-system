package kz.olzhas.health;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.stereotype.Component;

import java.lang.management.ManagementFactory;
import java.lang.management.MemoryMXBean;
import java.lang.management.MemoryUsage;

/**
 * DOWN when the share of the heap in use goes above gym.health.memory-max-heap-usage, an early
 * warning before the application runs out of memory. Shown as "memory" under /actuator/health.
 */
@Component("memory")
public class MemoryHealthIndicator implements HealthIndicator {
    private static final Logger LOGGER = LoggerFactory.getLogger(MemoryHealthIndicator.class);
    private static final long MB = 1024 * 1024;

    private final MemoryMXBean memory;
    private final double maxHeapUsage;

    @Autowired
    public MemoryHealthIndicator(HealthProperties properties) {
        this(ManagementFactory.getMemoryMXBean(), properties);
    }

    MemoryHealthIndicator(MemoryMXBean memory, HealthProperties properties) {
        this.memory = memory;
        this.maxHeapUsage = properties.memoryMaxHeapUsage();
    }

    @Override
    public Health health() {
        MemoryUsage heap = memory.getHeapMemoryUsage();
        // getMax() is -1 when the JVM has no limit; the committed size is the best limit then.
        long limit = heap.getMax() > 0 ? heap.getMax() : heap.getCommitted();
        double usage = (double) heap.getUsed() / limit;

        boolean tooHigh = usage > maxHeapUsage;
        if (tooHigh) {
            LOGGER.warn("Health check: heap usage is {}%, limit is {}%",
                    Math.round(usage * 100), Math.round(maxHeapUsage * 100));
        }

        return (tooHigh ? Health.down() : Health.up())
                .withDetail("heapUsedMb", heap.getUsed() / MB)
                .withDetail("heapMaxMb", limit / MB)
                .withDetail("heapUsagePercent", Math.round(usage * 100))
                .withDetail("maxHeapUsagePercent", Math.round(maxHeapUsage * 100))
                .build();
    }
}
