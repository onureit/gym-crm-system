package kz.olzhas.component;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.net.http.HttpResponse;
import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * What one scenario has done so far; a new instance is created for every scenario. People are referred to in the
 * feature files by their full name ("Ann Lee"); their generated usernames and passwords are kept here.
 */
public class ScenarioState {
    private static final ObjectMapper JSON = new ObjectMapper();

    private final Map<String, Account> accounts = new HashMap<>();
    private HttpResponse<String> response;
    private Account newAccount;

    public void remember(String fullName, Account account) {
        accounts.put(fullName, account);
    }

    public Account account(String fullName) {
        Account account = accounts.get(fullName);
        assertThat(account).as("%s was registered in this scenario", fullName).isNotNull();

        return account;
    }

    /** The account created by the last registration request of the scenario. */
    public void setNewAccount(Account account) {
        newAccount = account;
    }

    public Account newAccount() {
        assertThat(newAccount).as("someone registered in this scenario").isNotNull();

        return newAccount;
    }

    public void setResponse(HttpResponse<String> response) {
        this.response = response;
    }

    public HttpResponse<String> response() {
        assertThat(response).as("a request was sent in this scenario").isNotNull();

        return response;
    }

    public JsonNode body() {
        return parse(response().body());
    }

    public static JsonNode parse(String json) {
        try {
            return JSON.readTree(json);
        } catch (JsonProcessingException e) {
            throw new AssertionError("Not JSON: " + json, e);
        }
    }

    /** A registered user; the token is the latest one the user received. */
    public record Account(Role role, String username, String password, String token) {

        public Account withPassword(String newPassword) {
            return new Account(role, username, newPassword, token);
        }

        public Account withToken(String newToken) {
            return new Account(role, username, password, newToken);
        }
    }

    /** Both roles have the same endpoints under their own path. */
    public enum Role {
        TRAINEE("/api/v1/trainees/"),
        TRAINER("/api/v1/trainers/");

        private final String path;

        Role(String path) {
            this.path = path;
        }

        public String path(String username) {
            return path + username;
        }
    }
}
