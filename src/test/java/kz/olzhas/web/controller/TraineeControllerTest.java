package kz.olzhas.web.controller;

import kz.olzhas.TestData;
import kz.olzhas.TestTypes;
import kz.olzhas.exceptions.ConflictException;
import kz.olzhas.model.Trainee;
import kz.olzhas.model.Trainer;
import kz.olzhas.service.TraineeService;
import kz.olzhas.service.Registration;
import kz.olzhas.service.TrainingService;
import kz.olzhas.web.mapper.ResponseMapper;
import kz.olzhas.web.security.JwtService;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.List;

import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@RunWith(MockitoJUnitRunner.StrictStubs.class)
public class TraineeControllerTest {
    private static final String URL = "/api/v1/trainees/John.Smith";

    @Mock private TraineeService traineeService;
    @Mock private TrainingService trainingService;
    @Mock private JwtService jwtService;
    private MockMvc mvc;
    private Trainee trainee;
    private Trainer trainer;

    @Before
    public void setUp() {
        mvc = MockMvcFactory.standalone(new TraineeController(traineeService, trainingService,
                new ResponseMapper(), jwtService));
        trainee = TestData.trainee("John", "Smith");
        trainer = TestData.trainer("Jane", "Doe", TestTypes.YOGA);
    }

    @Test
    public void registerReturnsCreatedWithTheGeneratedCredentials() throws Exception {
        when(traineeService.create("John", "Smith", LocalDate.of(1995, 4, 15), null))
                .thenReturn(new Registration<>(trainee, TestData.PASSWORD));
        when(jwtService.generateToken("John.Smith")).thenReturn("token");

        mvc.perform(post("/api/v1/trainees").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"John\",\"lastName\":\"Smith\",\"dateOfBirth\":\"1995-04-15\"}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith(URL)))
                .andExpect(jsonPath("$.username").value("John.Smith"))
                .andExpect(jsonPath("$.password").value(TestData.PASSWORD))
                .andExpect(jsonPath("$.token").value("token"));
    }

    @Test
    public void registerValidatesRequiredFields() throws Exception {
        mvc.perform(post("/api/v1/trainees").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"lastName\":\"Smith\",\"dateOfBirth\":\"2999-01-01\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(
                        "dateOfBirth must be a date in the past or in the present; firstName must not be blank"));
        verifyNoInteractions(traineeService);
    }

    @Test
    public void getProfileReturnsTheTraineeWithTrainers() throws Exception {
        trainee.addTrainer(trainer);
        when(traineeService.getByUsername("John.Smith")).thenReturn(trainee);

        mvc.perform(get(URL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("John"))
                .andExpect(jsonPath("$.dateOfBirth").value("1995-04-15"))
                .andExpect(jsonPath("$.isActive").value(true))
                .andExpect(jsonPath("$.trainers", hasSize(1)))
                .andExpect(jsonPath("$.trainers[0].username").value("Jane.Doe"))
                .andExpect(jsonPath("$.trainers[0].specialization.trainingType").value("YOGA"));
    }

    @Test
    public void updateProfilePassesEveryField() throws Exception {
        when(traineeService.update("John.Smith", "Johnny", "Smith", null, "New street", false))
                .thenReturn(trainee);

        mvc.perform(put(URL).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"Johnny\",\"lastName\":\"Smith\",\"address\":\"New street\",\"isActive\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("John.Smith"));
    }

    @Test
    public void updateProfileRequiresIsActive() throws Exception {
        mvc.perform(put(URL).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"Johnny\",\"lastName\":\"Smith\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("isActive must not be null"));
        verifyNoInteractions(traineeService);
    }

    @Test
    public void deleteReturnsOk() throws Exception {
        mvc.perform(delete(URL)).andExpect(status().isOk());

        verify(traineeService).delete("John.Smith");
    }

    @Test
    public void changeStatusReturnsOk() throws Exception {
        mvc.perform(patch(URL + "/status").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"isActive\":false}"))
                .andExpect(status().isOk());

        verify(traineeService).changeActiveStatus("John.Smith", false);
    }

    @Test
    public void changeStatusToTheCurrentStateIsAConflict() throws Exception {
        doThrow(new ConflictException("User John.Smith is already inactive."))
                .when(traineeService).changeActiveStatus("John.Smith", false);

        mvc.perform(patch(URL + "/status").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"isActive\":false}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("User John.Smith is already inactive."));
    }

    @Test
    public void unassignedTrainersAreListed() throws Exception {
        when(traineeService.getUnassignedActiveTrainers("John.Smith")).thenReturn(List.of(trainer));

        mvc.perform(get(URL + "/unassigned-trainers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].username").value("Jane.Doe"))
                .andExpect(jsonPath("$[0].firstName").value("Jane"))
                .andExpect(jsonPath("$[0].specialization.id").value(1));
    }

    @Test
    public void updateTrainersReturnsTheNewList() throws Exception {
        when(traineeService.updateTrainers("John.Smith", List.of("Jane.Doe"))).thenReturn(List.of(trainer));

        mvc.perform(put(URL + "/trainers").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"trainerUsernames\":[\"Jane.Doe\"]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].username").value("Jane.Doe"));
    }

    @Test
    public void updateTrainersRequiresTheList() throws Exception {
        mvc.perform(put(URL + "/trainers").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(traineeService);
    }

    @Test
    public void trainingsAreFilteredByTheQueryParameters() throws Exception {
        when(trainingService.getTraineeTrainings("John.Smith", LocalDate.of(2026, 1, 1), null,
                "Jane Doe", "YOGA")).thenReturn(List.of(TestData.training(trainee, trainer, "Morning yoga")));

        mvc.perform(get(URL + "/trainings").param("periodFrom", "2026-01-01")
                        .param("trainerName", "Jane Doe").param("trainingType", "YOGA"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].trainingName").value("Morning yoga"))
                .andExpect(jsonPath("$[0].trainingDate").value("2026-01-10"))
                .andExpect(jsonPath("$[0].trainingType").value("YOGA"))
                .andExpect(jsonPath("$[0].trainingDuration").value(60))
                .andExpect(jsonPath("$[0].trainerName").value("Jane Doe"));
    }

    @Test
    public void trainingsRejectAMalformedDate() throws Exception {
        mvc.perform(get(URL + "/trainings").param("periodFrom", "yesterday"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Parameter 'periodFrom' has an invalid value."));
        verifyNoInteractions(trainingService);
    }

    @Test
    public void registerRejectsAnUnreadableBody() throws Exception {
        mvc.perform(post("/api/v1/trainees").contentType(MediaType.APPLICATION_JSON).content("{oops"))
                .andExpect(status().isBadRequest());
        verify(traineeService, org.mockito.Mockito.never()).create(any(), any(), any(), any());
    }
}
