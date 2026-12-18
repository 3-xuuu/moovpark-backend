package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.repositories.StaffRepository;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.security.SignatureException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Collections;
import java.util.Enumeration;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * JwtAuthenticationFilter — intercept mọi request, validate Bearer token.
 *
 * FLOW:
 *   1. Đọc Authorization header: "Bearer <token>"
 *   2. Extract username từ token claims
 *   3. Load UserDetails từ DB
 *   4. Validate token (signature + expiry + type == "access")
 *   5. Set SecurityContext → downstream có thể đọc principal
 *
 * WHY OncePerRequestFilter:
 *   Đảm bảo filter chỉ chạy 1 lần per request (không bị gọi lại trong forward/include).
 *
 * WHY reject refresh token ở đây:
 *   Refresh token chỉ được dùng tại endpoint /api/auth/refresh.
 *   Nếu client dùng refresh token để gọi API thông thường → return 401.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final UserDetailsService userDetailsService;
    private final ObjectMapper objectMapper;
    private final StaffRepository staffRepository;
    private final AuthCookieService authCookieService;

    @Override
    protected void doFilterInternal(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain filterChain
    ) throws ServletException, IOException {

        final String authHeader = request.getHeader("Authorization");
        final boolean hasBearer = authHeader != null && authHeader.startsWith("Bearer ");
        // Cookie session only when there is NO Bearer header: Bearer clients (mobile, scripts, current web)
        // follow the exact old path.
        final String cookieJwt = hasBearer || isCookieExemptPath(request.getRequestURI())
                ? null : authCookieService.readAccessCookie(request);

        // Không có Bearer token và không có cookie phiên → bỏ qua (sẽ bị SecurityFilterChain block nếu endpoint cần auth)
        if (!hasBearer && cookieJwt == null) {
            filterChain.doFilter(request, response);
            return;
        }

        // CSRF: browsers attach cookies to cross-site requests on their own, Authorization headers they do
        // not. For a cookie-authenticated unsafe request demand a header a cross-site form cannot send
        // (custom header => CORS preflight). Reject loudly; never fall back to anonymous for a present cookie.
        if (cookieJwt != null && !isSafeMethod(request.getMethod()) && !authCookieService.hasCsrfMarker(request)) {
            writeErrorResponse(response, HttpStatus.FORBIDDEN,
                    "Missing X-Requested-With header for cookie-authenticated request.");
            return;
        }

        final String jwt = hasBearer ? authHeader.substring(7) : cookieJwt;
        HttpServletRequest downstream = request;
        if (cookieJwt != null) {
            // TrialReadOnlyFilter, AuditLogFilter and some controllers read the Authorization header directly;
            // present the cookie token as Bearer to them so a cookie session cannot dodge the trial lock/audit.
            downstream = new BearerHeaderRequest(request, "Bearer " + cookieJwt);
        }
        boolean chainInvoked = false;

        try {
            final String username = jwtService.extractUsername(jwt);

            // Chỉ set authentication nếu chưa có (tránh duplicate)
            if (username != null && SecurityContextHolder.getContext().getAuthentication() == null) {

                // Refresh token không được dùng để truy cập API resource
                if (!jwtService.isAccessToken(jwt)) {
                    writeErrorResponse(response, HttpStatus.UNAUTHORIZED,
                            "Refresh token cannot be used for API access.");
                    return;
                }

                UserDetails userDetails = userDetailsService.loadUserByUsername(username);

                // P1-4 (ROLE-AUDIT, 22/09/2026): chữ ký + hết hạn hợp lệ không đủ — token
                // của một tài khoản/nhân viên VỪA BỊ KHOÁ vẫn còn hạn, vẫn ký đúng. Phải
                // đọc trạng thái LIVE từ DB mỗi request. Hai kiểm tra riêng (không gộp vào
                // isTokenValid — đó là hàm thuần JWT, không chạm DB):
                //   - userDetails.isEnabled(): map users.is_active (User implements
                //     UserDetails trực tiếp) — khoá cả tài khoản (Center/Partner/Teacher tự
                //     khoá mình, SYSTEM_ADMIN khoá tài khoản...).
                //   - staff.isActive: StaffServiceImpl.toggleStatus giờ đồng bộ cả
                //     users.is_active (xem WHY ở đó) NÊN về lý thuyết check users.is_active
                //     ở trên đã đủ — nhưng kiểm thêm trực tiếp staffs.is_active phòng
                //     trường hợp một đường ghi khác (nay hoặc sau này) đổi staffs.is_active
                //     mà quên đồng bộ ngược lại users, JWT vẫn bị chặn đúng thay vì âm thầm
                //     lọt qua.
                boolean accountDisabled = !userDetails.isEnabled();
                boolean staffDisabled = userDetails instanceof User u
                        && staffRepository.findByUserId(u.getId())
                                .map(staff -> !staff.isActive())
                                .orElse(false);
                if (accountDisabled || staffDisabled) {
                    writeErrorResponse(response, HttpStatus.UNAUTHORIZED,
                            "Account has been deactivated.");
                    return;
                }

                if (userDetails instanceof User u && jwtService.isRevoked(jwt, u)) {
                    writeErrorResponse(response, HttpStatus.UNAUTHORIZED, "Token has been revoked. Please log in again.");
                    return;
                }

                if (jwtService.isTokenValid(jwt, userDetails)) {
                    // Tạo authentication object với authorities từ UserDetails
                    UsernamePasswordAuthenticationToken authToken =
                            new UsernamePasswordAuthenticationToken(
                                    userDetails,
                                    null,
                                    userDetails.getAuthorities()
                            );
                    authToken.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                    SecurityContextHolder.getContext().setAuthentication(authToken);

                    log.trace("Authenticated user: {}, path: {}", username, request.getRequestURI());
                }
            }

            chainInvoked = true;
            filterChain.doFilter(downstream, response);

        } catch (ExpiredJwtException ex) {
            log.debug("JWT expired for request: {}", request.getRequestURI());
            writeErrorResponse(response, HttpStatus.UNAUTHORIZED, "Token has expired. Please refresh.");
        } catch (SignatureException | MalformedJwtException ex) {
            log.warn("Invalid JWT: {}", ex.getMessage());
            writeErrorResponse(response, HttpStatus.UNAUTHORIZED, "Invalid token.");
        } catch (UsernameNotFoundException ex) {
            // Token ký đúng nhưng của loại tài khoản khác (parent/investor/affiliate...) gửi vào chain dùng
            // UserDetailsService riêng: không tra ra chủ token → 401, không phải 500.
            log.debug("JWT subject unknown to this chain for request: {}", request.getRequestURI());
            // Endpoint công khai không cần danh tính: ứng viên Talent đã đăng nhập (token của chain khác) gửi kèm
            // Authorization khi xem tin /api/public/** thì cứ coi như khách, đừng 401 (client còn xoá phiên vì 401).
            if (!chainInvoked && request.getRequestURI().startsWith("/api/public/")) {
                filterChain.doFilter(request, response);
                return;
            }
            writeErrorResponse(response, HttpStatus.UNAUTHORIZED, "Invalid token.");
        } catch (Exception ex) {
            // Never log ex.getMessage(): it can contain the submitted email/username.
            log.error("JWT filter error: {}", ex.getClass().getSimpleName());
            writeErrorResponse(response, HttpStatus.INTERNAL_SERVER_ERROR, "Authentication error.");
        }
    }

    /**
     * Token/login endpoints never authenticate from mp_at: a stale or revoked access cookie would otherwise
     * 401 the very refresh/login/logout call that is meant to replace it. They authenticate by body or mp_rt.
     */
    private static boolean isCookieExemptPath(String uri) {
        // /api/auth/token/info is the exception (TC-I-01): it is a plain authenticated READ that the web guard calls on
        // every page load to learn the session claims. Exempting it made every cookie session 401 on reload.
        return uri != null && ((uri.startsWith("/api/auth/token") && !uri.equals("/api/auth/token/info"))
                || uri.equals("/api/auth/web/login") || uri.equals("/api/auth/app/login")
                || uri.equals("/api/auth/academy/login")
                || uri.startsWith("/api/portal/catalogs/"));
    }

    private static boolean isSafeMethod(String method) {
        return "GET".equalsIgnoreCase(method) || "HEAD".equalsIgnoreCase(method)
                || "OPTIONS".equalsIgnoreCase(method) || "TRACE".equalsIgnoreCase(method);
    }

    /** Request view that reports a synthetic Authorization header (cookie session -> Bearer). */
    private static final class BearerHeaderRequest extends HttpServletRequestWrapper {
        private final String value;

        BearerHeaderRequest(HttpServletRequest request, String value) {
            super(request);
            this.value = value;
        }

        @Override
        public String getHeader(String name) {
            return "Authorization".equalsIgnoreCase(name) ? value : super.getHeader(name);
        }

        @Override
        public Enumeration<String> getHeaders(String name) {
            return "Authorization".equalsIgnoreCase(name) ? Collections.enumeration(List.of(value)) : super.getHeaders(name);
        }

        @Override
        public Enumeration<String> getHeaderNames() {
            Set<String> names = new LinkedHashSet<>(Collections.list(super.getHeaderNames()));
            names.add("Authorization");
            return Collections.enumeration(names);
        }
    }

    /** Ghi JSON error response — thay vì throw exception làm lộ stack trace */
    private void writeErrorResponse(HttpServletResponse response, HttpStatus status, String message)
            throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        objectMapper.writeValue(response.getWriter(), Map.of(
                "success", false,
                "message", message,
                "status", status.value()
        ));
    }
}
