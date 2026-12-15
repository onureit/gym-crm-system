package kz.olzhas.integration;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.net.http.HttpResponse;
import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * What one scenario has done so far; PicoContainer creates a new instance for every scenario. People are referred
 * to by their full name in the feature files; their Gym CRM usernames, passwords and tokens are kept here.
 */
public class World {
    private static final ObjectMapper JSON = new ObjectMapper();

    private final Map<String, Account> accounts = new HashMap<>();
    private HttpResponse<String> gymResponse;
    private HttpResponse<String> workloadResponse;
    private JsonNode document;

    public void remember(String fullName, Account account) {
        accounts.put(fullName, account);
    }

    public Account account(String fullName) {
        Account account = accounts.get(fullName);
        assertThat(account).as("%s was registered in this scenario", fullName).isNotNull();

        return account;
    }

    public HttpResponse<String> gymResponse() {
        assertThat(gymResponse).as("a request was sent to Gym CRM").isNotNull();

        return gymResponse;
    }

    public void setGymResponse(HttpResponse<String> response) {
        gymResponse = response;
    }

    public HttpResponse<String> workloadResponse() {
        assertThat(workloadResponse).as("a request was sent to the workload service").isNotNull();

        return workloadResponse;
    }

    public void setWorkloadResponse(HttpResponse<String> response) {
        workloadResponse = response;
    }

    /** The last JSON document read in the scenario (Eureka registry, health report). */
    public JsonNode document() {
        assertThat(document).as("a document was read").isNotNull();

        return document;
    }

    public void setDocument(JsonNode document) {
        this.document = document;
    }

    public static JsonNode parse(String json) {
        try {
            return JSON.readTree(json);
        } catch (JsonProcessingException e) {
            throw new AssertionError("Not JSON: " + json, e);
        }
    }

    public static ObjectMapper json() {
        return JSON;
    }

    public record Account(String path, String username, String password, String token) {

        public Account withToken(String newToken) {
            return new Account(path, username, password, newToken);
        }
    }
}
