package kz.olzhas.component;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import io.cucumber.datatable.DataTable;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

import kz.olzhas.component.ScenarioState.Account;
import kz.olzhas.component.ScenarioState.Role;
import kz.olzhas.workload.WorkloadMessageHeaders;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.header.Header;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/** Adding and listing trainings, and the workload events Gym CRM publishes for the trainer workload service. */
public class TrainingSteps {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String MISSING = "(missing)";
    private static final LocalDate DEFAULT_DATE = LocalDate.of(2026, 12, 20);

    private final GymActions gym;
    private final ScenarioState state;
    private final WorkloadEventRecorder workloadEvents;

    public TrainingSteps(GymActions gym, ScenarioState state, WorkloadEventRecorder workloadEvents) {
        this.gym = gym;
        this.state = state;
        this.workloadEvents = workloadEvents;
    }

    @When("{string} adds the training {string} with {string} on {date} lasting {int} minutes")
    public void aTraineeAddsATraining(String trainee, String name, String trainer, LocalDate date, int minutes) {
        add(trainee, trainee, trainer, name, date, minutes, null);
    }

    @When("{string} adds the training {string} for {string} on {date} lasting {int} minutes")
    public void aTrainerAddsATraining(String trainer, String name, String trainee, LocalDate date, int minutes) {
        add(trainer, trainee, trainer, name, date, minutes, null);
    }

    @When("{string} adds the training {string} for {string} with {string}")
    public void somebodyElseAddsATraining(String caller, String name, String trainee, String trainer) {
        add(caller, trainee, trainer, name, DEFAULT_DATE, 60, null);
    }

    @When("{string} adds a training with {string} in the transaction {string}")
    public void addsATrainingInTheTransaction(String trainee, String trainer, String transactionId) {
        add(trainee, trainee, trainer, "Traced yoga", DEFAULT_DATE, 60, transactionId);
    }

    @When("{string} adds a training with {string} where {string} is {string}")
    public void addsATrainingWhere(String trainee, String trainer, String field, String value) {
        ObjectNode training = GymActions.training(state.account(trainee).username(),
                state.account(trainer).username(), "Morning yoga", DEFAULT_DATE, 60);
        if (MISSING.equals(value)) {
            training.remove(field);
        } else {
            training.set(field, JSON.valueToTree(AccountSteps.typed(value)));
        }
        state.setResponse(gym.addTraining(state.account(trainee), training, null));
    }

    @When("{string} adds a training with the trainer username {string}")
    public void addsATrainingWithTheTrainerUsername(String trainee, String trainerUsername) {
        Account caller = state.account(trainee);
        state.setResponse(gym.addTraining(caller, GymActions.training(caller.username(), trainerUsername,
                "Morning yoga", DEFAULT_DATE, 60), null));
    }

    @Given("{string} has added these trainings with {string}:")
    public void hasAddedTheseTrainings(String trainee, String trainer, List<Map<String, String>> trainings) {
        for (Map<String, String> training : trainings) {
            add(trainee, trainee, trainer, training.get("trainingName"), LocalDate.parse(training.get("trainingDate")),
                    Integer.parseInt(training.get("trainingDuration")), null);
            assertThat(state.response().statusCode()).as(state.response().body()).isEqualTo(200);
        }
        workloadEvents.awaitEvents(state.account(trainer).username(), action("ADD"), trainings.size());
    }

    @Then("the trainings of trainee {string} are:")
    @Then("the trainings of trainer {string} are:")
    public void theTrainingsAre(String fullName, DataTable expected) {
        Account account = state.account(fullName);
        JsonNode trainings = ScenarioState.parse(gym.get(account.role().path(account.username()) + "/trainings",
                account.token()).body());
        List<String> columns = expected.row(0);
        List<List<String>> actual = new ArrayList<>();
        actual.add(columns);
        trainings.forEach(training -> actual.add(columns.stream().map(column -> training.path(column).asText())
                .toList()));

        expected.diff(DataTable.create(actual));
    }

    @When("{string} lists their trainings with {string}")
    public void listsTheirTrainingsWith(String fullName, String filter) {
        Account account = state.account(fullName);
        state.setResponse(gym.get(account.role().path(account.username()) + "/trainings" + query(filter),
                account.token()));
    }

    @When("{string} lists the trainings of trainer {string}")
    public void listsTheTrainingsOfTrainer(String caller, String trainer) {
        state.setResponse(gym.get(Role.TRAINER.path(state.account(trainer).username()) + "/trainings",
                state.account(caller).token()));
    }

    @Then("the listed trainings are {string}")
    public void theListedTrainingsAre(String names) {
        List<String> listed = new ArrayList<>();
        state.body().forEach(training -> listed.add(training.path("trainingName").asText()));
        List<String> expected = names.isBlank() ? List.of() : Arrays.asList(names.split(",\\s*"));

        assertThat(listed).containsExactlyInAnyOrderElementsOf(expected);
    }

    @Then("trainer {string} has no trainings left")
    public void trainerHasNoTrainingsLeft(String trainer) {
        Account account = state.account(trainer);

        assertThat(ScenarioState.parse(gym.get(account.role().path(account.username()) + "/trainings",
                account.token()).body())).isEmpty();
    }

    @Then("a(n) {string} workload event for {string} is published with {int} minutes on {date}")
    public void aWorkloadEventIsPublished(String action, String trainer, int minutes, LocalDate date) {
        Account account = state.account(trainer);
        List<ConsumerRecord<String, String>> events = workloadEvents.awaitEvents(account.username(),
                action(action), 1);
        assertThat(events).as("%s events of %s", action, account.username()).hasSize(1);
        ConsumerRecord<String, String> event = events.get(0);
        JsonNode value = ScenarioState.parse(event.value());
        String[] name = trainer.split(" ", 2);

        assertThat(header(event, "__TypeId__")).isEqualTo("trainerWorkload");
        assertThat(value.path("trainerUsername").asText()).isEqualTo(account.username());
        assertThat(value.path("trainerFirstName").asText()).isEqualTo(name[0]);
        assertThat(value.path("trainerLastName").asText()).isEqualTo(name[1]);
        assertThat(value.path("isActive").asBoolean()).isTrue();
        assertThat(value.path("trainingDate").asText()).isEqualTo(date.toString());
        assertThat(value.path("trainingDuration").asInt()).isEqualTo(minutes);
    }

    @Then("these {string} workload events for {string} are published:")
    public void theseWorkloadEventsArePublished(String action, String trainer, List<Map<String, String>> expected) {
        List<ConsumerRecord<String, String>> events = workloadEvents.awaitEvents(
                state.account(trainer).username(), action(action), expected.size());
        List<Map<String, String>> actual = events.stream()
                .map(event -> ScenarioState.parse(event.value()))
                .map(value -> Map.of("trainingDate", value.path("trainingDate").asText(),
                        "trainingDuration", value.path("trainingDuration").asText()))
                .toList();

        assertThat(actual).containsExactlyInAnyOrderElementsOf(expected);
    }

    @Then("the workload event for {string} carries the transaction id {string}")
    public void theWorkloadEventCarriesTheTransactionId(String trainer, String transactionId) {
        List<ConsumerRecord<String, String>> events = workloadEvents.awaitEvents(
                state.account(trainer).username(), event -> true, 1);

        assertThat(events).hasSize(1);
        assertThat(header(events.get(0), WorkloadMessageHeaders.TRANSACTION_ID)).isEqualTo(transactionId);
    }

    @Then("no workload event is published for {string}")
    public void noWorkloadEventIsPublished(String trainer) {
        assertThat(workloadEvents.eventsAfterQuietPeriod(state.account(trainer).username())).isEmpty();
    }

    private void add(String caller, String trainee, String trainer, String name, LocalDate date, int minutes,
            String transactionId) {
        ObjectNode training = GymActions.training(state.account(trainee).username(),
                state.account(trainer).username(), name, date, minutes);
        state.setResponse(gym.addTraining(state.account(caller), training, transactionId));
    }

    private static Predicate<ConsumerRecord<String, String>> action(String action) {
        return event -> action.equals(ScenarioState.parse(event.value()).path("actionType").asText());
    }

    private static String header(ConsumerRecord<String, String> event, String name) {
        Header header = event.headers().lastHeader(name);

        return header == null ? null : new String(header.value(), StandardCharsets.UTF_8);
    }

    /** {@code "a=b c&d=e"} becomes {@code "?a=b+c&d=e"}; an empty filter adds nothing. */
    private static String query(String filter) {
        if (filter.isBlank()) {
            return "";
        }
        return Arrays.stream(filter.split("&"))
                .map(pair -> pair.split("=", 2))
                .map(pair -> pair[0] + "=" + URLEncoder.encode(pair[1], StandardCharsets.UTF_8))
                .collect(Collectors.joining("&", "?", ""));
    }
}
