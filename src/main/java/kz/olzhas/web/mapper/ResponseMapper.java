package kz.olzhas.web.mapper;

import kz.olzhas.model.Trainee;
import kz.olzhas.model.Trainer;
import kz.olzhas.model.Training;
import kz.olzhas.model.TrainingType;
import kz.olzhas.model.User;
import kz.olzhas.web.dto.RegistrationResponse;
import kz.olzhas.web.dto.TraineeProfileResponse;
import kz.olzhas.web.dto.TraineeSummaryResponse;
import kz.olzhas.web.dto.TraineeTrainingResponse;
import kz.olzhas.web.dto.TrainerProfileResponse;
import kz.olzhas.web.dto.TrainerSummaryResponse;
import kz.olzhas.web.dto.TrainerTrainingResponse;
import kz.olzhas.web.dto.TrainingTypeResponse;

import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;

/** Turns entities into response DTOs, so entities never leave the application through the API. */
@Component
public class ResponseMapper {

    public RegistrationResponse toRegistration(User user) {
        return new RegistrationResponse(user.getUsername(), user.getPassword());
    }

    public TrainingTypeResponse toTrainingType(TrainingType type) {
        return new TrainingTypeResponse(type.getId(), type.getName());
    }

    public List<TrainingTypeResponse> toTrainingTypes(Collection<TrainingType> types) {
        return types.stream().map(this::toTrainingType).toList();
    }

    public TrainerSummaryResponse toTrainerSummary(Trainer trainer) {
        return new TrainerSummaryResponse(trainer.getUsername(), trainer.getFirstName(),
                trainer.getLastName(), toTrainingType(trainer.getSpecialization()));
    }

    public List<TrainerSummaryResponse> toTrainerSummaries(Collection<Trainer> trainers) {
        return trainers.stream()
                .sorted(Comparator.comparing(Trainer::getUsername))
                .map(this::toTrainerSummary)
                .toList();
    }

    public TraineeProfileResponse toTraineeProfile(Trainee trainee) {
        return new TraineeProfileResponse(trainee.getUsername(), trainee.getFirstName(),
                trainee.getLastName(), trainee.getDateOfBirth(), trainee.getAddress(),
                trainee.isActive(), toTrainerSummaries(trainee.getTrainers()));
    }

    public TrainerProfileResponse toTrainerProfile(Trainer trainer) {
        List<TraineeSummaryResponse> trainees = trainer.getTrainees().stream()
                .sorted(Comparator.comparing(Trainee::getUsername))
                .map(trainee -> new TraineeSummaryResponse(
                        trainee.getUsername(), trainee.getFirstName(), trainee.getLastName()))
                .toList();

        return new TrainerProfileResponse(trainer.getUsername(), trainer.getFirstName(),
                trainer.getLastName(), toTrainingType(trainer.getSpecialization()),
                trainer.isActive(), trainees);
    }

    public List<TraineeTrainingResponse> toTraineeTrainings(List<Training> trainings) {
        return trainings.stream()
                .map(training -> new TraineeTrainingResponse(training.getTrainingName(),
                        training.getTrainingDate(), training.getTrainingType().getName(),
                        training.getTrainingDuration(), fullName(training.getTrainer().getUser())))
                .toList();
    }

    public List<TrainerTrainingResponse> toTrainerTrainings(List<Training> trainings) {
        return trainings.stream()
                .map(training -> new TrainerTrainingResponse(training.getTrainingName(),
                        training.getTrainingDate(), training.getTrainingType().getName(),
                        training.getTrainingDuration(), fullName(training.getTrainee().getUser())))
                .toList();
    }

    private static String fullName(User user) {
        return user.getFirstName() + " " + user.getLastName();
    }
}
