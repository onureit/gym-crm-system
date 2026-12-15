package kz.olzhas.workload;

import kz.olzhas.web.filter.TransactionIdFilter;

import org.apache.kafka.clients.producer.ProducerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.kafka.KafkaException;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

@Component
public class WorkloadMessageProducer {
    private static final Logger LOGGER = LoggerFactory.getLogger(WorkloadMessageProducer.class);

    private final KafkaTemplate<String, TrainerWorkloadMessage> kafkaTemplate;
    private final String topic;

    public WorkloadMessageProducer(KafkaTemplate<String, TrainerWorkloadMessage> kafkaTemplate,
            WorkloadProperties properties) {
        this.kafkaTemplate = kafkaTemplate;
        this.topic = properties.topic();
    }

    /**
     * Publishes the workload change keyed by trainer username, so all changes of one trainer land in the same
     * partition and are consumed in order. A failure is logged and not rethrown: the training itself is
     * already committed and must not fail because Kafka is unreachable.
     */
    public void send(TrainerWorkloadMessage message) {
        String transactionId = MDC.get(TransactionIdFilter.MDC_KEY);
        try {
            kafkaTemplate.send(record(message, transactionId))
                    .whenComplete((result, error) -> withTransactionId(transactionId,
                            () -> logOutcome(message, result, error)));
        } catch (KafkaException e) {
            logFailure(message, e);
        }
    }

    private ProducerRecord<String, TrainerWorkloadMessage> record(TrainerWorkloadMessage message,
            String transactionId) {
        ProducerRecord<String, TrainerWorkloadMessage> record =
                new ProducerRecord<>(topic, message.trainerUsername(), message);
        if (transactionId != null) {
            record.headers().add(WorkloadMessageHeaders.TRANSACTION_ID,
                    transactionId.getBytes(StandardCharsets.UTF_8));
        }

        return record;
    }

    /**
     * The send callback usually runs on the Kafka producer thread, which does not have the request's MDC; when
     * the send is already complete it runs on the caller's thread, whose MDC is restored afterwards.
     */
    private static void withTransactionId(String transactionId, Runnable action) {
        String previous = MDC.get(TransactionIdFilter.MDC_KEY);
        if (transactionId != null) {
            MDC.put(TransactionIdFilter.MDC_KEY, transactionId);
        }
        try {
            action.run();
        } finally {
            if (previous == null) {
                MDC.remove(TransactionIdFilter.MDC_KEY);
            } else {
                MDC.put(TransactionIdFilter.MDC_KEY, previous);
            }
        }
    }

    private void logOutcome(TrainerWorkloadMessage message, SendResult<String, TrainerWorkloadMessage> result,
            Throwable error) {
        if (error != null) {
            logFailure(message, error);
            return;
        }
        LOGGER.info("Published {} workload of trainer {} for {} ({} min) to {}-{}@{}", message.actionType(),
                message.trainerUsername(), message.trainingDate(), message.trainingDuration(), topic,
                result.getRecordMetadata().partition(), result.getRecordMetadata().offset());
    }

    private void logFailure(TrainerWorkloadMessage message, Throwable error) {
        Throwable cause = error.getCause() == null ? error : error.getCause();
        LOGGER.error("Could not publish {} workload of trainer {} for {} to {}: {} - {}", message.actionType(),
                message.trainerUsername(), message.trainingDate(), topic, cause.getClass().getSimpleName(),
                cause.getMessage());
    }
}
