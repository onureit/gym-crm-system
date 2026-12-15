package kz.olzhas.workload;

import kz.olzhas.web.filter.TransactionIdFilter;

import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.kafka.test.utils.KafkaTestUtils;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.junit4.SpringRunner;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * Publishes through an embedded Kafka broker with the application's producer configuration and reads the raw
 * record, as the trainer workload service would.
 */
@RunWith(SpringRunner.class)
@SpringBootTest
@ActiveProfiles("test")
@EmbeddedKafka(partitions = 1, topics = "trainer-workload", bootstrapServersProperty = "spring.kafka.bootstrap-servers")
public class WorkloadMessagingTest {
    @Autowired
    private WorkloadMessageProducer producer;
    @Autowired
    private EmbeddedKafkaBroker broker;

    @After
    public void tearDown() {
        MDC.clear();
    }

    @Test
    public void messageIsPublishedAsJsonKeyedByTrainerWithTypeAndTransactionId() {
        MDC.put(TransactionIdFilter.MDC_KEY, "tx-7");

        producer.send(new TrainerWorkloadMessage("Jane.Doe", "Jane", "Doe", true, LocalDate.of(2026, 12, 20), 60,
                ActionType.DELETE));

        try (Consumer<String, String> consumer = new DefaultKafkaConsumerFactory<>(
                KafkaTestUtils.consumerProps("verifier", "false", broker), new StringDeserializer(),
                new StringDeserializer()).createConsumer()) {
            broker.consumeFromAnEmbeddedTopic(consumer, "trainer-workload");
            ConsumerRecord<String, String> record = KafkaTestUtils.getSingleRecord(consumer, "trainer-workload");

            assertEquals("Jane.Doe", record.key());
            assertTrue(record.value(), record.value().contains("\"trainingDate\":\"2026-12-20\""));
            assertTrue(record.value(), record.value().contains("\"actionType\":\"DELETE\""));
            assertTrue(record.value(), record.value().contains("\"isActive\":true"));
            assertEquals("trainerWorkload", header(record, "__TypeId__"));
            assertEquals("tx-7", header(record, WorkloadMessageHeaders.TRANSACTION_ID));
        }
    }

    private static String header(ConsumerRecord<?, ?> record, String name) {
        return new String(record.headers().lastHeader(name).value(), StandardCharsets.UTF_8);
    }
}
