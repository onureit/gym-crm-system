package kz.olzhas.workload;

import kz.olzhas.TestData;
import kz.olzhas.TestTypes;
import kz.olzhas.model.Trainer;
import kz.olzhas.model.Training;

import org.junit.Test;

import java.time.LocalDate;

import static org.junit.Assert.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

public class WorkloadEventsTest {

    @Test
    public void requestIsBuiltFromTheTrainingAndItsTrainer() {
        Trainer trainer = TestData.trainer("Jane", "Doe", TestTypes.YOGA);
        Training training = new Training(1L, TestData.trainee("John", "Smith"), trainer, "Yoga day",
                TestTypes.YOGA, LocalDate.of(2026, 12, 20), 45);

        TrainerWorkloadMessage message = TrainerWorkloadMessage.of(training, ActionType.DELETE);

        assertEquals(new TrainerWorkloadMessage("Jane.Doe", "Jane", "Doe", true,
                LocalDate.of(2026, 12, 20), 45, ActionType.DELETE), message);
    }

    @Test
    public void listenerForwardsEventsToTheProducer() {
        WorkloadMessageProducer producer = mock(WorkloadMessageProducer.class);
        TrainerWorkloadMessage message = new TrainerWorkloadMessage("Jane.Doe", "Jane", "Doe", true,
                LocalDate.of(2026, 12, 20), 45, ActionType.ADD);

        new WorkloadEventListener(producer).onWorkloadChange(message);

        verify(producer).send(message);
    }
}
