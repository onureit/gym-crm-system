package kz.olzhas.component;

import io.cucumber.spring.ScenarioScope;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;
import org.springframework.kafka.test.EmbeddedKafkaBroker;

@TestConfiguration(proxyBeanMethods = false)
class ComponentTestConfiguration {

    @Bean
    GymApiClient gymApiClient(Environment environment) {
        return new GymApiClient(environment);
    }

    @Bean
    WorkloadEventRecorder workloadEventRecorder(EmbeddedKafkaBroker broker) {
        return new WorkloadEventRecorder(broker);
    }

    @Bean
    GymActions gymActions(GymApiClient api) {
        return new GymActions(api);
    }

    @Bean
    @ScenarioScope
    ScenarioState scenarioState() {
        return new ScenarioState();
    }
}
