package kz.olzhas.dao;

import kz.olzhas.model.Trainee;

import java.util.Optional;

public interface TraineeDao {
    Trainee create(Trainee trainee);

    Trainee update(Trainee trainee);

    void delete(Trainee trainee);

    /** Loads the trainee together with the assigned trainers. */
    Optional<Trainee> findByUsername(String username);

    boolean existsByFullName(String firstName, String lastName);
}
