package kz.olzhas.integration;

import com.fasterxml.jackson.databind.JsonNode;

import io.cucumber.datatable.DataTable;
import io.cucumber.java.ParameterType;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

import kz.olzhas.support.ForeignTokens;

import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * Reads the trainer workload service. Gym CRM hands workload changes over asynchronously (Kafka), so expectations
 * about the workload are polled until they hold or a timeout passes.
 */
public class WorkloadServiceSteps {
    private static final String WORKLOADS = "/api/v1/workloads/";
    private static final Duration TIMEOUT = Duration.ofSeconds(30);
    private static final Duration POLL = Duration.ofMillis(500);
    private static final Duration QUIET_PERIOD = Duration.ofSeconds(5);

    private final SystemUnderTest system;
    private final World world;

    public WorkloadServiceSteps(SystemUnderTest system, World world) {
        this.system = system;
        this.world = world;
    }

    @ParameterType("no token|a malformed token|a token signed with another key")
    public String token(String description) {
        return description;
    }

    @Then("the workload service soon shows {int} minutes for {string} in month {int} of {int}")
    public void soonShowsMinutes(int minutes, String trainer, int month, int year) {
        String path = WORKLOADS + world.account(trainer).username() + "/years/" + year + "/months/" + month;
        await("%d minutes in %d/%d".formatted(minutes, month, year)).atMost(TIMEOUT).pollInterval(POLL)
                .untilAsserted(() -> {
                    HttpResponse<String> response = asTrainer(trainer, path);
                    assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
                    assertThat(World.parse(response.body()).path("trainingSummaryDuration").asInt())
                            .isEqualTo(minutes);
                });
    }

    @Then("the workload service soon shows for {string}:")
    public void soonShowsForTheTrainer(String trainer, DataTable expected) {
        await("workload of " + trainer).atMost(TIMEOUT).pollInterval(POLL).untilAsserted(() -> {
            JsonNode workload = World.parse(workloadOf(trainer).body());
            List<List<String>> months = new ArrayList<>();
            months.add(List.of("year", "month", "minutes"));
            workload.path("years").forEach(year -> year.path("months").forEach(month -> months.add(List.of(
                    year.path("year").asText(), month.path("month").asText(),
                    month.path("trainingSummaryDuration").asText()))));
            expected.diff(DataTable.create(months));
        });
    }

    @Then("the workload service soon shows no minutes for {string}")
    public void soonShowsNoMinutes(String trainer) {
        await("no minutes for " + trainer).atMost(TIMEOUT).pollInterval(POLL).untilAsserted(() -> {
            HttpResponse<String> response = workloadOf(trainer);
            assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
            assertThat(World.parse(response.body()).path("years")).isEmpty();
        });
    }

    @Then("the workload service shows the name {string} for {string}")
    public void showsTheName(String fullName, String trainer) {
        JsonNode workload = World.parse(workloadOf(trainer).body());

        assertThat(workload.path("trainerFirstName").asText() + " " + workload.path("trainerLastName").asText())
                .isEqualTo(fullName);
    }

    @Then("the workload service has no workload for {string}")
    public void hasNoWorkload(String trainer) {
        await("no workload for " + trainer).during(QUIET_PERIOD).atMost(QUIET_PERIOD.plusSeconds(5))
                .pollInterval(POLL)
                .until(() -> workloadOf(trainer).statusCode() == 404);
    }

    @When("{string} requests the workload of {string} from the workload service")
    public void requestsTheWorkload(String caller, String trainer) {
        world.setWorkloadResponse(system.workloadService(WORKLOADS + world.account(trainer).username(),
                world.account(caller).token()));
    }

    @When("the workload of {string} is requested from the workload service with {token}")
    public void theWorkloadIsRequestedWith(String trainer, String token) {
        String username = world.account(trainer).username();
        world.setWorkloadResponse(system.workloadService(WORKLOADS + username,
                ForeignTokens.describedAs(token, username)));
    }

    @Then("the workload service answers with status {int}")
    public void theWorkloadServiceAnswers(int status) {
        assertThat(world.workloadResponse().statusCode()).as(world.workloadResponse().body()).isEqualTo(status);
    }

    private HttpResponse<String> workloadOf(String trainer) {
        return asTrainer(trainer, WORKLOADS + world.account(trainer).username());
    }

    /** Trainers read their own workload with the token Gym CRM gave them. */
    private HttpResponse<String> asTrainer(String trainer, String path) {
        return system.workloadService(path, world.account(trainer).token());
    }
}
