package kz.olzhas.component;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import kz.olzhas.component.ScenarioState.Account;
import kz.olzhas.component.ScenarioState.Role;

import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** The requests the scenarios make, written once; the step classes decide what to send and what to expect. */
public class GymActions {
    public static final String LOGIN = "/api/v1/auth/login";
    public static final String LOGOUT = "/api/v1/auth/logout";
    public static final String PASSWORD = "/api/v1/auth/password";
    public static final String TRAINING_TYPES = "/api/v1/training-types";
    public static final String TRAININGS = "/api/v1/trainings";
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final long YOGA = 1;

    private final GymApiClient api;

    GymActions(GymApiClient api) {
        this.api = api;
    }

    public HttpResponse<String> register(Role role, ObjectNode body) {
        return api.send("POST", role.path("").replaceAll("/$", ""), body.toString(), null);
    }

    /** Registers a trainee or a trainer (specialised in yoga) and fails the scenario if that is refused. */
    public Account registerSuccessfully(Role role, String fullName, LocalDate dateOfBirth) {
        String[] name = fullName.split(" ", 2);
        ObjectNode body = JSON.createObjectNode().put("firstName", name[0]).put("lastName", name[1]);
        if (dateOfBirth != null) {
            body.put("dateOfBirth", dateOfBirth.toString());
        }
        if (role == Role.TRAINER) {
            body.put("specializationId", YOGA);
        }
        HttpResponse<String> response = register(role, body);
        assertThat(response.statusCode()).as(response.body()).isEqualTo(201);

        return account(role, response);
    }

    public static Account account(Role role, HttpResponse<String> registration) {
        JsonNode body = ScenarioState.parse(registration.body());

        return new Account(role, body.path("username").asText(), body.path("password").asText(),
                body.path("token").asText());
    }

    public HttpResponse<String> login(String username, String password) {
        ObjectNode body = JSON.createObjectNode().put("username", username).put("password", password);

        return api.send("POST", LOGIN, body.toString(), null);
    }

    public HttpResponse<String> changePassword(String username, String oldPassword, String newPassword,
            String token) {
        ObjectNode body = JSON.createObjectNode().put("username", username).put("oldPassword", oldPassword)
                .put("newPassword", newPassword);

        return api.send("PUT", PASSWORD, body.toString(), token);
    }

    public HttpResponse<String> setStatus(Account account, boolean active) {
        return api.send("PATCH", account.role().path(account.username()) + "/status",
                JSON.createObjectNode().put("isActive", active).toString(), account.token());
    }

    public HttpResponse<String> chooseTrainers(Account trainee, List<String> trainerUsernames) {
        ObjectNode body = JSON.createObjectNode();
        trainerUsernames.forEach(body.putArray("trainerUsernames")::add);

        return api.send("PUT", Role.TRAINEE.path(trainee.username()) + "/trainers", body.toString(),
                trainee.token());
    }

    public HttpResponse<String> addTraining(Account caller, ObjectNode training, String transactionId) {
        return api.send("POST", TRAININGS, training.toString(), caller.token(), transactionId);
    }

    public static ObjectNode training(String traineeUsername, String trainerUsername, String name, LocalDate date,
            int minutes) {
        return JSON.createObjectNode()
                .put("traineeUsername", traineeUsername)
                .put("trainerUsername", trainerUsername)
                .put("trainingName", name)
                .put("trainingDate", date.toString())
                .put("trainingDuration", minutes);
    }

    public HttpResponse<String> get(String path, String token) {
        return api.send("GET", path, null, token);
    }

    public HttpResponse<String> send(String method, String path, String body, String token) {
        return api.send(method, path, body, token);
    }
}
