package kz.olzhas.web.filter;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;

import jakarta.servlet.ServletResponse;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class FiltersTest {
    private ListAppender<ILoggingEvent> appender;
    private Logger restLogger;

    @Before
    public void setUp() {
        restLogger = (Logger) LoggerFactory.getLogger(RestCallLoggingFilter.class);
        restLogger.setLevel(Level.INFO);
        appender = new ListAppender<>();
        appender.start();
        restLogger.addAppender(appender);
    }

    @After
    public void tearDown() {
        restLogger.detachAppender(appender);
        restLogger.setLevel(null);
        MDC.clear();
    }

    @Test
    public void transactionIdIsAvailableDuringTheRequestAndReturned() throws Exception {
        AtomicReference<String> seen = new AtomicReference<>();
        MockHttpServletResponse response = new MockHttpServletResponse();

        new TransactionIdFilter().doFilter(new MockHttpServletRequest(), response,
                (request, servletResponse) -> seen.set(MDC.get(TransactionIdFilter.MDC_KEY)));

        assertTrue(seen.get().matches("[0-9a-f-]{36}"));
        assertEquals(seen.get(), response.getHeader(TransactionIdFilter.HEADER));
        assertNull("MDC must be cleared after the request", MDC.get(TransactionIdFilter.MDC_KEY));
    }

    @Test
    public void incomingTransactionIdIsReusedWhenWellFormed() {
        assertEquals("upstream-42", TransactionIdFilter.resolveTransactionId("upstream-42"));
        assertNotEquals("bad id\nINJECTED", TransactionIdFilter.resolveTransactionId("bad id\nINJECTED"));
        assertEquals(36, TransactionIdFilter.resolveTransactionId(null).length());
    }

    @Test
    public void restCallIsLoggedWithMaskedPasswords() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("PUT", "/api/v1/auth/password");
        request.setContent("{\"username\":\"John.Smith\",\"oldPassword\":\"old-secret\"}".getBytes(StandardCharsets.UTF_8));
        MockHttpServletResponse response = new MockHttpServletResponse();

        new RestCallLoggingFilter().doFilter(request, response, (req, res) -> {
            req.getInputStream().readAllBytes();
            write(res, 201, "{\"username\":\"John.Smith\",\"password\":\"new-secret\"}");
        });

        String logs = String.join("\n", messages());
        assertTrue(logs.contains("REST request: PUT /api/v1/auth/password"));
        assertTrue(logs.contains("status=201"));
        assertFalse(logs.contains("old-secret"));
        assertFalse(logs.contains("new-secret"));
        assertEquals("The client still receives the body",
                "{\"username\":\"John.Smith\",\"password\":\"new-secret\"}", response.getContentAsString());
    }

    @Test
    public void failedCallsAreLoggedAsWarningsAndErrors() throws Exception {
        runApiCall(404);
        runApiCall(500);

        List<Level> levels = appender.list.stream().map(ILoggingEvent::getLevel).toList();
        assertEquals(List.of(Level.INFO, Level.WARN, Level.INFO, Level.ERROR), levels);
    }

    @Test
    public void nonApiRequestsAreNotLogged() throws Exception {
        new RestCallLoggingFilter().doFilter(new MockHttpServletRequest("GET", "/swagger-ui/index.html"),
                new MockHttpServletResponse(), new MockFilterChain());

        assertTrue(appender.list.isEmpty());
    }

    @Test
    public void longBodiesAreTruncated() throws Exception {
        new RestCallLoggingFilter().doFilter(new MockHttpServletRequest("GET", "/api/v1/x"),
                new MockHttpServletResponse(), (req, res) -> write(res, 200, "x".repeat(3_000)));

        assertTrue(messages().get(1).endsWith("...(truncated)"));
    }

    @Test
    public void maskerHidesEveryPasswordFieldEvenWhenCutOff() {
        assertEquals("{\"password\":\"****\",\"newPassword\": \"****\"}",
                SensitiveDataMasker.mask("{\"password\":\"a\\\"b\",\"newPassword\": \"c\"}"));
        assertEquals("{\"password\":\"****\"", SensitiveDataMasker.mask("{\"password\":\"cut-of"));
        assertEquals("{\"username\":\"x\"}", SensitiveDataMasker.mask("{\"username\":\"x\"}"));
        assertNull(SensitiveDataMasker.mask(null));
    }

    private void runApiCall(int status) throws Exception {
        new RestCallLoggingFilter().doFilter(new MockHttpServletRequest("GET", "/api/v1/x"),
                new MockHttpServletResponse(), (req, res) -> write(res, status, "{}"));
    }

    private static void write(ServletResponse response, int status, String body) throws java.io.IOException {
        ((jakarta.servlet.http.HttpServletResponse) response).setStatus(status);
        response.getOutputStream().write(body.getBytes(StandardCharsets.UTF_8));
    }

    private List<String> messages() {
        return appender.list.stream().map(ILoggingEvent::getFormattedMessage).toList();
    }
}
