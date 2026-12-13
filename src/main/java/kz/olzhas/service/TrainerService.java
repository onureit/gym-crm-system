package kz.olzhas.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import kz.olzhas.dao.TraineeDao;
import kz.olzhas.dao.TrainerDao;
import kz.olzhas.exceptions.ConflictException;
import kz.olzhas.exceptions.ResourceNotFoundException;
import kz.olzhas.metrics.GymMetrics;
import kz.olzhas.model.Trainer;
import kz.olzhas.model.TrainingType;
import kz.olzhas.util.UserRegistry;
import kz.olzhas.util.Validator;

/**
 * Trainer use cases. Authentication happens before these methods are called (see the web layer),
 * so they work with an already verified username.
 */
@Service
@Transactional
public class TrainerService {
    private static final Logger LOGGER = LoggerFactory.getLogger(TrainerService.class);

    private final TrainerDao trainerDao;
    private final TraineeDao traineeDao;
    private final TrainingTypeService trainingTypeService;
    private final UserService userService;
    private final UserRegistry userRegistry;
    private final GymMetrics metrics;

    public TrainerService(TrainerDao trainerDao, TraineeDao traineeDao,
            TrainingTypeService trainingTypeService, UserService userService,
            UserRegistry userRegistry, GymMetrics metrics) {
        this.trainerDao = trainerDao;
        this.traineeDao = traineeDao;
        this.trainingTypeService = trainingTypeService;
        this.userService = userService;
        this.userRegistry = userRegistry;
        this.metrics = metrics;
    }

    public Trainer create(String firstName, String lastName, Long specializationId) {
        String first = Validator.requireText(firstName, "First name");
        String last = Validator.requireText(lastName, "Last name");
        TrainingType specialization = trainingTypeService.getById(
                Validator.requireNotNull(specializationId, "Specialization"));
        if (traineeDao.existsByFullName(first, last)) {
            LOGGER.warn("Rejected trainer registration: {} {} is already registered as a trainee",
                    first, last);
            throw new ConflictException(
                    first + " " + last + " is already registered as a trainee.");
        }

        Trainer trainer = new Trainer(first, last, true, specialization);
        trainer.assignCredentials(
                userRegistry.generateUsername(first, last), userRegistry.generatePassword());
        Trainer created = trainerDao.create(trainer);
        metrics.userRegistered(GymMetrics.Role.TRAINER);
        LOGGER.info("Created trainer with username: {}", created.getUsername());

        return created;
    }

    @Transactional(readOnly = true)
    public Trainer getByUsername(String username) {
        return trainerDao.findByUsername(username).orElseThrow(() -> {
            LOGGER.warn("Trainer {} does not exist", username);

            return new ResourceNotFoundException("Trainer " + username + " does not exist.");
        });
    }

    public Trainer update(String username, String firstName, String lastName, boolean active) {
        String first = Validator.requireText(firstName, "First name");
        String last = Validator.requireText(lastName, "Last name");

        Trainer trainer = getByUsername(username);
        trainer.updateProfile(first, last, active);
        Trainer updated = trainerDao.update(trainer);
        LOGGER.info("Updated trainer profile: {}", username);

        return updated;
    }

    public void changeActiveStatus(String username, boolean active) {
        userService.changeActiveStatus(getByUsername(username).getUser(), active);
    }
}
