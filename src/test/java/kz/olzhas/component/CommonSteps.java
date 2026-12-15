package kz.olzhas.component;

import com.fasterxml.jackson.databind.JsonNode;

import io.cucumber.java.ParameterType;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

import kz.olzhas.support.ForeignTokens;

import java.time.LocalDate;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

public class CommonSteps {
    private final GymActions gym;
    private final ScenarioState state;

    public CommonSteps(GymActions gym, ScenarioState state) {
        this.gym = gym;
        this.state = state;
    }

    @ParameterType("\\d{4}-\\d{2}-\\d{2}")
    public LocalDate date(String value) {
        return LocalDate.parse(value);
    }

    @ParameterType("no token|a malformed token|a token signed with another key")
    public String token(String kind) {
        return ForeignTokens.describedAs(kind, "Ann.Lee");
    }

    @When("an anonymous user requests the training types with {token}")
    public void anAnonymousUserRequestsTheTrainingTypes(String token) {
        state.setResponse(gym.get(GymActions.TRAINING_TYPES, token));
    }

    @Then("the response status is {int}")
    public void theResponseStatusIs(int status) {
        assertThat(state.response().statusCode()).as(state.response().body()).isEqualTo(status);
    }

    @Then("the error message is {string}")
    public void theErrorMessageIs(String message) {
        assertThat(state.body().path("message").asText()).isEqualTo(message);
    }

    @Then("the error message contains {string}")
    public void theErrorMessageContains(String text) {
        assertThat(state.body().path("message").asText()).contains(text);
    }

    /** Keys are JSON paths inside the response, e.g. {@code specialization/trainingType}. */
    @Then("the profile shows:")
    public void theProfileShows(Map<String, String> expected) {
        JsonNode profile = state.body();
        expected.forEach((path, value) ->
                assertThat(profile.at("/" + path).asText()).as(path).isEqualTo(value));
    }
}
