package kz.olzhas.dao.impl;

import java.util.List;
import java.util.Optional;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import org.springframework.stereotype.Repository;

import kz.olzhas.dao.TrainingTypeDao;
import kz.olzhas.model.TrainingType;

@Repository
public class TrainingTypeDaoJpa implements TrainingTypeDao {
    @PersistenceContext
    private EntityManager entityManager;

    @Override
    public Optional<TrainingType> findById(Long id) {
        return Optional.ofNullable(entityManager.find(TrainingType.class, id));
    }

    @Override
    public List<TrainingType> findAll() {
        return entityManager.createQuery("SELECT t FROM TrainingType t ORDER BY t.id", TrainingType.class)
                .getResultList();
    }
}
