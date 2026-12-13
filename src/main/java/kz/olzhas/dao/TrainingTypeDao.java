package kz.olzhas.dao;

import kz.olzhas.model.TrainingType;

import java.util.List;
import java.util.Optional;

/** Read-only: the training type list is constant and cannot be changed by the application. */
public interface TrainingTypeDao {
    Optional<TrainingType> findById(Long id);

    List<TrainingType> findAll();
}
