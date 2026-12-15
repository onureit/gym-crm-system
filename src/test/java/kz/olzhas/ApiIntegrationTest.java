package kz.olzhas;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import kz.olzhas.dao.UserDao;
import kz.olzhas.web.filter.TransactionIdFilter;
import kz.olzhas.workload.ActionType;
import kz.olzhas.workload.TrainerWorkloadMessage;
import kz.olzhas.workload.WorkloadMessageProducer;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.actuate.observability.AutoConfigureObservability;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.junit4.SpringRunner;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.verify;

@RunWith(SpringRunner.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureObservability
@ActiveProfiles("test")
public class ApiIntegrationTest {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final HttpClient CLIENT = HttpClient.newHttpClient();
    private static final AtomicInteger SEQUENCE = new AtomicInteger();

    @Autowired
    private UserDao userDao;
    @MockBean
    private WorkloadMessageProducer workloadProducer;
    @LocalServerPort
    private int port;
    private String baseUrl;

    @Before
    public void setUp() {
        baseUrl = "http://localhost:" + port;
    }

    @Test
    public void healthIncludesTheCustomIndicators() throws Exception {
        JsonNode health = JSON.readTree(call("GET", "/actuator/health", null, null).body());

        assertEquals("UP", health.get("status").asText());
        assertEquals("UP", health.at("/components/trainingTypes/status").asText());
        assertEquals(3, health.at("/components/trainingTypes/details/count").asInt());
        assertEquals("UP", health.at("/components/databaseResponseTime/status").asText());
        assertEquals("UP", health.at("/components/memory/status").asText());
    }

    @Test
    public void customMetricsArePublishedForPrometheus() throws Exception {
        register("trainers", "{\"firstName\":\"Ike%s\",\"lastName\":\"Ma\",\"specializationId\":3}");

        String metrics = call("GET", "/actuator/prometheus", null, null).body();

        assertTrue(metrics.contains("gym_registrations_total{application=\"gym-crm\",role=\"trainer\"}"));
        assertTrue(metrics.contains("gym_authentication_attempts_total{application=\"gym-crm\",result=\"failure\"}"));
        assertTrue(metrics.contains("gym_user_status_changes_total{application=\"gym-crm\",status=\"activated\"}"));
    }

    @Test
    public void infoShowsTheEnvironment() throws Exception {
        JsonNode info = JSON.readTree(call("GET", "/actuator/info", null, null).body());

        assertEquals("test", info.at("/application/environment").asText());
    }

    @Test
    public void traineeAndTrainerWorkTogether() throws Exception {
        Account trainee = register("trainees", "{\"firstName\":\"Ann%s\",\"lastName\":\"Lee\",\"dateOfBirth\":\"1999-01-02\"}");
        Account trainer = register("trainers", "{\"firstName\":\"Bob%s\",\"lastName\":\"Ray\",\"specializationId\":1}");

        assertEquals(200, call("PUT", "/api/v1/trainees/" + trainee.username + "/trainers",
                "{\"trainerUsernames\":[\"" + trainer.username + "\"]}", trainee).statusCode());
        assertEquals(200, call("POST", "/api/v1/trainings", "{\"traineeUsername\":\"" + trainee.username
                + "\",\"trainerUsername\":\"" + trainer.username
                + "\",\"trainingName\":\"Yoga day\",\"trainingDate\":\"2026-12-10\",\"trainingDuration\":45}",
                trainee).statusCode());

        JsonNode profile = json(call("GET", "/api/v1/trainees/" + trainee.username, null, trainee));
        assertEquals("1999-01-02", profile.get("dateOfBirth").asText());
        assertEquals(trainer.username, profile.get("trainers").get(0).get("username").asText());

        JsonNode trainings = json(call("GET", "/api/v1/trainers/" + trainer.username
                + "/trainings?periodFrom=2026-12-01&periodTo=2026-12-31", null, trainer));
        assertEquals("Yoga day", trainings.get(0).get("trainingName").asText());
        assertEquals("YOGA", trainings.get(0).get("trainingType").asText());
        assertEquals(45, trainings.get(0).get("trainingDuration").asInt());

        TrainerWorkloadMessage added = new TrainerWorkloadMessage(trainer.username,
                trainer.username.substring(0, trainer.username.indexOf(".")), "Ray", true,
                LocalDate.of(2026, 12, 10), 45, ActionType.ADD);
        verify(workloadProducer).send(added);

        assertEquals(200, call("DELETE", "/api/v1/trainees/" + trainee.username, null, trainee).statusCode());
        verify(workloadProducer).send(new TrainerWorkloadMessage(added.trainerUsername(), added.trainerFirstName(),
                "Ray", true, added.trainingDate(), 45, ActionType.DELETE));
        assertEquals(0, json(call("GET", "/api/v1/trainers/" + trainer.username + "/trainings", null, trainer)).size());
    }

    @Test
    public void activationIsNotIdempotentAndBlocksDeactivatedUsers() throws Exception {
        Account trainer = register("trainers", "{\"firstName\":\"Cid%s\",\"lastName\":\"Fox\",\"specializationId\":2}");
        String status = "/api/v1/trainers/" + trainer.username + "/status";

        assertEquals(200, call("PATCH", status, "{\"isActive\":false}", trainer).statusCode());
        assertEquals(409, call("PATCH", status, "{\"isActive\":false}", trainer).statusCode());
        assertEquals(403, call("GET", "/api/v1/trainers/" + trainer.username, null, trainer).statusCode());
        assertEquals(200, call("PATCH", status, "{\"isActive\":true}", trainer).statusCode());
        assertEquals(200, call("GET", "/api/v1/trainers/" + trainer.username, null, trainer).statusCode());
    }

    @Test
    public void securityRulesAreEnforced() throws Exception {
        Account first = register("trainees", "{\"firstName\":\"Dan%s\",\"lastName\":\"Kim\"}");
        Account second = register("trainees", "{\"firstName\":\"Eve%s\",\"lastName\":\"Kim\"}");
        Account forged = new Account(first.username, first.password, "forged.token.value");

        assertEquals(401, call("GET", "/api/v1/training-types", null, null).statusCode());
        assertEquals(401, call("GET", "/api/v1/training-types", null, forged).statusCode());
        assertEquals(403, call("GET", "/api/v1/trainees/" + second.username, null, first).statusCode());
    }

    @Test
    public void passwordsAreStoredHashed() throws Exception {
        Account user = register("trainees", "{\"firstName\":\"Ida%s\",\"lastName\":\"Moss\"}");

        String stored = userDao.findByUsername(user.username).orElseThrow().getPassword();

        assertFalse(stored.contains(user.password));
        assertTrue(stored.startsWith("$2"));
    }

    @Test
    public void loginIssuesAWorkingToken() throws Exception {
        Account user = register("trainees", "{\"firstName\":\"Jon%s\",\"lastName\":\"Bell\"}");

        HttpResponse<String> response = login(user.username, user.password);
        JsonNode body = json(response);
        Account loggedIn = new Account(user.username, user.password, body.get("token").asText());

        assertEquals("Bearer", body.get("tokenType").asText());
        assertEquals(3600, body.get("expiresIn").asInt());
        assertEquals(200, call("GET", "/api/v1/trainees/" + user.username, null, loggedIn).statusCode());
        assertEquals(401, login(user.username, "wrong-password").statusCode());
    }

    @Test
    public void threeFailedLoginsBlockTheUser() throws Exception {
        Account user = register("trainees", "{\"firstName\":\"Kai%s\",\"lastName\":\"Long\"}");

        for (int i = 0; i < 3; i++) {
            assertEquals(401, login(user.username, "wrong-password").statusCode());
        }
        HttpResponse<String> blocked = login(user.username, user.password);

        assertEquals(429, blocked.statusCode());
        assertTrue(JSON.readTree(blocked.body()).get("message").asText().contains("5 minutes"));
    }

    @Test
    public void logoutRevokesTheToken() throws Exception {
        Account user = register("trainees", "{\"firstName\":\"Lea%s\",\"lastName\":\"Moon\"}");
        String profile = "/api/v1/trainees/" + user.username;

        assertEquals(200, call("GET", profile, null, user).statusCode());
        assertEquals(204, call("POST", "/api/v1/auth/logout", null, user).statusCode());
        assertEquals(401, call("GET", profile, null, user).statusCode());
        assertEquals(401, call("POST", "/api/v1/auth/logout", null, null).statusCode());
    }

    @Test
    public void passwordCanBeChanged() throws Exception {
        Account user = register("trainees", "{\"firstName\":\"Fay%s\",\"lastName\":\"Ng\"}");
        String change = "{\"username\":\"" + user.username + "\",\"oldPassword\":\"" + user.password
                + "\",\"newPassword\":\"brandNew99\"}";

        assertEquals(401, call("PUT", "/api/v1/auth/password", change, null).statusCode());
        assertEquals(200, call("PUT", "/api/v1/auth/password", change, user).statusCode());
        assertEquals(401, login(user.username, user.password).statusCode());
        assertEquals(200, login(user.username, "brandNew99").statusCode());
    }

    @Test
    public void corsAllowsOnlyTheConfiguredOrigins() throws Exception {
        HttpResponse<String> allowed = preflight("http://localhost:3000");
        HttpResponse<String> rejected = preflight("http://evil.example");

        assertEquals(200, allowed.statusCode());
        assertEquals("http://localhost:3000",
                allowed.headers().firstValue("Access-Control-Allow-Origin").orElseThrow());
        assertEquals(403, rejected.statusCode());
    }

    @Test
    public void oneSystemPersonCannotBeBothTraineeAndTrainer() throws Exception {
        String name = "Gus" + SEQUENCE.incrementAndGet();
        call("POST", "/api/v1/trainees", "{\"firstName\":\"" + name + "\",\"lastName\":\"Poe\"}", null);

        HttpResponse<String> response = call("POST", "/api/v1/trainers",
                "{\"firstName\":\"" + name + "\",\"lastName\":\"Poe\",\"specializationId\":1}", null);

        assertEquals(409, response.statusCode());
    }

    @Test
    public void trainingTypesComeFromTheConstantTable() throws Exception {
        Account user = register("trainees", "{\"firstName\":\"Hal%s\",\"lastName\":\"Orr\"}");

        JsonNode types = json(call("GET", "/api/v1/training-types", null, user));

        assertEquals(3, types.size());
        assertEquals("YOGA", types.get(0).get("trainingType").asText());
    }

    @Test
    public void everyResponseCarriesATransactionIdAndErrorsAreJson() throws Exception {
        Account user = register("trainees", "{\"firstName\":\"Mia%s\",\"lastName\":\"Nash\"}");
        HttpResponse<String> response = CLIENT.send(HttpRequest.newBuilder(URI.create(baseUrl + "/api/v1/unknown"))
                .header(TransactionIdFilter.HEADER, "client-tx-1")
                .header("Authorization", "Bearer " + user.token).build(), HttpResponse.BodyHandlers.ofString());

        assertEquals("client-tx-1", response.headers().firstValue(TransactionIdFilter.HEADER).orElseThrow());
        assertEquals(404, response.statusCode());
        assertEquals("client-tx-1", JSON.readTree(response.body()).get("transactionId").asText());
    }

    @Test
    public void swaggerDocumentsTheApi() throws Exception {
        HttpResponse<String> docs = call("GET", "/v3/api-docs", null, null);

        assertEquals(200, docs.statusCode());
        JsonNode paths = JSON.readTree(docs.body()).get("paths");
        assertTrue(paths.has("/api/v1/trainees/{username}/unassigned-trainers"));
        assertEquals(0, paths.get("/api/v1/trainees").get("post").get("security").size());
        assertEquals(0, paths.get("/api/v1/auth/login").get("post").get("security").size());
        assertEquals(200, call("GET", "/swagger-ui/index.html", null, null).statusCode());
    }

    private Account register(String role, String bodyTemplate) throws Exception {
        HttpResponse<String> response = call("POST", "/api/v1/" + role,
                String.format(bodyTemplate, SEQUENCE.incrementAndGet()), null);
        assertEquals(response.body(), 201, response.statusCode());
        JsonNode body = JSON.readTree(response.body());

        return new Account(body.get("username").asText(), body.get("password").asText(),
                body.get("token").asText());
    }

    private HttpResponse<String> call(String method, String path, String body, Account account)
            throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(baseUrl + path))
                .method(method, body == null
                        ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(body))
                .header("Content-Type", "application/json");
        if (account != null) {
            request.header("Authorization", "Bearer " + account.token);
        }

        return CLIENT.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> login(String username, String password) throws Exception {
        return call("POST", "/api/v1/auth/login",
                "{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}", null);
    }

    private HttpResponse<String> preflight(String origin) throws Exception {
        return CLIENT.send(HttpRequest.newBuilder(URI.create(baseUrl + "/api/v1/training-types"))
                .method("OPTIONS", HttpRequest.BodyPublishers.noBody())
                .header("Origin", origin)
                .header("Access-Control-Request-Method", "GET")
                .header("Access-Control-Request-Headers", "Authorization")
                .build(), HttpResponse.BodyHandlers.ofString());
    }

    private static JsonNode json(HttpResponse<String> response) throws Exception {
        assertEquals(response.body(), 200, response.statusCode());

        return JSON.readTree(response.body());
    }

    private record Account(String username, String password, String token) {
    }
}
