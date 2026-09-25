package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Map;
import java.util.Set;

/**
 * TrialReadOnlyFilter — chặn mọi thao tác ghi (create/update/delete) của Center
 * Trial đã hết hạn 1 năm ("Pioneer 1-Year Free" — xem migration V20260905_01).
 *
 * WHY khoá ở tầng Filter thay vì rải check ở từng Controller/Service?
 * -> Cùng lý do PlanQuotaValidator tập trung quota: 1 nguồn duy nhất, không thể
 *    quên 1 endpoint nào đó. Khác PlanQuotaValidator (chặn THEO RESOURCE khi
 *    vượt trần), filter này chặn THEO PHƯƠNG THỨC HTTP — đơn giản hơn nhiều vì
 *    "read-only" là chặn tuyệt đối mọi ghi, không cần biết ghi cái gì.
 *
 * WHY chỉ chặn theo HTTP method (POST/PUT/PATCH/DELETE) mà không whitelist
 * từng path "an toàn"?
 * -> Rà toàn bộ controller: mọi endpoint export/PDF/Excel đều là @GetMapping
 *    (ReportController, CertificateController, AttendanceReportController...).
 *    Nên "xem + xuất" tự động lọt qua (GET không đụng filter này), "tạo/sửa/xoá"
 *    tự động bị chặn — khớp đúng yêu cầu nghiệp vụ mà không cần liệt kê path.
 *
 * EXEMPT PATHS: /api/auth/** (logout/refresh vẫn phải chạy được), /api/subscription/**
 * và /api/payments/** (Center bị khoá PHẢI trả tiền được để tự mở khoá — nếu
 * chặn luôn 2 path này thì Trial hết hạn kẹt vĩnh viễn, không ai unlock nổi).
 *
 * WHY đặt SAU JwtAuthenticationFilter?
 * -> Cần SecurityContext đã có Authentication để biết request có JWT hợp lệ;
 *    hơn nữa filter tự parse lại claims từ token (không đọc lại DB user) nên
 *    không phụ thuộc thứ tự chi tiết, nhưng đặt sau cho rõ ý đồ: auth trước,
 *    business rule sau.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class TrialReadOnlyFilter extends OncePerRequestFilter {

    private static final Set<HttpMethod> SAFE_METHODS = Set.of(HttpMethod.GET, HttpMethod.HEAD, HttpMethod.OPTIONS);

    /** Path phải luôn ghi được kể cả khi Trial bị khoá — nếu không, không ai unlock nổi. */
    private static final String[] EXEMPT_PREFIXES = {
            "/api/auth/",
            "/api/subscription/",
            "/api/payments/",
    };

    private final JwtService jwtService;
    private final PartnerRepository partnerRepository;
    private final ObjectMapper objectMapper;

    @Override
    protected void doFilterInternal(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain filterChain
    ) throws ServletException, IOException {

        if (SAFE_METHODS.contains(HttpMethod.valueOf(request.getMethod())) || isExemptPath(request.getRequestURI())) {
            filterChain.doFilter(request, response);
            return;
        }

        Integer callerPartnerId = extractPartnerId(request);
        // Null (không phải request của Partner — investor/affiliate/talent/staff-mobile
        // dùng JWT khác cấu trúc) hoặc 0 (SYSTEM_ADMIN/ACCOUNTANT/SALES) → bỏ qua.
        if (callerPartnerId == null || callerPartnerId == 0) {
            filterChain.doFilter(request, response);
            return;
        }

        try {
            if (isRootTrialLocked(callerPartnerId)) {
                writeLockedResponse(response);
                return;
            }
        } catch (Exception ex) {
            // Fail-open: lỗi tra cứu (partner không tồn tại, DB tạm trục trặc...) không
            // được làm tê liệt toàn bộ hệ thống ghi. Khớp triết lý fail-open của
            // PlanQuotaValidator khi thiếu config.
            log.warn("TrialReadOnlyFilter: lookup failed for partnerId={}, allowing request through: {}",
                    callerPartnerId, ex.getMessage());
        }

        filterChain.doFilter(request, response);
    }

    private boolean isExemptPath(String uri) {
        for (String prefix : EXEMPT_PREFIXES) {
            if (uri.startsWith(prefix)) return true;
        }
        return false;
    }

    private Integer extractPartnerId(HttpServletRequest request) {
        String authHeader = request.getHeader("Authorization");
        if (authHeader == null || !authHeader.startsWith("Bearer ")) return null;

        try {
            Object raw = jwtService.extractPartnerId(authHeader.substring(7));
            if (raw == null) return null;
            return raw instanceof Integer i ? i : Integer.parseInt(raw.toString());
        } catch (Exception ex) {
            // Token invalid/expired — để JwtAuthenticationFilter (chạy trước) đã trả 401,
            // filter này chỉ cần bỏ qua êm để không che lấp lỗi gốc.
            return null;
        }
    }

    /** Mirror PlanQuotaValidator#loadContext: zone con resolve lên Center/Complex gốc. */
    private boolean isRootTrialLocked(Integer callerPartnerId) {
        Partner caller = partnerRepository.findById(callerPartnerId).orElse(null);
        if (caller == null) return false;

        Integer rootId = caller.getParentId() != null ? caller.getParentId() : caller.getId();
        Partner root = rootId.equals(caller.getId())
                ? caller
                : partnerRepository.findById(rootId).orElse(caller);

        return Boolean.TRUE.equals(root.getTrialLocked());
    }

    private void writeLockedResponse(HttpServletResponse response) throws IOException {
        response.setStatus(HttpStatus.LOCKED.value()); // 423
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        objectMapper.writeValue(response.getWriter(), Map.of(
                "success", false,
                "code", "TRIAL_EXPIRED_READ_ONLY",
                "message", "Your 1-year trial has expired. You can still view and export data, "
                        + "but you need to upgrade your plan to keep creating/editing/deleting.",
                "status", HttpStatus.LOCKED.value()
        ));
    }
}
