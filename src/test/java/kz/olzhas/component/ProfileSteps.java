package kz.olzhas.component;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

import kz.olzhas.component.ScenarioState.Account;
import kz.olzhas.component.ScenarioState.Role;

import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Trainee and trainer profiles, the trainers a trainee chooses and the training types. */
public class ProfileSteps {
    private static final ObjectMapper JSON = new ObjectMapper();

    private final GymActions gym;
    private final ScenarioState state;
    private final AccountSteps accounts;

    public ProfileSteps(GymActions gym, ScenarioState state, AccountSteps accounts) {
        this.gym = gym;
        this.state = state;
        this.accounts = accounts;
    }

    @Given("a registered trainee {string} who chose the trainer {string}")
    public void aTraineeWhoChoseTheTrainer(String trainee, String trainer) {
        accounts.aRegisteredTrainee(trainee);
        HttpResponse<String> response = gym.chooseTrainers(state.account(trainee),
                List.of(state.account(trainer).username()));
        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
    }

    @When("{string} reads the trainee profile of {string}")
    @When("{string} reads the trainer profile of {string}")
    public void readsTheProfileOf(String caller, String owner) {
        Account target = state.account(owner);
        state.setResponse(gym.get(target.role().path(target.username()), state.account(caller).token()));
    }

    @When("{string} updates their trainee profile with:")
    @When("{string} updates their trainer profile with:")
    public void updatesTheirProfileWith(String fullName, Map<String, String> fields) {
        Account account = state.account(fullName);
        ObjectNode body = JSON.createObjectNode();
        fields.forEach((field, value) -> body.set(field, JSON.valueToTree(AccountSteps.typed(value))));
        state.setResponse(gym.send("PUT", account.role().path(account.username()), body.toString(),
                account.token()));
    }

    @When("{string} sets their trainee status to {string}")
    @When("{string} sets their trainer status to {string}")
    public void setsTheirStatusTo(String fullName, String status) {
        state.setResponse(gym.setStatus(state.account(fullName), "active".equals(status)));
    }

    @When("{string} deletes the trainee profile of {string}")
    public void deletesTheTraineeProfileOf(String caller, String owner) {
        state.setResponse(gym.send("DELETE", Role.TRAINEE.path(state.account(owner).username()), null,
                state.account(caller).token()));
    }

    @When("{string} chooses the trainer {string}")
    public void choosesTheTrainer(String trainee, String trainer) {
        choosesTheTrainerWithUsername(trainee, state.account(trainer).username());
    }

    @When("{string} chooses the trainer with username {string}")
    public void choosesTheTrainerWithUsername(String trainee, String trainerUsername) {
        state.setResponse(gym.chooseTrainers(state.account(trainee), List.of(trainerUsername)));
    }

    @Then("the trainee profile of {string} lists the trainer {string}")
    public void theTraineeProfileListsTheTrainer(String trainee, String trainer) {
        Account account = state.account(trainee);
        JsonNode profile = ScenarioState.parse(gym.get(account.role().path(account.username()), account.token())
                .body());

        assertThat(usernames(profile.path("trainers"))).contains(state.account(trainer).username());
    }

    @Then("the trainer profile lists the trainee {string}")
    public void theTrainerProfileListsTheTrainee(String trainee) {
        assertThat(usernames(state.body().path("trainees"))).contains(state.account(trainee).username());
    }

    @When("{string} requests the unassigned trainers")
    public void requestsTheUnassignedTrainers(String trainee) {
        Account account = state.account(trainee);
        state.setResponse(gym.get(account.role().path(account.username()) + "/unassigned-trainers",
                account.token()));
    }

    @Then("{string} is among the unassigned trainers")
    public void isAmongTheUnassignedTrainers(String trainer) {
        assertThat(usernames(state.body())).contains(state.account(trainer).username());
    }

    @Then("{string} is not among the unassigned trainers")
    public void isNotAmongTheUnassignedTrainers(String trainer) {
        assertThat(usernames(state.body())).doesNotContain(state.account(trainer).username());
    }

    @Then("{string} is not among the unassigned trainers of {string}")
    public void isNotAmongTheUnassignedTrainersOf(String trainer, String trainee) {
        requestsTheUnassignedTrainers(trainee);
        isNotAmongTheUnassignedTrainers(trainer);
    }

    @When("{string} requests the training types")
    public void requestsTheTrainingTypes(String fullName) {
        state.setResponse(gym.get(GymActions.TRAINING_TYPES, state.account(fullName).token()));
    }

    @Then("the training types are:")
    public void theTrainingTypesAre(List<Map<String, String>> expected) {
        List<Map<String, String>> actual = new ArrayList<>();
        state.body().forEach(type -> actual.add(Map.of("id", type.path("id").asText(),
                "trainingType", type.path("trainingType").asText())));

        assertThat(actual).containsExactlyElementsOf(expected);
    }

    private static List<String> usernames(JsonNode people) {
        List<String> usernames = new ArrayList<>();
        people.forEach(person -> usernames.add(person.path("username").asText()));

        return usernames;
    }
}
