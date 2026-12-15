package kz.olzhas.integration;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/**
 * The deployed system, reached only over HTTP like any other client. The addresses default to the Docker
 * environment from compose.yml and can be changed with {@code -Dgym.url}, {@code -Dworkload.url} and
 * {@code -Deureka.url}. The workload service is published on a port range (it can be scaled), so its port is
 * asked from Docker Compose.
 */
public class SystemUnderTest {
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final String gymUrl = System.getProperty("gym.url", "http://localhost:8080");
    private final String workloadUrl = System.getProperty("workload.url", ComposePorts.WORKLOAD_URL);
    private final String eurekaUrl = System.getProperty("eureka.url", "http://localhost:8761");

    public HttpResponse<String> gymCrm(String method, String path, String body, String token) {
        return send(gymUrl + path, method, body, token);
    }

    public HttpResponse<String> workloadService(String path, String token) {
        return send(workloadUrl + path, "GET", null, token);
    }

    public HttpResponse<String> eureka(String path) {
        return send(eurekaUrl + path, "GET", null, null);
    }

    private HttpResponse<String> send(String url, String method, String body, String token) {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(15))
                .method(method, body == null
                        ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(body))
                .header("Content-Type", "application/json")
                .header("Accept", "application/json");
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        try {
            return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot reach " + url
                    + "; start the environment with: docker compose up -d --build --wait", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while calling " + url, e);
        }
    }
}
