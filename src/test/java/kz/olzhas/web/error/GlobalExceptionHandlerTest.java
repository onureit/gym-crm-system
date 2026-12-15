package kz.olzhas.web.error;

import kz.olzhas.exceptions.AuthenticationException;
import kz.olzhas.exceptions.ConflictException;
import kz.olzhas.exceptions.ForbiddenException;
import kz.olzhas.exceptions.ResourceNotFoundException;
import kz.olzhas.exceptions.ValidationException;
import kz.olzhas.web.controller.MockMvcFactory;
import kz.olzhas.web.filter.TransactionIdFilter;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.slf4j.MDC;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

public class GlobalExceptionHandlerTest {
    @RestController
    static class FailingController {
        @GetMapping("/fail/{type}")
        public String fail(@PathVariable String type) throws Exception {
            switch (type) {
                case "validation" -> throw new ValidationException("Bad field.");
                case "authentication" -> throw new AuthenticationException("Invalid username or password.");
                case "forbidden" -> throw new ForbiddenException("Not yours.");
                case "not-found" -> throw new ResourceNotFoundException("Trainee X does not exist.");
                case "conflict" -> throw new ConflictException("Already active.");
                case "null" -> throw new NullPointerException("field x");
                case "argument" -> throw new IllegalArgumentException("bad id");
                default -> throw new IllegalStateException("database password=secret leaked");
            }
        }

        @GetMapping("/number")
        public int number(@RequestParam int value) {
            return value;
        }

        @PostMapping("/json")
        public Map<String, String> json(@RequestBody Map<String, String> body) {
            return body;
        }
    }

    private MockMvc mvc;

    @Before
    public void setUp() {
        mvc = MockMvcFactory.standalone(new FailingController());
        MDC.put(TransactionIdFilter.MDC_KEY, "tx-123");
    }

    @After
    public void tearDown() {
        MDC.clear();
    }

    @Test
    public void applicationExceptionsMapToTheirStatus() throws Exception {
        expect("validation", 400, "Bad field.");
        expect("authentication", 401, "Invalid username or password.");
        expect("forbidden", 403, "Not yours.");
        expect("not-found", 404, "Trainee X does not exist.");
        expect("conflict", 409, "Already active.");
    }

    @Test
    public void unexpectedErrorsHideTheirDetailsAndAreNotInternalServerErrors() throws Exception {
        expect("boom", 503, "The service could not complete the request; try again later.");
    }

    @Test
    public void nullPointerAndIllegalArgumentAreBadRequests() throws Exception {
        expect("null", 400, "The request could not be processed; check the input.");
        expect("argument", 400, "The request could not be processed; check the input.");
    }

    @Test
    public void errorBodyCarriesPathAndTransactionId() throws Exception {
        mvc.perform(get("/fail/conflict"))
                .andExpect(jsonPath("$.error").value("Conflict"))
                .andExpect(jsonPath("$.path").value("/fail/conflict"))
                .andExpect(jsonPath("$.transactionId").value("tx-123"))
                .andExpect(jsonPath("$.timestamp").isNotEmpty());
    }

    @Test
    public void missingAndMalformedParametersAreBadRequests() throws Exception {
        mvc.perform(get("/number"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Request parameter 'value' is required."));
        mvc.perform(get("/number").param("value", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Parameter 'value' has an invalid value."));
    }

    @Test
    public void wrongMethodMediaTypeAndPathAreReported() throws Exception {
        mvc.perform(delete("/number")).andExpect(status().isMethodNotAllowed());
        mvc.perform(post("/json").contentType(MediaType.TEXT_PLAIN).content("x"))
                .andExpect(status().isUnsupportedMediaType());
        mvc.perform(get("/missing"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Endpoint does not exist."));
    }

    private void expect(String type, int status, String message) throws Exception {
        mvc.perform(get("/fail/" + type))
                .andExpect(status().is(status))
                .andExpect(jsonPath("$.status").value(status))
                .andExpect(jsonPath("$.message").value(message));
    }
}
