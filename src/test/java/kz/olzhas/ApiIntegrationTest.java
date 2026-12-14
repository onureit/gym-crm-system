package kz.olzhas;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import kz.olzhas.config.AppConfig;
import kz.olzhas.config.EmbeddedServer;
import kz.olzhas.config.WebConfig;
import kz.olzhas.web.filter.TransactionIdFilter;

import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * Runs the whole application (both Spring configurations, filters, interceptor, Swagger) in the
 * embedded Tomcat on a free port, against an in-memory H2 database, and calls it over HTTP.
 * Every test registers its own users, so the tests do not depend on each other.
 */
public class ApiIntegrationTest {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final HttpClient CLIENT = HttpClient.newHttpClient();
    private static final AtomicInteger SEQUENCE = new AtomicInteger();
    private static EmbeddedServer server;
    private static String baseUrl;

    @BeforeClass
    public static void startServer() throws Exception {
        server = new EmbeddedServer(0, AppConfig.class, WebConfig.class);
        server.start();
        baseUrl = "http://localhost:" + server.getPort();
    }

    @AfterClass
    public static void stopServer() throws Exception {
        server.stop();
    }

    @Test
    public void traineeAndTrainerWorkTogether() throws Exception {
        Credentials trainee = register("trainees", "{\"firstName\":\"Ann%s\",\"lastName\":\"Lee\",\"dateOfBirth\":\"1999-01-02\"}");
        Credentials trainer = register("trainers", "{\"firstName\":\"Bob%s\",\"lastName\":\"Ray\",\"specializationId\":1}");

        assertEquals(200, call("GET", "/api/v1/auth/login", null, trainee).statusCode());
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

        assertEquals(200, call("DELETE", "/api/v1/trainees/" + trainee.username, null, trainee).statusCode());
        assertEquals(0, json(call("GET", "/api/v1/trainers/" + trainer.username + "/trainings", null, trainer)).size());
    }

    @Test
    public void activationIsNotIdempotentAndBlocksDeactivatedUsers() throws Exception {
        Credentials trainer = register("trainers", "{\"firstName\":\"Cid%s\",\"lastName\":\"Fox\",\"specializationId\":2}");
        String status = "/api/v1/trainers/" + trainer.username + "/status";

        assertEquals(200, call("PATCH", status, "{\"isActive\":false}", trainer).statusCode());
        assertEquals(409, call("PATCH", status, "{\"isActive\":false}", trainer).statusCode());
        assertEquals(403, call("GET", "/api/v1/trainers/" + trainer.username, null, trainer).statusCode());
        assertEquals(200, call("PATCH", status, "{\"isActive\":true}", trainer).statusCode());
        assertEquals(200, call("GET", "/api/v1/trainers/" + trainer.username, null, trainer).statusCode());
    }

    @Test
    public void securityRulesAreEnforced() throws Exception {
        Credentials first = register("trainees", "{\"firstName\":\"Dan%s\",\"lastName\":\"Kim\"}");
        Credentials second = register("trainees", "{\"firstName\":\"Eve%s\",\"lastName\":\"Kim\"}");
        Credentials wrong = new Credentials(first.username, "wrong-password");

        assertEquals(401, call("GET", "/api/v1/training-types", null, null).statusCode());
        assertEquals(401, call("GET", "/api/v1/auth/login", null, wrong).statusCode());
        assertEquals(403, call("GET", "/api/v1/trainees/" + second.username, null, first).statusCode());
    }

    @Test
    public void passwordCanBeChanged() throws Exception {
        Credentials user = register("trainees", "{\"firstName\":\"Fay%s\",\"lastName\":\"Ng\"}");

        assertEquals(200, call("PUT", "/api/v1/auth/password", "{\"username\":\"" + user.username
                + "\",\"oldPassword\":\"" + user.password + "\",\"newPassword\":\"brandNew99\"}", null).statusCode());
        assertEquals(401, call("GET", "/api/v1/auth/login", null, user).statusCode());
        assertEquals(200, call("GET", "/api/v1/auth/login", null,
                new Credentials(user.username, "brandNew99")).statusCode());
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
        Credentials user = register("trainees", "{\"firstName\":\"Hal%s\",\"lastName\":\"Orr\"}");

        JsonNode types = json(call("GET", "/api/v1/training-types", null, user));

        assertEquals(3, types.size());
        assertEquals("YOGA", types.get(0).get("trainingType").asText());
    }

    @Test
    public void everyResponseCarriesATransactionIdAndErrorsAreJson() throws Exception {
        HttpResponse<String> response = CLIENT.send(HttpRequest.newBuilder(URI.create(baseUrl + "/api/v1/unknown"))
                .header(TransactionIdFilter.HEADER, "client-tx-1").build(), HttpResponse.BodyHandlers.ofString());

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
        assertEquals(200, call("GET", "/swagger-ui/index.html", null, null).statusCode());
    }

    private Credentials register(String role, String bodyTemplate) throws Exception {
        HttpResponse<String> response = call("POST", "/api/v1/" + role,
                String.format(bodyTemplate, SEQUENCE.incrementAndGet()), null);
        assertEquals(response.body(), 201, response.statusCode());
        JsonNode body = JSON.readTree(response.body());

        return new Credentials(body.get("username").asText(), body.get("password").asText());
    }

    private HttpResponse<String> call(String method, String path, String body, Credentials credentials)
            throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(baseUrl + path))
                .method(method, body == null
                        ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(body))
                .header("Content-Type", "application/json");
        if (credentials != null) {
            String token = credentials.username + ":" + credentials.password;
            request.header("Authorization", "Basic "
                    + Base64.getEncoder().encodeToString(token.getBytes(StandardCharsets.UTF_8)));
        }

        return CLIENT.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    private static JsonNode json(HttpResponse<String> response) throws Exception {
        assertEquals(response.body(), 200, response.statusCode());

        return JSON.readTree(response.body());
    }

    private record Credentials(String username, String password) {
    }
}
