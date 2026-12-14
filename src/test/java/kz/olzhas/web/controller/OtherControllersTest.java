package kz.olzhas.web.controller;

import kz.olzhas.TestTypes;
import kz.olzhas.exceptions.AuthenticationException;
import kz.olzhas.service.TrainingService;
import kz.olzhas.service.TrainingTypeService;
import kz.olzhas.service.UserService;
import kz.olzhas.web.mapper.ResponseMapper;
import kz.olzhas.web.security.AuthenticationInterceptor;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.List;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Auth, training and training type endpoints. */
@RunWith(MockitoJUnitRunner.StrictStubs.class)
public class OtherControllersTest {
    private static final String TRAINING = "{\"traineeUsername\":\"John.Smith\",\"trainerUsername\":\"Jane.Doe\","
            + "\"trainingName\":\"Morning yoga\",\"trainingDate\":\"2026-12-20\",\"trainingDuration\":60}";

    @Mock private UserService userService;
    @Mock private TrainingService trainingService;
    @Mock private TrainingTypeService trainingTypeService;
    private MockMvc mvc;

    @Before
    public void setUp() {
        mvc = MockMvcFactory.standalone(new AuthController(userService),
                        new TrainingController(trainingService),
                        new TrainingTypeController(trainingTypeService, new ResponseMapper()));
    }

    @Test
    public void loginReturnsOk() throws Exception {
        mvc.perform(get("/api/v1/auth/login")).andExpect(status().isOk());
    }

    @Test
    public void changePasswordReturnsOk() throws Exception {
        mvc.perform(put("/api/v1/auth/password").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"John.Smith\",\"oldPassword\":\"old123\",\"newPassword\":\"new12345\"}"))
                .andExpect(status().isOk());

        verify(userService).changePassword("John.Smith", "old123", "new12345");
    }

    @Test
    public void changePasswordWithAWrongOldPasswordIsUnauthorized() throws Exception {
        doThrow(new AuthenticationException("Invalid username or password."))
                .when(userService).changePassword("John.Smith", "wrong", "new12345");

        mvc.perform(put("/api/v1/auth/password").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"John.Smith\",\"oldPassword\":\"wrong\",\"newPassword\":\"new12345\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid username or password."));
    }

    @Test
    public void changePasswordValidatesTheNewPassword() throws Exception {
        mvc.perform(put("/api/v1/auth/password").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"John.Smith\",\"oldPassword\":\"old123\",\"newPassword\":\"abc\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("newPassword size must be between 6 and 255"));
        verifyNoInteractions(userService);
    }

    @Test
    public void addTrainingByItsTraineeReturnsOk() throws Exception {
        mvc.perform(post("/api/v1/trainings").requestAttr(AuthenticationInterceptor.AUTHENTICATED_USERNAME, "John.Smith")
                        .contentType(MediaType.APPLICATION_JSON).content(TRAINING))
                .andExpect(status().isOk());

        verify(trainingService).create("John.Smith", "Jane.Doe", "Morning yoga", LocalDate.of(2026, 12, 20), 60);
    }

    @Test
    public void addTrainingByItsTrainerReturnsOk() throws Exception {
        mvc.perform(post("/api/v1/trainings").requestAttr(AuthenticationInterceptor.AUTHENTICATED_USERNAME, "Jane.Doe")
                        .contentType(MediaType.APPLICATION_JSON).content(TRAINING))
                .andExpect(status().isOk());
    }

    @Test
    public void addTrainingByAnotherUserIsForbidden() throws Exception {
        mvc.perform(post("/api/v1/trainings").requestAttr(AuthenticationInterceptor.AUTHENTICATED_USERNAME, "Mike.Ross")
                        .contentType(MediaType.APPLICATION_JSON).content(TRAINING))
                .andExpect(status().isForbidden());
        verifyNoInteractions(trainingService);
    }

    @Test
    public void addTrainingValidatesTheDuration() throws Exception {
        mvc.perform(post("/api/v1/trainings").requestAttr(AuthenticationInterceptor.AUTHENTICATED_USERNAME, "John.Smith")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(TRAINING.replace("\"trainingDuration\":60", "\"trainingDuration\":-5")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("trainingDuration must be greater than 0"));
        verifyNoInteractions(trainingService);
    }

    @Test
    public void trainingTypesAreListedWithIds() throws Exception {
        when(trainingTypeService.getAll()).thenReturn(List.of(TestTypes.YOGA, TestTypes.LIFTING));

        mvc.perform(get("/api/v1/training-types"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].trainingType").value("YOGA"))
                .andExpect(jsonPath("$[1].trainingType").value("LIFTING"));
    }
}
