package kz.olzhas.workload;

import kz.olzhas.web.filter.TransactionIdFilter;
import kz.olzhas.web.security.JwtService;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.cloud.client.circuitbreaker.CircuitBreaker;
import org.springframework.cloud.client.circuitbreaker.CircuitBreakerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class WorkloadClient {
    static final String CIRCUIT_BREAKER = "workload";
    private static final String WORKLOADS = "/api/v1/workloads";
    private static final Logger LOGGER = LoggerFactory.getLogger(WorkloadClient.class);

    private final RestClient restClient;
    private final CircuitBreaker circuitBreaker;
    private final JwtService jwtService;

    public WorkloadClient(RestClient workloadRestClient, CircuitBreakerFactory<?, ?> circuitBreakerFactory,
            JwtService jwtService) {
        this.restClient = workloadRestClient;
        this.circuitBreaker = circuitBreakerFactory.create(CIRCUIT_BREAKER);
        this.jwtService = jwtService;
    }

    public boolean send(TrainerWorkloadRequest request) {
        String transactionId = MDC.get(TransactionIdFilter.MDC_KEY);

        return circuitBreaker.run(() -> post(request, transactionId), error -> fallback(request, error));
    }

    private boolean post(TrainerWorkloadRequest request, String transactionId) {
        restClient.post()
                .uri(WORKLOADS)
                .contentType(MediaType.APPLICATION_JSON)
                .headers(headers -> {
                    headers.setBearerAuth(jwtService.generateServiceToken());
                    if (transactionId != null) {
                        headers.set(TransactionIdFilter.HEADER, transactionId);
                    }
                })
                .body(request)
                .retrieve()
                .toBodilessEntity();
        LOGGER.info("Sent {} workload of trainer {} for {} ({} min)", request.actionType(),
                request.trainerUsername(), request.trainingDate(), request.trainingDuration());

        return true;
    }

    private boolean fallback(TrainerWorkloadRequest request, Throwable error) {
        LOGGER.error("Workload service unavailable, {} of trainer {} for {} was not recorded: {}",
                request.actionType(), request.trainerUsername(), request.trainingDate(), describe(error));

        return false;
    }

    private static String describe(Throwable error) {
        return error.getClass().getSimpleName() + (error.getMessage() == null ? "" : " - " + error.getMessage());
    }
}
