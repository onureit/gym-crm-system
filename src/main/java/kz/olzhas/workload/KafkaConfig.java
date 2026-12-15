package kz.olzhas.workload;

import com.fasterxml.jackson.databind.ObjectMapper;

import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.boot.autoconfigure.kafka.KafkaProperties;
import org.springframework.boot.ssl.SslBundles;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;
import org.springframework.kafka.support.serializer.JsonSerializer;

@Configuration
public class KafkaConfig {

    /**
     * Producer settings come from {@code spring.kafka.*} of the active profile; values are written as JSON with
     * the application's ObjectMapper, so dates are ISO strings.
     */
    @Bean
    public ProducerFactory<String, TrainerWorkloadMessage> workloadProducerFactory(KafkaProperties properties,
            SslBundles sslBundles, ObjectMapper objectMapper) {
        return new DefaultKafkaProducerFactory<>(properties.buildProducerProperties(sslBundles),
                new StringSerializer(), new JsonSerializer<>(objectMapper));
    }

    @Bean
    public KafkaTemplate<String, TrainerWorkloadMessage> workloadKafkaTemplate(
            ProducerFactory<String, TrainerWorkloadMessage> workloadProducerFactory) {
        return new KafkaTemplate<>(workloadProducerFactory);
    }

    /**
     * Created on startup by Spring's KafkaAdmin when it does not exist yet.
     */
    @Bean
    public NewTopic workloadTopic(WorkloadProperties properties) {
        return TopicBuilder.name(properties.topic())
                .partitions(properties.partitions())
                .replicas(properties.replicas())
                .build();
    }
}
