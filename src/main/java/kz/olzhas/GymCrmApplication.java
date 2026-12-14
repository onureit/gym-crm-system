package kz.olzhas;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Starts the Gym CRM REST API. The environment is chosen with a Spring profile
 * (local, dev, stg, prod), e.g. SPRING_PROFILES_ACTIVE=dev; without one, "local" is used.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class GymCrmApplication {

    public static void main(String[] args) {
        SpringApplication.run(GymCrmApplication.class, args);
    }
}
