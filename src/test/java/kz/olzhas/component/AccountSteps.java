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
import java.time.LocalDate;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Registration, signing in and out, passwords and account status, for trainees and trainers alike. */
public class AccountSteps {
    private static final ObjectMapper JSON = new ObjectMapper();

    private final GymActions gym;
    private final ScenarioState state;

    public AccountSteps(GymActions gym, ScenarioState state) {
        this.gym = gym;
        this.state = state;
    }

    @Given("a registered trainee {string}")
    public void aRegisteredTrainee(String fullName) {
        state.remember(fullName, gym.registerSuccessfully(Role.TRAINEE, fullName, null));
    }

    @Given("a registered trainee {string} born on {date}")
    public void aRegisteredTraineeBornOn(String fullName, LocalDate dateOfBirth) {
        state.remember(fullName, gym.registerSuccessfully(Role.TRAINEE, fullName, dateOfBirth));
    }

    @Given("a registered trainer {string}")
    public void aRegisteredTrainer(String fullName) {
        state.remember(fullName, gym.registerSuccessfully(Role.TRAINER, fullName, null));
    }

    @Given("a registered trainee {string} who has deactivated their account")
    public void aDeactivatedTrainee(String fullName) {
        aRegisteredTrainee(fullName);
        hasDeactivatedTheirAccount(fullName);
    }

    @Given("a registered trainer {string} who has deactivated their account")
    public void aDeactivatedTrainer(String fullName) {
        aRegisteredTrainer(fullName);
        hasDeactivatedTheirAccount(fullName);
    }

    @Given("{string} has deactivated their account")
    public void hasDeactivatedTheirAccount(String fullName) {
        HttpResponse<String> response = gym.setStatus(state.account(fullName), false);
        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
    }

    @When("a trainee registers with:")
    public void aTraineeRegistersWith(Map<String, String> fields) {
        register(Role.TRAINEE, fields);
    }

    @When("a trainer registers with:")
    public void aTrainerRegistersWith(Map<String, String> fields) {
        register(Role.TRAINER, fields);
    }

    @Then("the registration returns a username starting with {string}, a {int}-character password and a token")
    public void theRegistrationReturns(String usernamePrefix, int passwordLength) {
        Account account = state.newAccount();

        assertThat(account.username()).matches(usernamePrefix.replace(".", "\\.") + "\\d*");
        assertThat(account.password()).hasSize(passwordLength);
        assertThat(account.token()).isNotBlank();
    }

    @Then("the new username differs from the username of {string}")
    public void theNewUsernameDiffers(String fullName) {
        assertThat(state.newAccount().username()).isNotEqualTo(state.account(fullName).username());
    }

    @Then("the new trainer's profile shows the specialization {string}")
    public void theNewTrainersProfileShowsTheSpecialization(String trainingType) {
        Account trainer = state.newAccount();
        HttpResponse<String> profile = gym.get(Role.TRAINER.path(trainer.username()), trainer.token());

        assertThat(ScenarioState.parse(profile.body()).at("/specialization/trainingType").asText())
                .isEqualTo(trainingType);
    }

    @When("{string} logs in with their password")
    public void logsInWithTheirPassword(String fullName) {
        Account account = state.account(fullName);
        state.setResponse(gym.login(account.username(), account.password()));
        if (state.response().statusCode() == 200) {
            state.remember(fullName, account.withToken(state.body().path("token").asText()));
        }
    }

    @When("{string} logs in with the password {string}")
    public void logsInWithThePassword(String fullName, String password) {
        state.setResponse(gym.login(state.account(fullName).username(), password));
    }

    @When("someone logs in as {string} with the password {string}")
    public void someoneLogsIn(String username, String password) {
        state.setResponse(gym.login(username, password));
    }

    @Given("{string} has entered a wrong password {int} times")
    public void hasEnteredAWrongPassword(String fullName, int attempts) {
        for (int attempt = 0; attempt < attempts; attempt++) {
            assertThat(gym.login(state.account(fullName).username(), "wrong-password").statusCode()).isEqualTo(401);
        }
    }

    @Then("a {string} token valid for {int} seconds is returned")
    public void aTokenIsReturned(String tokenType, int seconds) {
        JsonNode body = state.body();

        assertThat(body.path("tokenType").asText()).isEqualTo(tokenType);
        assertThat(body.path("expiresIn").asInt()).isEqualTo(seconds);
        assertThat(body.path("token").asText()).isNotBlank();
    }

    @Then("with the new token {string} can read their own trainee profile")
    @Then("with their token {string} can read their own trainee profile")
    public void canReadTheirOwnTraineeProfile(String fullName) {
        assertCanReadOwnProfile(state.account(fullName));
    }

    @Then("with their token {string} can read their own trainer profile")
    public void canReadTheirOwnTrainerProfile(String fullName) {
        assertCanReadOwnProfile(state.account(fullName));
    }

    @When("{string} logs out")
    public void logsOut(String fullName) {
        state.setResponse(gym.send("POST", GymActions.LOGOUT, null, state.account(fullName).token()));
    }

    @When("an anonymous user logs out")
    public void anAnonymousUserLogsOut() {
        state.setResponse(gym.send("POST", GymActions.LOGOUT, null, null));
    }

    @Then("the old token of {string} is rejected")
    public void theOldTokenIsRejected(String fullName) {
        Account account = state.account(fullName);

        assertThat(gym.get(account.role().path(account.username()), account.token()).statusCode()).isEqualTo(401);
    }

    @When("{string} changes their password to {string}")
    public void changesTheirPassword(String fullName, String newPassword) {
        Account account = state.account(fullName);
        state.setResponse(gym.changePassword(account.username(), account.password(), newPassword, account.token()));
    }

    @When("{string} changes their password to {string} giving the old password {string}")
    public void changesTheirPasswordGiving(String fullName, String newPassword, String oldPassword) {
        Account account = state.account(fullName);
        state.setResponse(gym.changePassword(account.username(), oldPassword, newPassword, account.token()));
    }

    @When("the password of {string} is changed to {string} without a token")
    public void thePasswordIsChangedWithoutAToken(String fullName, String newPassword) {
        Account account = state.account(fullName);
        state.setResponse(gym.changePassword(account.username(), account.password(), newPassword, null));
    }

    @When("{string} changes the password of {string} to {string}")
    public void changesThePasswordOfSomebodyElse(String caller, String fullName, String newPassword) {
        Account target = state.account(fullName);
        state.setResponse(gym.changePassword(target.username(), target.password(), newPassword,
                state.account(caller).token()));
    }

    @Then("{string} can log in with the password {string}")
    public void canLogInWithThePassword(String fullName, String password) {
        assertThat(gym.login(state.account(fullName).username(), password).statusCode()).isEqualTo(200);
    }

    @Then("{string} can no longer log in with the old password")
    @Then("{string} can no longer log in")
    public void canNoLongerLogIn(String fullName) {
        Account account = state.account(fullName);

        assertThat(gym.login(account.username(), account.password()).statusCode()).isEqualTo(401);
    }

    private void register(Role role, Map<String, String> fields) {
        ObjectNode body = JSON.createObjectNode();
        fields.forEach((field, value) -> {
            if (value != null && !value.isEmpty()) {
                body.set(field, JSON.valueToTree(typed(value)));
            }
        });
        state.setResponse(gym.register(role, body));
        if (state.response().statusCode() == 201) {
            state.setNewAccount(GymActions.account(role, state.response()));
        }
    }

    /** Table cells are text; numbers and booleans are sent with their JSON type. */
    static Object typed(String value) {
        if ("true".equals(value) || "false".equals(value)) {
            return Boolean.valueOf(value);
        }
        return value.matches("-?\\d+") ? (Object) Long.valueOf(value) : value;
    }

    private void assertCanReadOwnProfile(Account account) {
        HttpResponse<String> profile = gym.get(account.role().path(account.username()), account.token());

        assertThat(profile.statusCode()).as(profile.body()).isEqualTo(200);
    }
}
