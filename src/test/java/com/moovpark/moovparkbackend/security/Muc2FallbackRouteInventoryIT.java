package com.moovpark.moovparkbackend.security;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpMethod;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Đợt E MỤC 2 (chuẩn bị {@code denyAll()} mặc định) — liệt kê ĐỦ endpoint hiện
 * CHỈ sống nhờ {@code anyRequest().authenticated()} — không path-rule (Tầng 2 ở
 * {@link SecurityRuleSnapshot}), không {@code @PreAuthorize} nào. Đây CHÍNH LÀ
 * danh sách bắt buộc phải khai tường minh TRƯỚC khi đổi mặc định sang
 * {@code denyAll()} — nếu không, mọi route dưới đây vỡ ngay lập tức (403 cứng)
 * dù trước giờ vẫn hoạt động đúng cho vai trò của nó.
 *
 * <p>KHÔNG dùng lại script bash đã dùng để tìm 13 route "mồ côi" ở MỤC 0 — script
 * đó có bug đã phát hiện (bare {@code @GetMapping} không có dấu ngoặc, ví dụ
 * {@code TrainingMaterialController.getTrainingMaterials}, bị bỏ sót vì regex
 * yêu cầu có {@code (}). Dùng lại ĐÚNG cơ chế reflection thật của
 * {@link Muc1ContractTestIT} (không đoán qua text nữa) để đảm bảo danh sách này
 * đáng tin — test KHÔNG gọi HTTP thật (không cần DB/MockMvc), chỉ liệt kê + assert
 * để log luôn hiện ra khi chạy, không cần đọc lại output file dài.</p>
 */
@Tag("contract-baseline")
class Muc2FallbackRouteInventoryIT extends RoleAuditTestSupport {

    @Autowired @Qualifier("requestMappingHandlerMapping") RequestMappingHandlerMapping handlerMapping;

    @Test
    void listEndpointsRelyingSolelyOnBareAuthenticated() {
        List<String> fallback = new ArrayList<>();

        for (var entry : handlerMapping.getHandlerMethods().entrySet()) {
            RequestMappingInfo info = entry.getKey();
            HandlerMethod handler = entry.getValue();

            Set<String> patterns = info.getPatternValues();
            if (patterns.isEmpty()) continue;
            String pattern = patterns.iterator().next();
            if (pattern.startsWith("/api/portal/") || pattern.startsWith("/api/affiliate/")
                    || pattern.startsWith("/api/talent/")) continue;

            var httpMethods = info.getMethodsCondition().getMethods();
            HttpMethod httpMethod = httpMethods.isEmpty() ? HttpMethod.GET
                    : HttpMethod.valueOf(httpMethods.iterator().next().name());

            boolean pathMatched = SecurityRuleSnapshot.RULES.stream().anyMatch(rule ->
                    (rule.method() == null || rule.method() == httpMethod)
                            && rule.patterns().stream().anyMatch(p -> antMatch(p, pattern)));
            if (pathMatched) continue;

            // WHY KHÔNG bỏ qua khi có @PreAuthorize: đó chính là bug đã gặp thật ở lần
            // chạy đầu (17 test vỡ) — @PreAuthorize là lớp NGOÀI VIỆC, chỉ chạy được SAU
            // KHI request qua được lớp URL-level. Route nào không khớp SecurityRuleSnapshot
            // đều CẦN 1 rule .authenticated() ở URL, DÙ có hay không có @PreAuthorize phía
            // sau — có @PreAuthorize thì rule .authenticated() chỉ để không bị denyAll()
            // chặn oan trước khi @PreAuthorize kịp chạy, không lặp lại logic vai trò.
            String guard = hasEffectivePreAuthorize(handler.getMethod()) ? "HAS_PREAUTHORIZE" : "NONE";
            fallback.add(guard + "\t" + httpMethod + " " + pattern + "  ["
                    + handler.getMethod().getDeclaringClass().getSimpleName()
                    + "." + handler.getMethod().getName() + "]");
        }

        fallback.sort(String::compareTo);
        System.out.println("[MUC2] " + fallback.size() + " endpoint chi song nho anyRequest().authenticated():");
        fallback.forEach(f -> System.out.println("[MUC2][FALLBACK] " + f));

        assertTrue(true, "Diagnostic only — xem log [MUC2][FALLBACK] phia tren.");
    }

    private boolean hasEffectivePreAuthorize(java.lang.reflect.Method m) {
        return m.getAnnotation(PreAuthorize.class) != null
                || m.getDeclaringClass().getAnnotation(PreAuthorize.class) != null;
    }

    private boolean antMatch(String rulePattern, String actualPattern) {
        if (rulePattern.endsWith("/**")) {
            String prefix = rulePattern.substring(0, rulePattern.length() - 3);
            return actualPattern.equals(prefix) || actualPattern.startsWith(prefix + "/");
        }
        if (rulePattern.contains("*")) {
            String regex = Pattern.quote(rulePattern).replace("*", "\\E[^/]*\\Q");
            return actualPattern.matches(regex);
        }
        return rulePattern.equals(actualPattern);
    }
}
