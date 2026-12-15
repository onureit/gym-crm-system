package kz.olzhas.component;

import io.cucumber.spring.CucumberContextConfiguration;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.test.context.ActiveProfiles;

/**
 * Gym CRM runs as a whole (HTTP server, security, JPA on an in-memory database, Kafka producer). Only its
 * surroundings are replaced: an embedded Kafka broker stands in for the cluster the trainer workload service reads,
 * so the scenarios can check every workload event Gym CRM publishes.
 */
@CucumberContextConfiguration
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Import(ComponentTestConfiguration.class)
@EmbeddedKafka(partitions = 1, topics = WorkloadEventRecorder.TOPIC,
        bootstrapServersProperty = "spring.kafka.bootstrap-servers")
public class CucumberSpringConfiguration {
}
