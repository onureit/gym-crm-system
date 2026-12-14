package kz.olzhas.dao;

import kz.olzhas.model.TrainingType;

import java.util.List;
import java.util.Optional;

public interface TrainingTypeDao {
    Optional<TrainingType> findById(Long id);

    List<TrainingType> findAll();
}
