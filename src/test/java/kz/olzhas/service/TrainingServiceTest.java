package kz.olzhas.service;

import kz.olzhas.TestData;
import kz.olzhas.TestTypes;
import kz.olzhas.dao.TrainingDao;
import kz.olzhas.exceptions.ConflictException;
import kz.olzhas.exceptions.ResourceNotFoundException;
import kz.olzhas.exceptions.ValidationException;
import kz.olzhas.metrics.GymMetrics;
import kz.olzhas.model.Trainee;
import kz.olzhas.model.Trainer;
import kz.olzhas.model.Training;
import kz.olzhas.workload.ActionType;
import kz.olzhas.workload.TrainerWorkloadMessage;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;
import org.springframework.context.ApplicationEventPublisher;

import java.time.LocalDate;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@RunWith(MockitoJUnitRunner.StrictStubs.class)
public class TrainingServiceTest {
    private static final LocalDate DATE = LocalDate.of(2026, 3, 1);

    @Mock private TrainingDao trainingDao;
    @Mock private TraineeService traineeService;
    @Mock private TrainerService trainerService;
    @Mock private GymMetrics metrics;
    @Mock private ApplicationEventPublisher events;
    private TrainingService service;
    private Trainee trainee;
    private Trainer trainer;

    @Before
    public void setUp() {
        service = new TrainingService(trainingDao, traineeService, trainerService, metrics, events);
        trainee = TestData.trainee("John", "Smith");
        trainer = TestData.trainer("Jane", "Doe", TestTypes.LIFTING);
    }

    @Test
    public void createUsesTheTrainersSpecializationAsType() {
        participantsFound();
        when(trainingDao.create(any(Training.class))).thenAnswer(call -> call.getArgument(0));

        Training created = service.create("John.Smith", "Jane.Doe", "Heavy day", DATE, 90);

        assertSame(trainee, created.getTrainee());
        assertSame(trainer, created.getTrainer());
        assertEquals(TestTypes.LIFTING, created.getTrainingType());
        assertEquals("Heavy day", created.getTrainingName());
        assertEquals(DATE, created.getTrainingDate());
        assertEquals(Integer.valueOf(90), created.getTrainingDuration());
        verify(metrics).trainingCreated("LIFTING");
        verify(events).publishEvent(TrainerWorkloadMessage.of(created, ActionType.ADD));
    }

    @Test
    public void createValidatesRequiredFieldsFirst() {
        assertThrows(ValidationException.class,
                () -> service.create("John.Smith", "Jane.Doe", " ", DATE, 60));
        assertThrows(ValidationException.class,
                () -> service.create("John.Smith", "Jane.Doe", "Yoga", null, 60));
        assertThrows(ValidationException.class,
                () -> service.create("John.Smith", "Jane.Doe", "Yoga", DATE, 0));
        assertThrows(ValidationException.class,
                () -> service.create("John.Smith", null, "Yoga", DATE, 60));
        verifyNoInteractions(trainingDao);
    }

    @Test
    public void createFailsForUnknownTrainer() {
        when(traineeService.getByUsername("John.Smith")).thenReturn(trainee);
        when(trainerService.getByUsername("Nobody"))
                .thenThrow(new ResourceNotFoundException("Trainer Nobody does not exist."));

        assertThrows(ResourceNotFoundException.class,
                () -> service.create("John.Smith", "Nobody", "Yoga", DATE, 60));
        verifyNoInteractions(trainingDao);
    }

    @Test
    public void createRejectsInactiveParticipants() {
        participantsFound();
        trainer.getUser().setActive(false);

        assertThrows(ConflictException.class,
                () -> service.create("John.Smith", "Jane.Doe", "Yoga", DATE, 60));
        verifyNoInteractions(trainingDao);
    }

    @Test
    public void getTraineeTrainingsPassesTheCriteria() {
        List<Training> trainings = List.of(TestData.training(trainee, trainer, "Heavy day"));
        when(trainingDao.findTraineeTrainings("John.Smith", DATE, null, "Jane", "LIFTING"))
                .thenReturn(trainings);

        assertSame(trainings,
                service.getTraineeTrainings("John.Smith", DATE, null, "Jane", "LIFTING"));
    }

    @Test
    public void getTrainerTrainingsPassesTheCriteria() {
        List<Training> trainings = List.of(TestData.training(trainee, trainer, "Heavy day"));
        when(trainingDao.findTrainerTrainings("Jane.Doe", null, DATE, "John")).thenReturn(trainings);

        assertSame(trainings, service.getTrainerTrainings("Jane.Doe", null, DATE, "John"));
    }

    @Test
    public void searchesRejectAnInvertedPeriod() {
        assertThrows(ValidationException.class, () -> service.getTraineeTrainings(
                "John.Smith", DATE, DATE.minusDays(1), null, null));
        assertThrows(ValidationException.class, () -> service.getTrainerTrainings(
                "Jane.Doe", DATE, DATE.minusDays(1), null));
        verifyNoInteractions(trainingDao, traineeService, trainerService);
    }

    @Test
    public void searchesFailForUnknownUsers() {
        when(traineeService.getByUsername("Nobody"))
                .thenThrow(new ResourceNotFoundException("Trainee Nobody does not exist."));

        assertThrows(ResourceNotFoundException.class,
                () -> service.getTraineeTrainings("Nobody", null, null, null, null));
        verifyNoInteractions(trainingDao);
    }

    private void participantsFound() {
        when(traineeService.getByUsername("John.Smith")).thenReturn(trainee);
        when(trainerService.getByUsername("Jane.Doe")).thenReturn(trainer);
    }
}
