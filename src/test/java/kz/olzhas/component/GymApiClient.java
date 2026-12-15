package kz.olzhas.component;

import kz.olzhas.web.filter.TransactionIdFilter;

import org.springframework.core.env.Environment;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

/** Calls the running application over real HTTP, as a browser or another client would. */
public class GymApiClient {
    private final HttpClient client = HttpClient.newHttpClient();
    private final Environment environment;

    GymApiClient(Environment environment) {
        this.environment = environment;
    }

    /** {@code body} and {@code token} may be {@code null}. */
    public HttpResponse<String> send(String method, String path, String body, String token) {
        return send(method, path, body, token, null);
    }

    /** Like {@link #send(String, String, String, String)}, with an optional {@code X-Transaction-Id} header. */
    public HttpResponse<String> send(String method, String path, String body, String token, String transactionId) {
        String port = environment.getRequiredProperty("local.server.port");
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .method(method, body == null
                        ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(body))
                .header("Content-Type", "application/json");
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        if (transactionId != null) {
            request.header(TransactionIdFilter.HEADER, transactionId);
        }
        try {
            return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while calling the application", e);
        }
    }
}
