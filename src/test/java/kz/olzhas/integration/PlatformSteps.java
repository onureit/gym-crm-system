package kz.olzhas.integration;

import com.fasterxml.jackson.databind.JsonNode;

import io.cucumber.java.ParameterType;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/** Service discovery and health of the deployed services. */
public class PlatformSteps {
    private static final Duration REGISTRATION_TIMEOUT = Duration.ofSeconds(90);

    private final SystemUnderTest system;
    private final World world;

    public PlatformSteps(SystemUnderTest system, World world) {
        this.system = system;
        this.world = world;
    }

    @Given("Gym CRM and the trainer workload service are running")
    public void bothServicesAreRunning() {
        theHealthIsRead("Gym CRM");
        theHealthStatusIs("UP");
        theHealthIsRead("trainer workload service");
        theHealthStatusIs("UP");
    }

    @When("the Eureka registry is read")
    public void theEurekaRegistryIsRead() {
        HttpResponse<String> response = system.eureka("/eureka/apps");
        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
        world.setDocument(World.parse(response.body()));
    }

    /** Services register some seconds after they start, so the registry is read again until it shows them. */
    @Then("it lists the application {string} as {string}")
    public void itListsTheApplication(String application, String status) {
        await(application + " in Eureka").atMost(REGISTRATION_TIMEOUT).pollInterval(Duration.ofSeconds(2))
                .untilAsserted(() -> {
                    theEurekaRegistryIsRead();
                    assertListed(application, status);
                });
    }

    private void assertListed(String application, String status) {
        List<String> statuses = new ArrayList<>();
        for (JsonNode app : world.document().at("/applications/application")) {
            if (application.equals(app.path("name").asText())) {
                app.path("instance").forEach(instance -> statuses.add(instance.path("status").asText()));
            }
        }

        assertThat(statuses).as("instances of %s", application).contains(status);
    }

    @ParameterType("Gym CRM|trainer workload service")
    public String service(String name) {
        return name;
    }

    @When("the health of the {service} is read")
    public void theHealthIsRead(String service) {
        HttpResponse<String> response = "Gym CRM".equals(service)
                ? system.gymCrm("GET", "/actuator/health", null, null)
                : system.workloadService("/actuator/health", null);
        world.setDocument(World.parse(response.body()));
    }

    @Then("the health status is {string}")
    public void theHealthStatusIs(String status) {
        assertThat(world.document().path("status").asText()).as(world.document().toString()).isEqualTo(status);
    }

    @Then("the health component {string} is {string}")
    public void theHealthComponentIs(String component, String status) {
        assertThat(world.document().at("/components/" + component + "/status").asText())
                .as(world.document().toString()).isEqualTo(status);
    }
}
