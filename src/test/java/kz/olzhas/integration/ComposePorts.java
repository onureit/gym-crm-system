package kz.olzhas.integration;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

/**
 * Host ports of the Docker Compose environment. The workload service is published on a range of host ports
 * ({@code WORKLOAD_PORTS}, default 8081-8083) so that it can be scaled, and Docker picks any free port of the range;
 * the one actually used is read with {@code docker compose port}.
 */
final class ComposePorts {
    static final String WORKLOAD_URL = "http://localhost:" + hostPort("workload", 8081);

    private ComposePorts() {
    }

    private static int hostPort(String service, int containerPort) {
        try {
            Process process = new ProcessBuilder("docker", "compose", "port", "--index", "1", service,
                    String.valueOf(containerPort)).redirectErrorStream(true).start();
            String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim();
            if (process.waitFor(30, TimeUnit.SECONDS) && process.exitValue() == 0 && output.contains(":")) {
                return Integer.parseInt(output.substring(output.lastIndexOf(':') + 1));
            }
        } catch (IOException | NumberFormatException e) {
            return containerPort;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return containerPort;
    }
}
