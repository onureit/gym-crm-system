package kz.olzhas.workload;

import com.fasterxml.jackson.databind.SerializationFeature;

import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.timelimiter.TimeLimiterConfig;
import io.github.resilience4j.timelimiter.TimeLimiterRegistry;

import kz.olzhas.web.filter.TransactionIdFilter;
import kz.olzhas.web.security.JwtService;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;
import org.slf4j.MDC;
import org.springframework.cloud.circuitbreaker.resilience4j.Resilience4JCircuitBreakerFactory;
import org.springframework.cloud.circuitbreaker.resilience4j.Resilience4JConfigBuilder;
import org.springframework.cloud.circuitbreaker.resilience4j.Resilience4JConfigurationProperties;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.web.client.ExpectedCount;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.net.SocketTimeoutException;
import java.time.Duration;
import java.time.LocalDate;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

@RunWith(MockitoJUnitRunner.Silent.class)
public class WorkloadClientTest {
    private static final String URL = "http://trainer-workload-service/api/v1/workloads";
    private static final TrainerWorkloadRequest REQUEST = new TrainerWorkloadRequest("Jane.Doe", "Jane", "Doe",
            true, LocalDate.of(2026, 12, 20), 60, ActionType.ADD);

    @Mock private JwtService jwtService;
    private MockRestServiceServer server;
    private WorkloadClient client;

    @Before
    public void setUp() {
        RestClient.Builder builder = RestClient.builder()
                .baseUrl("http://trainer-workload-service")
                .messageConverters(converters -> converters.add(0, new MappingJackson2HttpMessageConverter(
                        Jackson2ObjectMapperBuilder.json()
                                .featuresToDisable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
                                .build())));
        server = MockRestServiceServer.bindTo(builder).build();
        client = new WorkloadClient(builder.build(), circuitBreakerFactory(), jwtService);
        when(jwtService.generateServiceToken()).thenReturn("service-token");
    }

    @After
    public void tearDown() {
        MDC.clear();
    }

    @Test
    public void sendsTheWorkloadWithAServiceTokenAndTheTransactionId() {
        MDC.put(TransactionIdFilter.MDC_KEY, "tx-42");
        server.expect(requestTo(URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer service-token"))
                .andExpect(header(TransactionIdFilter.HEADER, "tx-42"))
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.trainerUsername").value("Jane.Doe"))
                .andExpect(jsonPath("$.isActive").value(true))
                .andExpect(jsonPath("$.trainingDate").value("2026-12-20"))
                .andExpect(jsonPath("$.actionType").value("ADD"))
                .andRespond(withSuccess());

        assertTrue(client.send(REQUEST));
        server.verify();
    }

    @Test
    public void serverErrorsFallBackWithoutThrowing() {
        server.expect(requestTo(URL)).andRespond(withServerError());

        assertFalse(client.send(REQUEST));
    }

    @Test
    public void timeoutsFallBackWithoutThrowing() {
        server.expect(requestTo(URL)).andRespond(request -> {
            throw new SocketTimeoutException("Read timed out");
        });

        assertFalse(client.send(REQUEST));
    }

    @Test
    public void circuitOpensAfterRepeatedFailuresAndStopsCallingTheService() {
        server.expect(ExpectedCount.times(4), requestTo(URL)).andRespond(withServerError());

        for (int i = 0; i < 10; i++) {
            assertFalse(client.send(REQUEST));
        }
        server.verify();
    }

    private static Resilience4JCircuitBreakerFactory circuitBreakerFactory() {
        Resilience4JConfigurationProperties properties = new Resilience4JConfigurationProperties();
        properties.setDisableTimeLimiter(true);
        properties.setDisableThreadPool(true);
        CircuitBreakerConfig config = CircuitBreakerConfig.custom()
                .slidingWindowSize(4)
                .minimumNumberOfCalls(4)
                .failureRateThreshold(50)
                .waitDurationInOpenState(Duration.ofMinutes(1))
                .build();
        Resilience4JCircuitBreakerFactory factory = new Resilience4JCircuitBreakerFactory(
                CircuitBreakerRegistry.of(config), TimeLimiterRegistry.ofDefaults(), null, properties);
        factory.configureDefault(id -> new Resilience4JConfigBuilder(id)
                .circuitBreakerConfig(config)
                .timeLimiterConfig(TimeLimiterConfig.ofDefaults())
                .build());

        return factory;
    }
}
