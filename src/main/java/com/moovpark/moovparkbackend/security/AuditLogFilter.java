package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.services.AuditLogService;
import com.moovpark.moovparkbackend.utils.AuditChangeContext;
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
 * AuditLogFilter — ghi vết mọi thao tác GHI (POST/PUT/PATCH/DELETE) và ĐỌC (GET) có
 * JWT hợp lệ vào audit_logs. Đáp ứng yêu cầu PRD "Audit Log chống thất thoát dữ liệu"
 * (trang 13, Compliance) — điều kiện tiên quyết trước khi nói tới SOC2/ISO 27001.
 *
 * WHY thêm GET (P1-10, docs/security/ROLE-FIX-LOG.md)?
 * -> Cả 4 lỗ hổng rò chéo tenant ở ROLE-AUDIT-VERIFY.md đều là GET (vd
 *    "GET /api/certificates?partnerId=B"). Khi chỉ ghi WRITE_METHODS, Việc 1
 *    (ROLE-FIX-PLAN.md — tra access log xem quá khứ có bị khai thác chưa) không có
 *    dấu vết nào để tra, kể cả sau khi đã vá — kết luận mãi mãi là "không đủ dữ
 *    liệu". Ghi cả GET (kèm query string, xem field queryString ở record()) để lần
 *    sau có dấu vết thật trong audit_logs, không phụ thuộc access log hạ tầng (vốn
 *    không do repo này kiểm soát — Caddy trên VPS hiện không log request nào, xem
 *    ROLE-FIX-LOG.md mục "DANH SÁCH TRƯỚC RA MẮT").
 *
 * WHY không log HEAD/OPTIONS?
 * -> HEAD/OPTIONS (CORS preflight) không mang ý nghĩa nghiệp vụ và có thể rất nhiều
 *    lần/request thật — ghi vào chỉ tạo nhiễu, không giúp điều tra.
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
 * WHY chỉ log request có JWT hợp lệ (trừ đăng nhập bị từ chối, TC-A-02)?
 * -> Endpoint public (login, đăng ký, webhook, confirm-reset-password) không có
 *    partnerId để scope theo tenant, và đã có audit riêng phù hợp hơn (vd
 *    PaymentAuditLogger cho luồng thanh toán/IPN). Trộn chung vào đây sẽ vừa thiếu
 *    ngữ cảnh vừa gây nhiễu bảng audit_logs. Ngoại lệ duy nhất: đăng nhập sai/bị
 *    khoá, do controller đánh dấu qua AuditChangeContext.signInFailed (không có mật khẩu).
 */
@Component
@RequiredArgsConstructor
public class AuditLogFilter extends OncePerRequestFilter {

    private static final Set<String> LOGGED_METHODS = Set.of(
            HttpMethod.GET.name(),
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

        if (!LOGGED_METHODS.contains(request.getMethod())) {
            filterChain.doFilter(request, response);
            return;
        }

        String authHeader = request.getHeader("Authorization");
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            // Không có JWT (login/register/webhook/reset-password công khai) — xem WHY ở javadoc lớp.
            filterChain.doFilter(request, response);
            recordSignInFailure(request, response);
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
            recordSignInFailure(request, response);
            return;
        }

        filterChain.doFilter(request, response);
        if (AuditChangeContext.signInFailure(request) != null) {
            recordSignInFailure(request, response);
            return;
        }

        auditLogService.record(
                username, role, partnerId,
                request.getMethod(), request.getRequestURI(), request.getQueryString(),
                response.getStatus(),
                VnPayIpnInterceptor.resolveClientIp(request),
                AuditChangeContext.toJson(request));
    }

    private void recordSignInFailure(HttpServletRequest request, HttpServletResponse response) {
        var failure = AuditChangeContext.signInFailure(request);
        if (failure == null) return;
        auditLogService.recordSignInFailure(failure.username(), failure.reason(), request.getRequestURI(),
                response.getStatus(), VnPayIpnInterceptor.resolveClientIp(request));
    }
}
