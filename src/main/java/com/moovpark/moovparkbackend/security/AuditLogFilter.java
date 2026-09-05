package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.services.AuditLogService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpMethod;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Set;

/**
 * AuditLogFilter — ghi vết mọi thao tác GHI (POST/PUT/PATCH/DELETE) vào
 * audit_logs. Đáp ứng yêu cầu PRD "Audit Log chống thất thoát dữ liệu"
 * (trang 13, Compliance) — điều kiện tiên quyết trước khi nói tới SOC2/ISO 27001.
 *
 * WHY đặt TRƯỚC TrialReadOnlyFilter trong chain (xem SecurityConfig)?
 * -> Phải bọc NGOÀI TrialReadOnlyFilter để response.getStatus() đọc được SAU
 *    khi filter đó (có thể) trả 423 — audit log cần ghi lại CẢ những lần bị
 *    chặn (tín hiệu hữu ích: ai cố ghi khi đã bị khoá).
 *
 * WHY không chặn/sửa gì ở đây, chỉ quan sát rồi log?
 * -> Đây là filter audit thuần, không phải authorization — không được phép có
 *    side-effect nào ngoài ghi log, tránh lẫn 2 trách nhiệm khác nhau vào 1 chỗ.
 *
 * WHY chỉ log request có JWT hợp lệ (bỏ qua login/register)?
 * -> Endpoint public (login, đăng ký, webhook) không có partnerId để scope theo
 *    tenant, và đã có audit riêng phù hợp hơn (vd AuthServiceImpl log thất bại
 *    đăng nhập, PaymentAuditLogger cho luồng thanh toán/IPN). Trộn chung vào
 *    đây sẽ vừa thiếu ngữ cảnh vừa gây nhiễu bảng audit_logs.
 */
@Component
@RequiredArgsConstructor
public class AuditLogFilter extends OncePerRequestFilter {

    private static final Set<String> WRITE_METHODS = Set.of(
            HttpMethod.POST.name(), HttpMethod.PUT.name(),
            HttpMethod.PATCH.name(), HttpMethod.DELETE.name());

    private final JwtService jwtService;
    private final AuditLogService auditLogService;

    @Override
    protected void doFilterInternal(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain filterChain
    ) throws ServletException, IOException {

        if (!WRITE_METHODS.contains(request.getMethod())) {
            filterChain.doFilter(request, response);
            return;
        }

        String authHeader = request.getHeader("Authorization");
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            // Không có JWT (login/register/webhook công khai) — xem WHY ở javadoc lớp.
            filterChain.doFilter(request, response);
            return;
        }

        String jwt = authHeader.substring(7);
        String username;
        String role;
        Integer partnerId;
        try {
            username = jwtService.extractUsername(jwt);
            role = jwtService.extractRole(jwt);
            Object rawPartnerId = jwtService.extractPartnerId(jwt);
            partnerId = rawPartnerId == null ? null
                    : (rawPartnerId instanceof Integer i ? i : Integer.parseInt(rawPartnerId.toString()));
        } catch (Exception ex) {
            // Token invalid/expired — JwtAuthenticationFilter (chạy trước) đã xử lý 401,
            // filter này chỉ bỏ qua êm để không che lấp lỗi gốc.
            filterChain.doFilter(request, response);
            return;
        }

        filterChain.doFilter(request, response);

        auditLogService.record(
                username, role, partnerId,
                request.getMethod(), request.getRequestURI(),
                response.getStatus(),
                VnPayIpnInterceptor.resolveClientIp(request));
    }
}
