package kz.olzhas.service;

import kz.olzhas.dao.TraineeDao;
import kz.olzhas.dao.TrainerDao;
import kz.olzhas.dao.TrainingDao;
import kz.olzhas.exceptions.ConflictException;
import kz.olzhas.exceptions.ResourceNotFoundException;
import kz.olzhas.metrics.GymMetrics;
import kz.olzhas.model.Trainee;
import kz.olzhas.model.Trainer;
import kz.olzhas.util.UserRegistry;
import kz.olzhas.util.Validator;
import kz.olzhas.workload.ActionType;
import kz.olzhas.workload.TrainerWorkloadRequest;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
@Transactional
public class TraineeService {
    private static final Logger LOGGER = LoggerFactory.getLogger(TraineeService.class);

    private final TraineeDao traineeDao;
    private final TrainerDao trainerDao;
    private final TrainingDao trainingDao;
    private final UserService userService;
    private final UserRegistry userRegistry;
    private final GymMetrics metrics;
    private final ApplicationEventPublisher events;

    public TraineeService(TraineeDao traineeDao, TrainerDao trainerDao, TrainingDao trainingDao,
            UserService userService, UserRegistry userRegistry, GymMetrics metrics,
            ApplicationEventPublisher events) {
        this.traineeDao = traineeDao;
        this.trainerDao = trainerDao;
        this.trainingDao = trainingDao;
        this.userService = userService;
        this.userRegistry = userRegistry;
        this.metrics = metrics;
        this.events = events;
    }

    public Registration<Trainee> create(String firstName, String lastName, LocalDate dateOfBirth,
            String address) {
        String first = Validator.requireText(firstName, "First name");
        String last = Validator.requireText(lastName, "Last name");
        Validator.requireNotInFuture(dateOfBirth, "Date of birth");
        if (trainerDao.existsByFullName(first, last)) {
            LOGGER.warn("Rejected trainee registration: {} {} is already registered as a trainer",
                    first, last);
            throw new ConflictException(
                    first + " " + last + " is already registered as a trainer.");
        }

        Trainee trainee = new Trainee(first, last, true, dateOfBirth, address);
        String password = userRegistry.generatePassword();
        trainee.assignCredentials(userRegistry.generateUsername(first, last),
                userService.hashPassword(password));
        Trainee created = traineeDao.create(trainee);
        metrics.userRegistered(GymMetrics.Role.TRAINEE);
        LOGGER.info("Created trainee with username: {}", created.getUsername());

        return new Registration<>(created, password);
    }

    @Transactional(readOnly = true)
    public Trainee getByUsername(String username) {
        return traineeDao.findByUsername(username).orElseThrow(() -> {
            LOGGER.warn("Trainee {} does not exist", username);

            return new ResourceNotFoundException("Trainee " + username + " does not exist.");
        });
    }

    public Trainee update(String username, String firstName, String lastName,
            LocalDate dateOfBirth, String address, boolean active) {
        String first = Validator.requireText(firstName, "First name");
        String last = Validator.requireText(lastName, "Last name");
        Validator.requireNotInFuture(dateOfBirth, "Date of birth");

        Trainee trainee = getByUsername(username);
        trainee.updateProfile(first, last, dateOfBirth, address, active);
        Trainee updated = traineeDao.update(trainee);
        LOGGER.info("Updated trainee profile: {}", username);

        return updated;
    }

    public void changeActiveStatus(String username, boolean active) {
        userService.changeActiveStatus(getByUsername(username).getUser(), active);
    }

    public void delete(String username) {
        Trainee trainee = getByUsername(username);
        List<TrainerWorkloadRequest> cancelled = trainingDao
                .findTraineeTrainings(username, null, null, null, null).stream()
                .map(training -> TrainerWorkloadRequest.of(training, ActionType.DELETE))
                .toList();
        traineeDao.delete(trainee);
        cancelled.forEach(events::publishEvent);
        LOGGER.info("Deleted trainee {} together with {} trainings", username, cancelled.size());
    }

    @Transactional(readOnly = true)
    public List<Trainer> getUnassignedActiveTrainers(String username) {
        getByUsername(username);
        List<Trainer> trainers = trainerDao.findActiveNotAssignedToTrainee(username);
        LOGGER.debug("Found {} active trainers not assigned to trainee {}", trainers.size(), username);

        return trainers;
    }

    public List<Trainer> updateTrainers(String username, List<String> trainerUsernames) {
        Validator.requireNotNull(trainerUsernames, "Trainers list");
        Trainee trainee = getByUsername(username);

        Set<Trainer> trainers = new HashSet<>();
        for (String trainerUsername : trainerUsernames) {
            trainers.add(findActiveTrainer(Validator.requireText(trainerUsername, "Trainer username")));
        }
        trainee.replaceTrainers(trainers);
        traineeDao.update(trainee);
        LOGGER.info("Updated trainers of trainee {}: {}", username, trainerUsernames);

        return trainee.getTrainers().stream()
                .sorted(Comparator.comparing(Trainer::getUsername))
                .toList();
    }

    private Trainer findActiveTrainer(String trainerUsername) {
        Trainer trainer = trainerDao.findByUsername(trainerUsername).orElseThrow(() -> {
            LOGGER.warn("Trainer {} does not exist", trainerUsername);

            return new ResourceNotFoundException("Trainer " + trainerUsername + " does not exist.");
        });
        if (!trainer.isActive()) {
            LOGGER.warn("Trainer {} is inactive and cannot be assigned", trainerUsername);
            throw new ConflictException("Trainer " + trainerUsername + " is inactive.");
        }

        return trainer;
    }
}
