package kz.olzhas.web.controller;

import kz.olzhas.TestData;
import kz.olzhas.TestTypes;
import kz.olzhas.model.Trainee;
import kz.olzhas.model.Trainer;
import kz.olzhas.service.TrainerService;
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
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@RunWith(MockitoJUnitRunner.StrictStubs.class)
public class TrainerControllerTest {
    private static final String URL = "/api/v1/trainers/Jane.Doe";

    @Mock private TrainerService trainerService;
    @Mock private TrainingService trainingService;
    @Mock private JwtService jwtService;
    private MockMvc mvc;
    private Trainer trainer;
    private Trainee trainee;

    @Before
    public void setUp() {
        mvc = MockMvcFactory.standalone(new TrainerController(trainerService, trainingService,
                new ResponseMapper(), jwtService));
        trainer = TestData.trainer("Jane", "Doe", TestTypes.YOGA);
        trainee = TestData.trainee("John", "Smith");
    }

    @Test
    public void registerReturnsCreatedWithTheGeneratedCredentials() throws Exception {
        when(trainerService.create("Jane", "Doe", 1L))
                .thenReturn(new Registration<>(trainer, TestData.PASSWORD));
        when(jwtService.generateToken("Jane.Doe")).thenReturn("token");

        mvc.perform(post("/api/v1/trainers").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"Jane\",\"lastName\":\"Doe\",\"specializationId\":1}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith(URL)))
                .andExpect(jsonPath("$.username").value("Jane.Doe"))
                .andExpect(jsonPath("$.password").value(TestData.PASSWORD))
                .andExpect(jsonPath("$.token").value("token"));
    }

    @Test
    public void registerRequiresTheSpecialization() throws Exception {
        mvc.perform(post("/api/v1/trainers").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"Jane\",\"lastName\":\"Doe\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("specializationId must not be null"));
        verifyNoInteractions(trainerService);
    }

    @Test
    public void getProfileReturnsTheTrainerWithTrainees() throws Exception {
        trainee.addTrainer(trainer);
        when(trainerService.getByUsername("Jane.Doe")).thenReturn(trainer);

        mvc.perform(get(URL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("Jane"))
                .andExpect(jsonPath("$.specialization.trainingType").value("YOGA"))
                .andExpect(jsonPath("$.isActive").value(true))
                .andExpect(jsonPath("$.trainees[0].username").value("John.Smith"))
                .andExpect(jsonPath("$.trainees[0].lastName").value("Smith"));
    }

    @Test
    public void updateProfileIgnoresTheReadOnlySpecialization() throws Exception {
        when(trainerService.update("Jane.Doe", "Janet", "Doe", true)).thenReturn(trainer);

        mvc.perform(put(URL).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"Janet\",\"lastName\":\"Doe\",\"specializationId\":3,\"isActive\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.specialization.trainingType").value("YOGA"));
    }

    @Test
    public void changeStatusReturnsOk() throws Exception {
        mvc.perform(patch(URL + "/status").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"isActive\":false}"))
                .andExpect(status().isOk());

        verify(trainerService).changeActiveStatus("Jane.Doe", false);
    }

    @Test
    public void changeStatusRequiresIsActive() throws Exception {
        mvc.perform(patch(URL + "/status").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(trainerService);
    }

    @Test
    public void trainingsAreFilteredByTheQueryParameters() throws Exception {
        when(trainingService.getTrainerTrainings("Jane.Doe", null, LocalDate.of(2026, 12, 31), "John"))
                .thenReturn(List.of(TestData.training(trainee, trainer, "Morning yoga")));

        mvc.perform(get(URL + "/trainings").param("periodTo", "2026-12-31").param("traineeName", "John"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].trainingName").value("Morning yoga"))
                .andExpect(jsonPath("$[0].traineeName").value("John Smith"));
    }
}
