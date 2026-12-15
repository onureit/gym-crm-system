package kz.olzhas.component;

import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.utils.KafkaTestUtils;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * Plays the part of the trainer workload service: reads every record Gym CRM publishes to the workload topic.
 * Records are keyed by trainer username, and every scenario registers its own trainers, so a scenario only ever sees
 * its own events.
 */
public class WorkloadEventRecorder implements DisposableBean {
    public static final String TOPIC = "trainer-workload";
    private static final Duration WAIT = Duration.ofSeconds(10);
    private static final Duration QUIET_PERIOD = Duration.ofSeconds(2);
    private static final Duration POLL = Duration.ofMillis(100);

    private final Consumer<String, String> consumer;
    private final List<ConsumerRecord<String, String>> received = new ArrayList<>();

    WorkloadEventRecorder(EmbeddedKafkaBroker broker) {
        consumer = new DefaultKafkaConsumerFactory<>(KafkaTestUtils.consumerProps("component-tests", "false", broker),
                new StringDeserializer(), new StringDeserializer()).createConsumer();
        consumer.assign(List.of(new TopicPartition(TOPIC, 0)));
        consumer.seekToBeginning(consumer.assignment());
    }

    /**
     * Waits until {@code count} events of the trainer that match {@code filter} have arrived and returns them in
     * publishing order (fewer if they do not arrive in time).
     */
    public synchronized List<ConsumerRecord<String, String>> awaitEvents(String trainerUsername,
            Predicate<ConsumerRecord<String, String>> filter, int count) {
        long deadline = System.nanoTime() + WAIT.toNanos();
        while (matching(trainerUsername, filter).size() < count && System.nanoTime() < deadline) {
            poll();
        }

        return matching(trainerUsername, filter);
    }

    /** Listens for a while and returns every event of the trainer, to show that none was published. */
    public synchronized List<ConsumerRecord<String, String>> eventsAfterQuietPeriod(String trainerUsername) {
        long deadline = System.nanoTime() + QUIET_PERIOD.toNanos();
        while (System.nanoTime() < deadline) {
            poll();
        }

        return eventsFor(trainerUsername);
    }

    private void poll() {
        consumer.poll(POLL).forEach(received::add);
    }

    private List<ConsumerRecord<String, String>> matching(String trainerUsername,
            Predicate<ConsumerRecord<String, String>> filter) {
        return eventsFor(trainerUsername).stream().filter(filter).toList();
    }

    private List<ConsumerRecord<String, String>> eventsFor(String trainerUsername) {
        return received.stream().filter(record -> trainerUsername.equals(record.key())).toList();
    }

    @Override
    public synchronized void destroy() {
        consumer.close();
    }
}
