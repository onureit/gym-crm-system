package kz.olzhas.config;

import org.junit.Test;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class ProfilesTest {
    private static final List<String> ENVIRONMENTS = List.of("local", "dev", "stg", "prod");

    @Test
    public void everyEnvironmentDefinesItsOwnDatabase() throws IOException {
        Set<Object> urls = new HashSet<>();
        Set<Object> poolSizes = new HashSet<>();
        for (String environment : ENVIRONMENTS) {
            PropertySource<?> profile = load("application-" + environment + ".yml");
            assertNotNull(environment + " has no datasource url", profile.getProperty("spring.datasource.url"));
            assertNotNull(environment + " has no username", profile.getProperty("spring.datasource.username"));
            assertNotNull(environment + " has no password", profile.getProperty("spring.datasource.password"));
            urls.add(profile.getProperty("spring.datasource.url"));
            poolSizes.add(profile.getProperty("spring.datasource.hikari.maximum-pool-size"));
        }

        assertEquals("each environment must point to a different database", ENVIRONMENTS.size(), urls.size());
        assertEquals("each environment sizes its connection pool", ENVIRONMENTS.size(), poolSizes.size());
    }

    @Test
    public void everyEnvironmentDefinesItsOwnKafkaCluster() throws IOException {
        Set<Object> clusters = new HashSet<>();
        for (String environment : List.of("local", "dev", "stg", "prod", "docker")) {
            PropertySource<?> profile = load("application-" + environment + ".yml");
            Object servers = profile.getProperty("spring.kafka.bootstrap-servers");
            assertNotNull(environment + " has no Kafka bootstrap servers", servers);
            clusters.add(servers);
        }

        assertEquals("each environment must point to a different Kafka cluster", 5, clusters.size());
        assertTrue(String.valueOf(load("application-docker.yml").getProperty("spring.kafka.bootstrap-servers"))
                .contains("kafka:9092"));
    }

    @Test
    public void stagingAndProductionAuthenticateAndReplicateTheTopic() throws IOException {
        for (String environment : List.of("stg", "prod")) {
            PropertySource<?> profile = load("application-" + environment + ".yml");
            assertEquals("SASL_SSL", profile.getProperty("spring.kafka.security.protocol"));
            assertTrue(String.valueOf(profile.getProperty("spring.kafka.properties.sasl.jaas.config"))
                    .contains("${KAFKA_PASSWORD}"));
            assertEquals(3, profile.getProperty("gym.workload.replicas"));
        }
        assertEquals("${KAFKA_BOOTSTRAP_SERVERS}",
                load("application-prod.yml").getProperty("spring.kafka.bootstrap-servers"));
    }

    @Test
    public void localIsTheDefaultProfile() throws IOException {
        assertEquals("local", load("application.yml").getProperty("spring.profiles.default"));
    }

    @Test
    public void productionHasNoDefaultCredentialsAndHidesSwagger() throws IOException {
        PropertySource<?> prod = load("application-prod.yml");

        assertEquals("${DB_URL}", prod.getProperty("spring.datasource.url"));
        assertEquals(false, prod.getProperty("springdoc.swagger-ui.enabled"));
        assertEquals("never", prod.getProperty("spring.sql.init.mode"));
    }

    @Test
    public void dockerProfileReachesTheDatabaseByServiceNameWithCredentialsFromTheEnvironment() throws IOException {
        PropertySource<?> docker = load("application-docker.yml");
        String url = String.valueOf(docker.getProperty("spring.datasource.url"));

        assertTrue(url, url.contains("//db:5432/"));
        assertTrue(url, !url.contains("localhost"));
        assertEquals("${DB_USERNAME}", docker.getProperty("spring.datasource.username"));
        assertEquals("${DB_PASSWORD}", docker.getProperty("spring.datasource.password"));
    }

    @Test
    public void onlyTheLocalProfileReadsTheEnvFile() throws IOException {
        assertTrue(String.valueOf(load("application-local.yml").getProperty("spring.config.import")).contains(".env"));
        for (String environment : List.of("dev", "stg", "prod", "docker")) {
            assertEquals(null, load("application-" + environment + ".yml").getProperty("spring.config.import"));
        }
    }

    private static PropertySource<?> load(String file) throws IOException {
        return new YamlPropertySourceLoader().load(file, new ClassPathResource(file)).get(0);
    }
}
