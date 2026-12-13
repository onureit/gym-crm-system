package kz.olzhas.web.filter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Transaction-level logging: gives every request a transactionId, stores it in the logging
 * context (MDC) so each log line of the request carries it, and returns it in the
 * X-Transaction-Id response header. A caller may pass its own id in the same request header,
 * and the id can be forwarded to downstream services the same way.
 */
public class TransactionIdFilter extends OncePerRequestFilter {
    public static final String HEADER = "X-Transaction-Id";
    public static final String MDC_KEY = "transactionId";
    private static final Logger LOGGER = LoggerFactory.getLogger(TransactionIdFilter.class);
    private static final Pattern VALID_ID = Pattern.compile("[A-Za-z0-9-]{1,64}");

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
            FilterChain chain) throws ServletException, IOException {
        String transactionId = resolveTransactionId(request.getHeader(HEADER));
        MDC.put(MDC_KEY, transactionId);
        response.setHeader(HEADER, transactionId);
        try {
            LOGGER.debug("Transaction started");
            chain.doFilter(request, response);
        } finally {
            LOGGER.debug("Transaction finished");
            MDC.remove(MDC_KEY);
        }
    }

    /** Reuses a well-formed incoming id; anything else is replaced, so headers cannot inject log content. */
    static String resolveTransactionId(String incoming) {
        if (incoming != null && VALID_ID.matcher(incoming).matches()) {
            return incoming;
        }

        return UUID.randomUUID().toString();
    }
}
