package kz.olzhas.web.controller;

import kz.olzhas.TestTypes;
import kz.olzhas.exceptions.AuthenticationException;
import kz.olzhas.exceptions.UserBlockedException;
import kz.olzhas.service.AuthenticationService;
import kz.olzhas.service.TrainingService;
import kz.olzhas.service.TrainingTypeService;
import kz.olzhas.service.UserService;
import kz.olzhas.web.mapper.ResponseMapper;
import kz.olzhas.web.security.AuthenticationInterceptor;
import kz.olzhas.web.security.JwtService;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Duration;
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

@RunWith(MockitoJUnitRunner.StrictStubs.class)
public class OtherControllersTest {
    private static final String TRAINING = "{\"traineeUsername\":\"John.Smith\",\"trainerUsername\":\"Jane.Doe\","
            + "\"trainingName\":\"Morning yoga\",\"trainingDate\":\"2026-12-20\",\"trainingDuration\":60}";

    @Mock private AuthenticationService authenticationService;
    @Mock private UserService userService;
    @Mock private JwtService jwtService;
    @Mock private TrainingService trainingService;
    @Mock private TrainingTypeService trainingTypeService;
    private MockMvc mvc;

    @Before
    public void setUp() {
        mvc = MockMvcFactory.standalone(new AuthController(authenticationService, userService, jwtService),
                        new TrainingController(trainingService),
                        new TrainingTypeController(trainingTypeService, new ResponseMapper()));
    }

    private static final String LOGIN = "{\"username\":\"John.Smith\",\"password\":\"secret\"}";
    private static final String CHANGE = "{\"username\":\"John.Smith\",\"oldPassword\":\"old123\",\"newPassword\":\"new12345\"}";

    @Test
    public void loginReturnsABearerToken() throws Exception {
        when(authenticationService.login("John.Smith", "secret")).thenReturn("token");
        when(jwtService.getExpiration()).thenReturn(Duration.ofHours(1));

        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content(LOGIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("token"))
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(3600));
    }

    @Test
    public void loginWithWrongCredentialsIsUnauthorized() throws Exception {
        when(authenticationService.login("John.Smith", "secret"))
                .thenThrow(new AuthenticationException("Invalid username or password."));

        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content(LOGIN))
                .andExpect(status().isUnauthorized());
    }

    @Test
    public void loginOfABlockedUserIsTooManyRequests() throws Exception {
        when(authenticationService.login("John.Smith", "secret"))
                .thenThrow(new UserBlockedException("User John.Smith is blocked."));

        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content(LOGIN))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.message").value("User John.Smith is blocked."));
    }

    @Test
    public void loginValidatesTheBody() throws Exception {
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"John.Smith\"}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(authenticationService);
    }

    @Test
    public void changingAnotherUsersPasswordIsForbidden() throws Exception {
        mvc.perform(put("/api/v1/auth/password").requestAttr(AuthenticationInterceptor.AUTHENTICATED_USERNAME, "Jane.Doe")
                        .contentType(MediaType.APPLICATION_JSON).content(CHANGE))
                .andExpect(status().isForbidden());
        verifyNoInteractions(userService);
    }

    @Test
    public void changePasswordReturnsOk() throws Exception {
        mvc.perform(put("/api/v1/auth/password").requestAttr(AuthenticationInterceptor.AUTHENTICATED_USERNAME, "John.Smith")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"John.Smith\",\"oldPassword\":\"old123\",\"newPassword\":\"new12345\"}"))
                .andExpect(status().isOk());

        verify(userService).changePassword("John.Smith", "old123", "new12345");
    }

    @Test
    public void changePasswordWithAWrongOldPasswordIsUnauthorized() throws Exception {
        doThrow(new AuthenticationException("Old password is incorrect."))
                .when(userService).changePassword("John.Smith", "wrong", "new12345");

        mvc.perform(put("/api/v1/auth/password").requestAttr(AuthenticationInterceptor.AUTHENTICATED_USERNAME, "John.Smith")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"John.Smith\",\"oldPassword\":\"wrong\",\"newPassword\":\"new12345\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Old password is incorrect."));
    }

    @Test
    public void changePasswordValidatesTheNewPassword() throws Exception {
        mvc.perform(put("/api/v1/auth/password").requestAttr(AuthenticationInterceptor.AUTHENTICATED_USERNAME, "John.Smith")
                        .contentType(MediaType.APPLICATION_JSON)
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
