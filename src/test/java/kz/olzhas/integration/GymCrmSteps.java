package kz.olzhas.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import io.cucumber.java.ParameterType;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

import kz.olzhas.integration.World.Account;

import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** What users do in Gym CRM; the workload service is expected to follow through Kafka. */
public class GymCrmSteps {
    private static final String TRAINEES = "/api/v1/trainees";
    private static final String TRAINERS = "/api/v1/trainers";

    private final SystemUnderTest system;
    private final World world;

    public GymCrmSteps(SystemUnderTest system, World world) {
        this.system = system;
        this.world = world;
    }

    @ParameterType("\\d{4}-\\d{2}-\\d{2}")
    public LocalDate date(String value) {
        return LocalDate.parse(value);
    }

    @Given("trainee {string} and trainer {string} are registered in Gym CRM")
    public void aTraineeAndATrainerAreRegistered(String trainee, String trainer) {
        register(TRAINEES, trainee);
        trainerIsRegistered(trainer);
    }

    @Given("trainer {string} is registered in Gym CRM")
    public void trainerIsRegistered(String trainer) {
        register(TRAINERS, trainer);
    }

    @Given("{string} has logged in to Gym CRM")
    public void hasLoggedIn(String fullName) {
        Account account = world.account(fullName);
        ObjectNode credentials = World.json().createObjectNode()
                .put("username", account.username()).put("password", account.password());
        HttpResponse<String> login = system.gymCrm("POST", "/api/v1/auth/login", credentials.toString(), null);
        assertThat(login.statusCode()).as(login.body()).isEqualTo(200);
        world.remember(fullName, account.withToken(World.parse(login.body()).path("token").asText()));
    }

    @When("{string} adds a {int}-minute training with {string} on {date} in Gym CRM")
    public void addsATraining(String trainee, int minutes, String trainer, LocalDate date) {
        Account caller = world.account(trainee);
        ObjectNode training = World.json().createObjectNode()
                .put("traineeUsername", caller.username())
                .put("trainerUsername", world.account(trainer).username())
                .put("trainingName", "Integration training")
                .put("trainingDate", date.toString())
                .put("trainingDuration", minutes);
        world.setGymResponse(system.gymCrm("POST", "/api/v1/trainings", training.toString(), caller.token()));
    }

    @When("{string} adds these trainings with {string} in Gym CRM:")
    @Given("{string} has added these trainings with {string} in Gym CRM:")
    public void addsTheseTrainings(String trainee, String trainer, List<Map<String, String>> trainings) {
        for (Map<String, String> training : trainings) {
            addsATraining(trainee, Integer.parseInt(training.get("trainingDuration")), trainer,
                    LocalDate.parse(training.get("trainingDate")));
            gymCrmAcceptsTheRequest(200);
        }
    }

    @When("{string} deletes their profile in Gym CRM")
    public void deletesTheirProfile(String fullName) {
        Account account = world.account(fullName);
        world.setGymResponse(system.gymCrm("DELETE", account.path() + "/" + account.username(), null,
                account.token()));
    }

    @Given("{string} has changed their last name to {string} in Gym CRM")
    public void hasChangedTheirLastName(String fullName, String lastName) {
        Account account = world.account(fullName);
        ObjectNode profile = World.json().createObjectNode()
                .put("firstName", fullName.split(" ")[0])
                .put("lastName", lastName)
                .put("isActive", true);
        HttpResponse<String> response = system.gymCrm("PUT", account.path() + "/" + account.username(),
                profile.toString(), account.token());
        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
    }

    @Given("{string} has deactivated their account in Gym CRM")
    public void hasDeactivatedTheirAccount(String fullName) {
        Account account = world.account(fullName);
        HttpResponse<String> response = system.gymCrm("PATCH", account.path() + "/" + account.username() + "/status",
                "{\"isActive\":false}", account.token());
        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
    }

    @Then("Gym CRM accepts the request with status {int}")
    @Then("Gym CRM rejects the request with status {int}")
    public void gymCrmAcceptsTheRequest(int status) {
        assertThat(world.gymResponse().statusCode()).as(world.gymResponse().body()).isEqualTo(status);
    }

    private void register(String path, String fullName) {
        String[] name = fullName.split(" ", 2);
        ObjectNode body = World.json().createObjectNode().put("firstName", name[0]).put("lastName", name[1]);
        if (TRAINERS.equals(path)) {
            body.put("specializationId", 1);
        }
        HttpResponse<String> response = system.gymCrm("POST", path, body.toString(), null);
        assertThat(response.statusCode()).as(response.body()).isEqualTo(201);
        JsonNode registered = World.parse(response.body());
        world.remember(fullName, new Account(path, registered.path("username").asText(),
                registered.path("password").asText(), registered.path("token").asText()));
    }
}
