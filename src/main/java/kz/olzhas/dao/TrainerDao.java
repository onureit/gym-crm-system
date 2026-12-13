package kz.olzhas.dao;

import kz.olzhas.model.Trainer;

import java.util.List;
import java.util.Optional;

public interface TrainerDao {
    Trainer create(Trainer trainer);

    Trainer update(Trainer trainer);

    /** Loads the trainer together with the assigned trainees. */
    Optional<Trainer> findByUsername(String username);

    List<Trainer> findActiveNotAssignedToTrainee(String traineeUsername);

    boolean existsByFullName(String firstName, String lastName);
}
