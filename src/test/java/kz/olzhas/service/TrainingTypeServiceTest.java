package kz.olzhas.service;

import kz.olzhas.TestTypes;
import kz.olzhas.dao.TrainingTypeDao;
import kz.olzhas.exceptions.ResourceNotFoundException;
import kz.olzhas.model.TrainingType;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;

import java.util.List;
import java.util.Optional;

import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.mockito.Mockito.when;

@RunWith(MockitoJUnitRunner.StrictStubs.class)
public class TrainingTypeServiceTest {
    @Mock private TrainingTypeDao trainingTypeDao;
    private TrainingTypeService service;

    @Before
    public void setUp() {
        service = new TrainingTypeService(trainingTypeDao);
    }

    @Test
    public void getAllReturnsEveryType() {
        List<TrainingType> types = List.of(TestTypes.YOGA, TestTypes.LIFTING);
        when(trainingTypeDao.findAll()).thenReturn(types);

        assertSame(types, service.getAll());
    }

    @Test
    public void getByIdReturnsTheType() {
        when(trainingTypeDao.findById(1L)).thenReturn(Optional.of(TestTypes.YOGA));

        assertSame(TestTypes.YOGA, service.getById(1L));
    }

    @Test
    public void getByIdFailsForUnknownType() {
        when(trainingTypeDao.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.getById(99L));
    }
}
