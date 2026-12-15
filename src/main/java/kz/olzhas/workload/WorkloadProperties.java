package kz.olzhas.workload;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param topic      Kafka topic the trainer workload service consumes
 * @param partitions partitions of the topic; the upper limit of consumers working in parallel
 * @param replicas   replication factor of the topic
 */
@ConfigurationProperties(prefix = "gym.workload")
public record WorkloadProperties(String topic, int partitions, short replicas) {
}
