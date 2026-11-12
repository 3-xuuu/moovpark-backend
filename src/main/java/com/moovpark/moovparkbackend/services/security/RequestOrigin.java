package com.moovpark.moovparkbackend.services.security;

import jakarta.servlet.http.HttpServletRequest;

import java.net.URI;

/** Request facts that bot verification needs from browser-originated public forms. */
public final class RequestOrigin {

    private RequestOrigin() {}

    /** Hostname of the page that rendered the form, from {@code Origin} or else {@code Referer}. Null if absent or malformed. */
    public static String hostname(HttpServletRequest http) {
        String origin = http.getHeader("Origin");
        if (origin == null || origin.isBlank()) origin = http.getHeader("Referer");
        if (origin == null || origin.isBlank()) return null;
        try {
            return URI.create(origin).getHost();
        } catch (IllegalArgumentException invalidOrigin) {
            return null;
        }
    }
}
