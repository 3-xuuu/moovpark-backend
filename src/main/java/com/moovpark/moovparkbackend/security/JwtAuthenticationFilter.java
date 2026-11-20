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
import java.util.Map;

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

    @Override
    protected void doFilterInternal(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain filterChain
    ) throws ServletException, IOException {

        final String authHeader = request.getHeader("Authorization");

        // Không có Bearer token → bỏ qua (sẽ bị SecurityFilterChain block nếu endpoint cần auth)
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            filterChain.doFilter(request, response);
            return;
        }

        final String jwt = authHeader.substring(7);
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
            filterChain.doFilter(request, response);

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
