package kz.olzhas.dao.impl;

import java.util.List;
import java.util.Optional;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import org.springframework.stereotype.Repository;

import kz.olzhas.dao.TrainerDao;
import kz.olzhas.model.Trainer;

@Repository
public class TrainerDaoJpa implements TrainerDao {
    @PersistenceContext
    private EntityManager entityManager;

    @Override
    public Trainer create(Trainer trainer) {
        entityManager.persist(trainer);

        return trainer;
    }

    @Override
    public Trainer update(Trainer trainer) {
        return entityManager.merge(trainer);
    }

    @Override
    public Optional<Trainer> findByUsername(String username) {
        String query = "SELECT t FROM Trainer t JOIN FETCH t.user u "
                + "LEFT JOIN FETCH t.trainees te LEFT JOIN FETCH te.user "
                + "WHERE u.username = :username";

        return entityManager.createQuery(query, Trainer.class)
                .setParameter("username", username)
                .getResultStream()
                .findFirst();
    }

    @Override
    public List<Trainer> findActiveNotAssignedToTrainee(String traineeUsername) {
        String query = "SELECT t FROM Trainer t JOIN FETCH t.user u JOIN FETCH t.specialization "
                + "WHERE u.active = true AND t.id NOT IN ("
                + "SELECT tr.id FROM Trainee te JOIN te.trainers tr JOIN te.user teu "
                + "WHERE teu.username = :username) "
                + "ORDER BY u.username";

        return entityManager.createQuery(query, Trainer.class)
                .setParameter("username", traineeUsername)
                .getResultList();
    }

    @Override
    public boolean existsByFullName(String firstName, String lastName) {
        String query = "SELECT COUNT(t) FROM Trainer t "
                + "WHERE LOWER(t.user.firstName) = LOWER(:firstName) "
                + "AND LOWER(t.user.lastName) = LOWER(:lastName)";

        return entityManager.createQuery(query, Long.class)
                .setParameter("firstName", firstName)
                .setParameter("lastName", lastName)
                .getSingleResult() > 0;
    }
}
