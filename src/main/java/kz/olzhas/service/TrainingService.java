package kz.olzhas.service;

import kz.olzhas.dao.TrainingDao;
import kz.olzhas.exceptions.ConflictException;
import kz.olzhas.metrics.GymMetrics;
import kz.olzhas.model.Trainee;
import kz.olzhas.model.Trainer;
import kz.olzhas.model.Training;
import kz.olzhas.util.Validator;
import kz.olzhas.workload.ActionType;
import kz.olzhas.workload.TrainerWorkloadRequest;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
@Transactional
public class TrainingService {
    private static final Logger LOGGER = LoggerFactory.getLogger(TrainingService.class);

    private final TrainingDao trainingDao;
    private final TraineeService traineeService;
    private final TrainerService trainerService;
    private final GymMetrics metrics;
    private final ApplicationEventPublisher events;

    public TrainingService(TrainingDao trainingDao, TraineeService traineeService,
            TrainerService trainerService, GymMetrics metrics, ApplicationEventPublisher events) {
        this.trainingDao = trainingDao;
        this.traineeService = traineeService;
        this.trainerService = trainerService;
        this.metrics = metrics;
        this.events = events;
    }

    public Training create(String traineeUsername, String trainerUsername, String trainingName,
            LocalDate trainingDate, Integer duration) {
        String name = Validator.requireText(trainingName, "Training name");
        LocalDate date = Validator.requireNotNull(trainingDate, "Training date");
        int minutes = Validator.requirePositive(duration, "Training duration");

        Trainee trainee = traineeService.getByUsername(
                Validator.requireText(traineeUsername, "Trainee username"));
        Trainer trainer = trainerService.getByUsername(
                Validator.requireText(trainerUsername, "Trainer username"));
        if (!trainee.isActive() || !trainer.isActive()) {
            LOGGER.warn("Rejected training '{}': trainee {} or trainer {} is inactive",
                    name, traineeUsername, trainerUsername);
            throw new ConflictException("Trainings can only be added for active trainees and trainers.");
        }

        Training training = new Training(
                null, trainee, trainer, name, trainer.getSpecialization(), date, minutes);
        Training created = trainingDao.create(training);
        metrics.trainingCreated(trainer.getSpecialization().getName());
        events.publishEvent(TrainerWorkloadRequest.of(created, ActionType.ADD));
        LOGGER.info("Created training '{}' for trainee {} with trainer {}",
                name, traineeUsername, trainerUsername);

        return created;
    }

    @Transactional(readOnly = true)
    public List<Training> getTraineeTrainings(String username, LocalDate fromDate, LocalDate toDate,
            String trainerName, String trainingType) {
        Validator.requireValidPeriod(fromDate, toDate);
        traineeService.getByUsername(username);
        List<Training> trainings = trainingDao.findTraineeTrainings(
                username, fromDate, toDate, trainerName, trainingType);
        LOGGER.debug("Found {} trainings for trainee {}", trainings.size(), username);

        return trainings;
    }

    @Transactional(readOnly = true)
    public List<Training> getTrainerTrainings(String username, LocalDate fromDate, LocalDate toDate,
            String traineeName) {
        Validator.requireValidPeriod(fromDate, toDate);
        trainerService.getByUsername(username);
        List<Training> trainings = trainingDao.findTrainerTrainings(
                username, fromDate, toDate, traineeName);
        LOGGER.debug("Found {} trainings for trainer {}", trainings.size(), username);

        return trainings;
    }
}
