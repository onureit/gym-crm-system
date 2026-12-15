package kz.olzhas.workload;

import kz.olzhas.web.filter.TransactionIdFilter;

import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.clients.producer.RecordMetadata;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.header.Header;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;
import org.slf4j.MDC;
import org.springframework.kafka.KafkaException;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.concurrent.CompletableFuture;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RunWith(MockitoJUnitRunner.class)
public class WorkloadMessageProducerTest {
    private static final String TOPIC = "trainer-workload";
    private static final TrainerWorkloadMessage MESSAGE = new TrainerWorkloadMessage("Jane.Doe", "Jane", "Doe",
            true, LocalDate.of(2026, 12, 20), 60, ActionType.ADD);

    @Mock
    private KafkaTemplate<String, TrainerWorkloadMessage> kafkaTemplate;
    private WorkloadMessageProducer producer;

    @Before
    public void setUp() {
        producer = new WorkloadMessageProducer(kafkaTemplate, new WorkloadProperties(TOPIC, 3, (short) 1));
    }

    @After
    public void tearDown() {
        MDC.clear();
    }

    @Test
    public void messageIsKeyedByTrainerAndCarriesTheTransactionId() {
        MDC.put(TransactionIdFilter.MDC_KEY, "tx-42");
        when(kafkaTemplate.send(any(ProducerRecord.class))).thenReturn(CompletableFuture.completedFuture(sent()));

        producer.send(MESSAGE);

        ProducerRecord<String, TrainerWorkloadMessage> record = sentRecord();
        assertEquals(TOPIC, record.topic());
        assertEquals("Jane.Doe", record.key());
        assertEquals(MESSAGE, record.value());
        Header transactionId = record.headers().lastHeader(WorkloadMessageHeaders.TRANSACTION_ID);
        assertEquals("tx-42", new String(transactionId.value(), StandardCharsets.UTF_8));
        assertEquals("the request keeps its transaction id", "tx-42", MDC.get(TransactionIdFilter.MDC_KEY));
    }

    @Test
    public void transactionIdIsOmittedOutsideOfARequest() {
        when(kafkaTemplate.send(any(ProducerRecord.class))).thenReturn(CompletableFuture.completedFuture(sent()));

        producer.send(MESSAGE);

        assertNull(sentRecord().headers().lastHeader(WorkloadMessageHeaders.TRANSACTION_ID));
    }

    @Test
    public void asynchronousFailuresAreLoggedAndNotRethrown() {
        when(kafkaTemplate.send(any(ProducerRecord.class)))
                .thenReturn(CompletableFuture.failedFuture(new KafkaException("broker is down")));

        producer.send(MESSAGE);

        verify(kafkaTemplate).send(any(ProducerRecord.class));
    }

    @Test
    public void synchronousFailuresAreLoggedAndNotRethrown() {
        when(kafkaTemplate.send(any(ProducerRecord.class))).thenThrow(new KafkaException("metadata timeout"));

        producer.send(MESSAGE);

        verify(kafkaTemplate).send(any(ProducerRecord.class));
    }

    private static SendResult<String, TrainerWorkloadMessage> sent() {
        return new SendResult<>(new ProducerRecord<>(TOPIC, MESSAGE),
                new RecordMetadata(new TopicPartition(TOPIC, 1), 7, 0, 0, 0, 0));
    }

    @SuppressWarnings("unchecked")
    private ProducerRecord<String, TrainerWorkloadMessage> sentRecord() {
        ArgumentCaptor<ProducerRecord<String, TrainerWorkloadMessage>> record =
                ArgumentCaptor.forClass(ProducerRecord.class);
        verify(kafkaTemplate).send(record.capture());

        return record.getValue();
    }
}
