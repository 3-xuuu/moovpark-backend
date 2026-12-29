package com.moovpark.moovparkbackend.utils;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * TC-A-14: lets a service attach before/after values of a sensitive change to the audit row that
 * {@link com.moovpark.moovparkbackend.security.AuditLogFilter} writes for the current request.
 * Outside a web request (jobs, tests without MockMvc) every call is a no-op.
 */
public final class AuditChangeContext {

    static final String ATTR = "moovpark.audit.changes";
    private static final String SIGN_IN_ATTR = "moovpark.audit.signInFailure";
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final Pattern SECRET = Pattern.compile("passw|token|secret|otp|pin", Pattern.CASE_INSENSITIVE);
    private static final int MAX_VALUE = 200;

    private AuditChangeContext() {}

    /** Record one changed field; unchanged values and secret-looking field names are skipped. */
    @SuppressWarnings("unchecked")
    public static void record(String field, Object before, Object after) {
        if (field == null || SECRET.matcher(field).find() || Objects.equals(before, after)) return;
        // 1000000 vs 1000000.00 is the same amount, not a change.
        if (before instanceof BigDecimal a && after instanceof BigDecimal b && a.compareTo(b) == 0) return;
        RequestAttributes attrs = RequestContextHolder.getRequestAttributes();
        if (attrs == null) return;
        Map<String, Map<String, Object>> changes =
                (Map<String, Map<String, Object>>) attrs.getAttribute(ATTR, RequestAttributes.SCOPE_REQUEST);
        if (changes == null) {
            changes = new LinkedHashMap<>();
            attrs.setAttribute(ATTR, changes, RequestAttributes.SCOPE_REQUEST);
        }
        Map<String, Object> pair = new LinkedHashMap<>();
        pair.put("before", plain(before));
        pair.put("after", plain(after));
        changes.put(field, pair);
    }

    /** Marks this request as a refused sign-in; {@code AuditLogFilter} writes the row. Never pass the password. */
    public static void signInFailed(HttpServletRequest request, String username, String reason) {
        request.setAttribute(SIGN_IN_ATTR, new SignInFailure(username, reason));
    }

    public static SignInFailure signInFailure(HttpServletRequest request) {
        return (SignInFailure) request.getAttribute(SIGN_IN_ATTR);
    }

    public record SignInFailure(String username, String reason) {}

    /** JSON of everything recorded on this request, or null when nothing was. */
    @SuppressWarnings("unchecked")
    public static String toJson(HttpServletRequest request) {
        Object changes = request.getAttribute(ATTR);
        if (!(changes instanceof Map<?, ?> map) || map.isEmpty()) return null;
        try {
            return JSON.writeValueAsString((Map<String, Map<String, Object>>) map);
        } catch (JsonProcessingException ex) {
            return null;
        }
    }

    private static Object plain(Object value) {
        if (value == null || value instanceof Number || value instanceof Boolean) return value;
        String text = value.toString();
        return text.length() > MAX_VALUE ? text.substring(0, MAX_VALUE) : text;
    }
}
