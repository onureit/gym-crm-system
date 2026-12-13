package kz.olzhas;

import kz.olzhas.config.AppConfig;
import kz.olzhas.config.EmbeddedServer;
import kz.olzhas.config.WebConfig;

/** Starts the REST API. The port comes from the SERVER_PORT environment variable (default 8080). */
public class App {
    private static final int DEFAULT_PORT = 8080;

    public static void main(String[] args) throws Exception {
        String port = System.getenv("SERVER_PORT");
        EmbeddedServer server = new EmbeddedServer(
                port == null ? DEFAULT_PORT : Integer.parseInt(port), AppConfig.class, WebConfig.class);
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            try {
                server.stop();
            } catch (Exception e) {
                // Shutting down anyway; nothing more to do.
            }
        }));
        server.start();
        server.awaitShutdown();
    }
}
