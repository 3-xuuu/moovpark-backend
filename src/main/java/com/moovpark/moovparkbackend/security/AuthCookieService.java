package com.moovpark.moovparkbackend.security;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * Optional HttpOnly-cookie sessions for browsers (TC-I-01), ALONGSIDE the Bearer flow.
 *
 * WHY: a token in localStorage/JS is readable by any XSS. An HttpOnly cookie is not. Mobile apps,
 * scripts and the current web keep using "Authorization: Bearer" + the JSON body untouched; cookies
 * are only ever ISSUED when app.auth.cookie.enabled=true AND the request opted in with
 * "X-Auth-Mode: cookie", so deploying this changes nothing until a client asks for it.
 *
 * WHY refresh cookie Path=/api/auth/token/: the long-lived token is then sent only to refresh/revoke,
 * never to ordinary API calls.
 */
@Component
public class AuthCookieService {

    public static final String AUTH_MODE_HEADER = "X-Auth-Mode";
    public static final String AUTH_MODE_COOKIE = "cookie";
    public static final String XHR_HEADER = "X-Requested-With";
    public static final String XHR_VALUE = "XMLHttpRequest";
    public static final String ACCESS_COOKIE = "mp_at";
    public static final String REFRESH_COOKIE = "mp_rt";
    public static final String REFRESH_PATH = "/api/auth/token/";

    private final boolean enabled;
    private final String domain;
    private final boolean secure;
    private final String sameSite;

    public AuthCookieService(
            @Value("${app.auth.cookie.enabled:false}") boolean enabled,
            @Value("${app.auth.cookie.domain:}") String domain,
            @Value("${app.auth.cookie.secure:true}") boolean secure,
            @Value("${app.auth.cookie.same-site:Lax}") String sameSite) {
        this.enabled = enabled;
        this.domain = domain == null ? "" : domain.trim();
        this.secure = secure;
        this.sameSite = sameSite;
    }

    public boolean isEnabled() {
        return enabled;
    }

    /** True only when cookies are enabled AND this request opted in with X-Auth-Mode: cookie. */
    public boolean wantsCookies(HttpServletRequest request) {
        return enabled && AUTH_MODE_COOKIE.equalsIgnoreCase(request.getHeader(AUTH_MODE_HEADER));
    }

    /** Adds mp_at + mp_rt Set-Cookie headers when the request opted in; otherwise does nothing. */
    public void issueIfRequested(HttpServletRequest request, HttpServletResponse response,
                                 String accessToken, String refreshToken,
                                 long accessTtlMs, long refreshTtlMs) {
        if (wantsCookies(request)) issue(response, accessToken, refreshToken, accessTtlMs, refreshTtlMs);
    }

    /** Unconditional issue (callers have already decided); still a no-op when cookies are disabled. */
    public void issue(HttpServletResponse response, String accessToken, String refreshToken,
                      long accessTtlMs, long refreshTtlMs) {
        if (!enabled || accessToken == null || refreshToken == null) return;
        response.addHeader(HttpHeaders.SET_COOKIE,
                // WHY Max-Age = hạn refresh token chứ không phải hạn access token: nếu cookie biến mất cùng lúc
                // access token hết hạn (24h) thì reload trang sẽ bị đẩy về đăng nhập dù phiên refresh còn 7 ngày,
                // và edge middleware (không thấy mp_rt vì Path hẹp) không còn cookie để nhận ra phiên.
                // JWT hết hạn nằm trong cookie vẫn vô hại: backend trả 401 và client refresh bằng mp_rt.
                build(ACCESS_COOKIE, accessToken, "/", Duration.ofMillis(Math.max(accessTtlMs, refreshTtlMs))).toString());
        response.addHeader(HttpHeaders.SET_COOKIE,
                build(REFRESH_COOKIE, refreshToken, REFRESH_PATH, Duration.ofMillis(refreshTtlMs)).toString());
    }

    /** Expires both cookies (same Domain/Path as when set) if the request carried either of them. */
    public void clearIfPresent(HttpServletRequest request, HttpServletResponse response) {
        if (!enabled) return;
        if (cookieValue(request, ACCESS_COOKIE) == null && cookieValue(request, REFRESH_COOKIE) == null) return;
        response.addHeader(HttpHeaders.SET_COOKIE, build(ACCESS_COOKIE, "", "/", Duration.ZERO).toString());
        response.addHeader(HttpHeaders.SET_COOKIE, build(REFRESH_COOKIE, "", REFRESH_PATH, Duration.ZERO).toString());
    }

    /** Cookie value, or null when cookies are disabled / absent / blank. */
    public String readAccessCookie(HttpServletRequest request) {
        return enabled ? cookieValue(request, ACCESS_COOKIE) : null;
    }

    public String readRefreshCookie(HttpServletRequest request) {
        return enabled ? cookieValue(request, REFRESH_COOKIE) : null;
    }

    /** CSRF marker a cross-site form/navigation cannot add without a CORS preflight. */
    public boolean hasCsrfMarker(HttpServletRequest request) {
        return XHR_VALUE.equalsIgnoreCase(request.getHeader(XHR_HEADER))
                || AUTH_MODE_COOKIE.equalsIgnoreCase(request.getHeader(AUTH_MODE_HEADER));
    }

    private ResponseCookie build(String name, String value, String path, Duration maxAge) {
        ResponseCookie.ResponseCookieBuilder b = ResponseCookie.from(name, value)
                .httpOnly(true).secure(secure).sameSite(sameSite).path(path).maxAge(maxAge);
        if (!domain.isEmpty()) b.domain(domain);
        return b.build();
    }

    private static String cookieValue(HttpServletRequest request, String name) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) return null;
        for (Cookie c : cookies) {
            if (name.equals(c.getName()) && c.getValue() != null && !c.getValue().isBlank()) return c.getValue();
        }
        return null;
    }
}
