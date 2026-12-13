package kz.olzhas.config;

import jakarta.servlet.Filter;

import kz.olzhas.web.filter.RestCallLoggingFilter;
import kz.olzhas.web.filter.TransactionIdFilter;

import org.apache.catalina.Context;
import org.apache.catalina.LifecycleException;
import org.apache.catalina.startup.Tomcat;
import org.apache.tomcat.util.descriptor.web.FilterDef;
import org.apache.tomcat.util.descriptor.web.FilterMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.servlet.DispatcherServlet;

import java.io.IOException;
import java.nio.file.Files;

/** Runs the Spring MVC application in an embedded Tomcat. */
public class EmbeddedServer {
    private static final Logger LOGGER = LoggerFactory.getLogger(EmbeddedServer.class);

    private final Tomcat tomcat = new Tomcat();
    private final AnnotationConfigWebApplicationContext context =
            new AnnotationConfigWebApplicationContext();

    /** @param port the HTTP port; 0 picks a free one */
    public EmbeddedServer(int port, Class<?>... configClasses) throws IOException {
        // Use the application's class loader, so resources resolve the same whether the app runs
        // from a jar, from an IDE or under mvn exec:java (which uses its own isolated class loader).
        ClassLoader classLoader = EmbeddedServer.class.getClassLoader();
        context.setClassLoader(classLoader);
        context.register(configClasses);
        tomcat.setPort(port);
        tomcat.setBaseDir(Files.createTempDirectory("gym-crm-tomcat").toString());
        tomcat.getConnector();

        Context servletContext = tomcat.addContext("", null);
        servletContext.setParentClassLoader(classLoader);
        // Order matters: the transaction id must be set before the REST call is logged.
        addFilter(servletContext, "transactionIdFilter", new TransactionIdFilter());
        addFilter(servletContext, "restCallLoggingFilter", new RestCallLoggingFilter());
        Tomcat.addServlet(servletContext, "dispatcher", new DispatcherServlet(context))
                .setLoadOnStartup(1);
        servletContext.addServletMappingDecoded("/", "dispatcher");
    }

    public void start() throws LifecycleException {
        tomcat.start();
        LOGGER.info("Gym CRM API started on http://localhost:{} (Swagger UI: /swagger-ui/index.html)",
                getPort());
    }

    public int getPort() {
        return tomcat.getConnector().getLocalPort();
    }

    public void awaitShutdown() {
        tomcat.getServer().await();
    }

    public void stop() throws LifecycleException {
        tomcat.stop();
        tomcat.destroy();
        context.close();
        LOGGER.info("Gym CRM API stopped");
    }

    private static void addFilter(Context servletContext, String name, Filter filter) {
        FilterDef definition = new FilterDef();
        definition.setFilterName(name);
        definition.setFilter(filter);
        servletContext.addFilterDef(definition);

        FilterMap mapping = new FilterMap();
        mapping.setFilterName(name);
        mapping.addURLPattern("/*");
        servletContext.addFilterMap(mapping);
    }
}
