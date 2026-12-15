package kz.olzhas.workload;

import kz.olzhas.model.Trainer;
import kz.olzhas.model.Training;

import java.time.LocalDate;

public record TrainerWorkloadMessage(
        String trainerUsername,
        String trainerFirstName,
        String trainerLastName,
        boolean isActive,
        LocalDate trainingDate,
        int trainingDuration,
        ActionType actionType) {

    public static TrainerWorkloadMessage of(Training training, ActionType actionType) {
        Trainer trainer = training.getTrainer();

        return new TrainerWorkloadMessage(trainer.getUsername(), trainer.getFirstName(),
                trainer.getLastName(), trainer.isActive(), training.getTrainingDate(),
                training.getTrainingDuration(), actionType);
    }
}
