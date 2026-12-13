package kz.olzhas;

import kz.olzhas.model.Trainee;
import kz.olzhas.model.Trainer;
import kz.olzhas.model.Training;
import kz.olzhas.model.TrainingType;

import java.time.LocalDate;

/** Builders for entities used across tests. */
public final class TestData {
    public static final String PASSWORD = "secret12345";

    private TestData() {
    }

    public static Trainee trainee(String firstName, String lastName) {
        return new Trainee(1L, firstName, lastName, firstName + "." + lastName, PASSWORD, true,
                LocalDate.of(1995, 4, 15), "10 Main Street");
    }

    public static Trainer trainer(String firstName, String lastName, TrainingType type) {
        return new Trainer(2L, firstName, lastName, firstName + "." + lastName, PASSWORD, true, type);
    }

    public static Training training(Trainee trainee, Trainer trainer, String name) {
        return new Training(3L, trainee, trainer, name, trainer.getSpecialization(),
                LocalDate.of(2026, 1, 10), 60);
    }
}
