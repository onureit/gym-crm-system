package kz.olzhas.service;

import kz.olzhas.dao.TrainingTypeDao;
import kz.olzhas.exceptions.ResourceNotFoundException;
import kz.olzhas.model.TrainingType;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Read-only access to the constant list of training types. */
@Service
@Transactional(readOnly = true)
public class TrainingTypeService {
    private static final Logger LOGGER = LoggerFactory.getLogger(TrainingTypeService.class);

    private final TrainingTypeDao trainingTypeDao;

    public TrainingTypeService(TrainingTypeDao trainingTypeDao) {
        this.trainingTypeDao = trainingTypeDao;
    }

    public List<TrainingType> getAll() {
        return trainingTypeDao.findAll();
    }

    public TrainingType getById(Long id) {
        return trainingTypeDao.findById(id).orElseThrow(() -> {
            LOGGER.warn("Training type {} does not exist", id);

            return new ResourceNotFoundException("Training type " + id + " does not exist.");
        });
    }
}
