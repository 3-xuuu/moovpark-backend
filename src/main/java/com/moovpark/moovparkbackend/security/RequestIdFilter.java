package com.moovpark.moovparkbackend.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;

/**
 * TC-I-05 / TC-I-09: every request gets a correlation id, echoed in the response and
 * present in the log MDC. Without it a 500 in production cannot be tied to the log
 * lines (and the client's screenshot) that describe it.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestIdFilter extends OncePerRequestFilter {

    public static final String HEADER = "X-Request-Id";
    public static final String MDC_KEY = "requestId";

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String incoming = request.getHeader(HEADER);
        String requestId = incoming == null || incoming.isBlank() || incoming.length() > 128
                ? UUID.randomUUID().toString()
                : incoming.trim();
        MDC.put(MDC_KEY, requestId);
        response.setHeader(HEADER, requestId);
        // TC-I-01: the API host sits behind Caddy; HSTS must be emitted here too, not
        // only on the Next.js hosts. Only when the request arrived over HTTPS.
        String proto = request.getHeader("X-Forwarded-Proto");
        if (request.isSecure() || "https".equalsIgnoreCase(proto)) {
            response.setHeader("Strict-Transport-Security", "max-age=63072000; includeSubDomains");
        }
        try {
            chain.doFilter(request, response);
        } finally {
            MDC.remove(MDC_KEY);
        }
    }
}
