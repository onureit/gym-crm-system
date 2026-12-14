package kz.olzhas.service;

import kz.olzhas.TestData;
import kz.olzhas.TestTypes;
import kz.olzhas.dao.TraineeDao;
import kz.olzhas.dao.TrainerDao;
import kz.olzhas.exceptions.ConflictException;
import kz.olzhas.exceptions.ResourceNotFoundException;
import kz.olzhas.exceptions.ValidationException;
import kz.olzhas.metrics.GymMetrics;
import kz.olzhas.model.Trainer;
import kz.olzhas.util.UserRegistry;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;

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
public class TrainerServiceTest {
    private static final String USERNAME = "Jane.Doe";

    @Mock private TrainerDao trainerDao;
    @Mock private TraineeDao traineeDao;
    @Mock private TrainingTypeService trainingTypeService;
    @Mock private UserService userService;
    @Mock private UserRegistry userRegistry;
    @Mock private GymMetrics metrics;
    private TrainerService service;
    private Trainer trainer;

    @Before
    public void setUp() {
        service = new TrainerService(trainerDao, traineeDao, trainingTypeService, userService,
                userRegistry, metrics);
        trainer = TestData.trainer("Jane", "Doe", TestTypes.YOGA);
    }

    @Test
    public void createGeneratesCredentialsWithTheChosenSpecialization() {
        when(trainingTypeService.getById(1L)).thenReturn(TestTypes.YOGA);
        when(userRegistry.generateUsername("Jane", "Doe")).thenReturn(USERNAME);
        when(userRegistry.generatePassword()).thenReturn(TestData.PASSWORD);
        when(userService.hashPassword(TestData.PASSWORD)).thenReturn("hashed");
        when(trainerDao.create(any(Trainer.class))).thenAnswer(call -> call.getArgument(0));

        Registration<Trainer> registration = service.create("Jane", "Doe", 1L);
        Trainer created = registration.profile();

        assertEquals(TestData.PASSWORD, registration.password());
        assertEquals("hashed", created.getPassword());
        assertEquals(USERNAME, created.getUsername());
        assertEquals(TestTypes.YOGA, created.getSpecialization());
        assertTrue(created.isActive());
        verify(metrics).userRegistered(GymMetrics.Role.TRAINER);
    }

    @Test
    public void createRejectsMissingFields() {
        assertThrows(ValidationException.class, () -> service.create("", "Doe", 1L));
        assertThrows(ValidationException.class, () -> service.create("Jane", "Doe", null));
        verifyNoInteractions(trainerDao, userRegistry);
    }

    @Test
    public void createFailsForUnknownSpecialization() {
        when(trainingTypeService.getById(99L))
                .thenThrow(new ResourceNotFoundException("Training type 99 does not exist."));

        assertThrows(ResourceNotFoundException.class, () -> service.create("Jane", "Doe", 99L));
        verifyNoInteractions(trainerDao);
    }

    @Test
    public void createRejectsAPersonAlreadyRegisteredAsTrainee() {
        when(trainingTypeService.getById(1L)).thenReturn(TestTypes.YOGA);
        when(traineeDao.existsByFullName("Jane", "Doe")).thenReturn(true);

        assertThrows(ConflictException.class, () -> service.create("Jane", "Doe", 1L));
        verifyNoInteractions(trainerDao, userRegistry);
    }

    @Test
    public void getByUsernameReturnsTheTrainer() {
        found();

        assertSame(trainer, service.getByUsername(USERNAME));
    }

    @Test
    public void getByUsernameFailsForUnknownTrainer() {
        when(trainerDao.findByUsername("Nobody")).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.getByUsername("Nobody"));
    }

    @Test
    public void updateChangesNamesAndStatusButNotSpecialization() {
        found();
        when(trainerDao.update(trainer)).thenReturn(trainer);

        Trainer updated = service.update(USERNAME, "Janet", "Doe", false);

        assertEquals("Janet", updated.getFirstName());
        assertFalse(updated.isActive());
        assertEquals(TestTypes.YOGA, updated.getSpecialization());
    }

    @Test
    public void updateRejectsMissingNames() {
        assertThrows(ValidationException.class, () -> service.update(USERNAME, "Jane", null, true));
        verifyNoInteractions(trainerDao);
    }

    @Test
    public void changeActiveStatusDelegatesToTheUserLevel() {
        found();

        service.changeActiveStatus(USERNAME, false);

        verify(userService).changeActiveStatus(trainer.getUser(), false);
    }

    private void found() {
        when(trainerDao.findByUsername(USERNAME)).thenReturn(Optional.of(trainer));
    }
}
