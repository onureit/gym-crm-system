package kz.olzhas.service;

import kz.olzhas.TestData;
import kz.olzhas.TestTypes;
import kz.olzhas.dao.TraineeDao;
import kz.olzhas.dao.TrainerDao;
import kz.olzhas.dao.TrainingDao;
import kz.olzhas.exceptions.ConflictException;
import kz.olzhas.exceptions.ResourceNotFoundException;
import kz.olzhas.exceptions.ValidationException;
import kz.olzhas.metrics.GymMetrics;
import kz.olzhas.model.Trainee;
import kz.olzhas.model.Trainer;
import kz.olzhas.model.Training;
import kz.olzhas.util.UserRegistry;
import kz.olzhas.workload.ActionType;
import kz.olzhas.workload.TrainerWorkloadRequest;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;
import org.springframework.context.ApplicationEventPublisher;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@RunWith(MockitoJUnitRunner.StrictStubs.class)
public class TraineeServiceTest {
    private static final String USERNAME = "John.Smith";

    @Mock private TraineeDao traineeDao;
    @Mock private TrainerDao trainerDao;
    @Mock private TrainingDao trainingDao;
    @Mock private UserService userService;
    @Mock private UserRegistry userRegistry;
    @Mock private GymMetrics metrics;
    @Mock private ApplicationEventPublisher events;
    private TraineeService service;
    private Trainee trainee;

    @Before
    public void setUp() {
        service = new TraineeService(traineeDao, trainerDao, trainingDao, userService, userRegistry,
                metrics, events);
        trainee = TestData.trainee("John", "Smith");
    }

    @Test
    public void createGeneratesCredentialsAndSaves() {
        when(userRegistry.generateUsername("John", "Smith")).thenReturn(USERNAME);
        when(userRegistry.generatePassword()).thenReturn(TestData.PASSWORD);
        when(userService.hashPassword(TestData.PASSWORD)).thenReturn("hashed");
        when(traineeDao.create(any(Trainee.class))).thenAnswer(call -> call.getArgument(0));

        Registration<Trainee> registration =
                service.create(" John ", "Smith", LocalDate.of(1995, 4, 15), "Street");
        Trainee created = registration.profile();

        assertEquals(TestData.PASSWORD, registration.password());
        assertEquals("John", created.getFirstName());
        assertEquals(USERNAME, created.getUsername());
        assertEquals("hashed", created.getPassword());
        assertTrue(created.isActive());
        verify(traineeDao).create(created);
        verify(metrics).userRegistered(GymMetrics.Role.TRAINEE);
    }

    @Test
    public void createRejectsMissingNamesAndFutureBirthDate() {
        assertThrows(ValidationException.class, () -> service.create(null, "Smith", null, null));
        assertThrows(ValidationException.class, () -> service.create("John", " ", null, null));
        assertThrows(ValidationException.class,
                () -> service.create("John", "Smith", LocalDate.now().plusDays(1), null));
        verifyNoInteractions(traineeDao, userRegistry);
    }

    @Test
    public void createRejectsAPersonAlreadyRegisteredAsTrainer() {
        when(trainerDao.existsByFullName("John", "Smith")).thenReturn(true);

        assertThrows(ConflictException.class, () -> service.create("John", "Smith", null, null));
        verifyNoInteractions(traineeDao, userRegistry);
    }

    @Test
    public void getByUsernameReturnsTheTrainee() {
        found();

        assertSame(trainee, service.getByUsername(USERNAME));
    }

    @Test
    public void getByUsernameFailsForUnknownTrainee() {
        when(traineeDao.findByUsername("Nobody")).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.getByUsername("Nobody"));
    }

    @Test
    public void updateReplacesTheProfile() {
        found();
        when(traineeDao.update(trainee)).thenReturn(trainee);

        Trainee updated = service.update(USERNAME, "Johnny", "Smithson",
                LocalDate.of(1990, 1, 1), "New street", false);

        assertEquals("Johnny", updated.getFirstName());
        assertEquals("Smithson", updated.getLastName());
        assertEquals("New street", updated.getAddress());
        assertFalse(updated.isActive());
        assertEquals(USERNAME, updated.getUsername());
    }

    @Test
    public void updateRejectsMissingNamesBeforeLoading() {
        assertThrows(ValidationException.class,
                () -> service.update(USERNAME, "", "Smith", null, null, true));
        verifyNoInteractions(traineeDao);
    }

    @Test
    public void changeActiveStatusDelegatesToTheUserLevel() {
        found();

        service.changeActiveStatus(USERNAME, false);

        verify(userService).changeActiveStatus(trainee.getUser(), false);
    }

    @Test
    public void deleteRemovesTheTraineeAndCancelsTheirTrainingsInTheWorkloadService() {
        found();
        Trainer trainer = TestData.trainer("Jane", "Doe", TestTypes.YOGA);
        Training training = TestData.training(trainee, trainer, "Yoga day");
        when(trainingDao.findTraineeTrainings(USERNAME, null, null, null, null)).thenReturn(List.of(training));

        service.delete(USERNAME);

        verify(traineeDao).delete(trainee);
        verify(events).publishEvent(TrainerWorkloadRequest.of(training, ActionType.DELETE));
    }

    @Test
    public void getUnassignedActiveTrainersUsesTheDao() {
        found();
        List<Trainer> trainers = List.of(TestData.trainer("Jane", "Doe", TestTypes.YOGA));
        when(trainerDao.findActiveNotAssignedToTrainee(USERNAME)).thenReturn(trainers);

        assertSame(trainers, service.getUnassignedActiveTrainers(USERNAME));
    }

    @Test
    public void updateTrainersReplacesTheList() {
        found();
        Trainer oldTrainer = TestData.trainer("Old", "Trainer", TestTypes.YOGA);
        Trainer newTrainer = TestData.trainer("Jane", "Doe", TestTypes.YOGA);
        trainee.addTrainer(oldTrainer);
        when(trainerDao.findByUsername("Jane.Doe")).thenReturn(Optional.of(newTrainer));

        List<Trainer> result = service.updateTrainers(USERNAME, List.of("Jane.Doe"));

        assertEquals(List.of(newTrainer), result);
        assertTrue(oldTrainer.getTrainees().isEmpty());
        verify(traineeDao).update(trainee);
    }

    @Test
    public void updateTrainersFailsForUnknownTrainer() {
        found();
        when(trainerDao.findByUsername("Nobody")).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> service.updateTrainers(USERNAME, List.of("Nobody")));
    }

    @Test
    public void updateTrainersRejectsInactiveTrainers() {
        found();
        Trainer inactive = TestData.trainer("Jane", "Doe", TestTypes.YOGA);
        inactive.getUser().setActive(false);
        when(trainerDao.findByUsername("Jane.Doe")).thenReturn(Optional.of(inactive));

        assertThrows(ConflictException.class,
                () -> service.updateTrainers(USERNAME, List.of("Jane.Doe")));
        assertTrue(trainee.getTrainers().isEmpty());
    }

    @Test
    public void updateTrainersRequiresAList() {
        assertThrows(ValidationException.class, () -> service.updateTrainers(USERNAME, null));
        verifyNoInteractions(traineeDao);
    }

    private void found() {
        when(traineeDao.findByUsername(USERNAME)).thenReturn(Optional.of(trainee));
    }
}
