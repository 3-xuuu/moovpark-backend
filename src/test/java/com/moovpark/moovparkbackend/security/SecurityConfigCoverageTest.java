package com.moovpark.moovparkbackend.security;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import org.springframework.security.web.access.intercept.RequestMatcherDelegatingAuthorizationManager;
import org.springframework.security.web.util.matcher.AnyRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcherEntry;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Đợt F (23/09/2026) — gate CI thường trực cho đúng lỗ hổng lớp {@code denyAll()}
 * (MỤC 2) có thể tái phát: endpoint MỚI thêm sau này mà quên khai vào bất kỳ
 * {@code requestMatchers(...)} nào trong {@link SecurityConfig} sẽ rơi thẳng
 * xuống {@code anyRequest().denyAll()} — bị chặn CỨNG với MỌI vai trò, kể cả
 * vai trò lẽ ra phải gọi được.
 *
 * <p><b>KHÁC với {@link Muc1ContractTestIT}/{@link Muc2FallbackRouteInventoryIT}</b>:
 * hai test đó so khớp path với {@link SecurityRuleSnapshot} — một BẢN CHÉP TAY
 * song song với {@code SecurityConfig}, có thể lệch nếu ai đó sửa
 * {@code SecurityConfig} mà quên cập nhật bản chép. Test này đọc thẳng
 * {@code RequestMatcherDelegatingAuthorizationManager} THẬT đang chạy trong
 * {@code securityFilterChain} bean (qua {@code AuthorizationFilter} thật lấy từ
 * {@link SecurityFilterChain#getFilters()}) — danh sách {@code mappings} nội bộ
 * của nó CHÍNH LÀ thứ Spring Security dùng để quyết định request thật, không
 * phải bản sao. Với mỗi endpoint (lấy từ {@link RequestMappingHandlerMapping}
 * thật, không parse .java bằng tay), giả lập request rồi duyệt {@code mappings}
 * ĐÚNG THỨ TỰ đăng ký (match đầu thắng — hành vi thật của
 * {@code RequestMatcherDelegatingAuthorizationManager.check()}); nếu
 * {@link RequestMatcher} khớp ĐẦU TIÊN là {@link AnyRequestMatcher#INSTANCE}
 * (singleton của {@code anyRequest()}, chỉ có thể đăng ký MỘT LẦN cuối cùng
 * trong DSL) thì endpoint đó không khớp bất kỳ rule tường minh nào phía trước —
 * chắc chắn rơi vào {@code denyAll()}.</p>
 *
 * <p>KHÔNG assert vai trò cụ thể (đó là việc của {@code Muc1ContractTestIT}) —
 * chỉ assert "có ít nhất MỘT rule tường minh nhận endpoint này trước khi tới
 * anyRequest()". Không cần DB/MockMvc/JWT nên chạy nhanh (mili giây, không phải
 * phút) — nằm trong task {@code test} chính, KHÔNG gắn {@code @Tag}, lỗi ở đây
 * CHẶN BUILD thật (khác {@code contract-baseline}/{@code known-vulnerabilities},
 * cả hai đều {@code ignoreFailures = true}).</p>
 */
class SecurityConfigCoverageTest extends RoleAuditTestSupport {

    @Autowired @Qualifier("requestMappingHandlerMapping") RequestMappingHandlerMapping handlerMapping;
    @Autowired @Qualifier("securityFilterChain") SecurityFilterChain mainChain;

    private static final Pattern PATH_VAR = Pattern.compile("\\{([^}/]+)\\}");

    @Test
    void everyEndpointHasAnExplicitRuleBeforeTheFinalDenyAll() throws Exception {
        List<RequestMatcherEntry<AuthorizationManager<RequestAuthorizationContext>>> mappings = extractMappings();

        List<String> uncovered = new ArrayList<>();
        int checked = 0;

        for (var entry : handlerMapping.getHandlerMethods().entrySet()) {
            RequestMappingInfo info = entry.getKey();
            HandlerMethod handler = entry.getValue();

            Set<String> patterns = info.getPatternValues();
            if (patterns.isEmpty()) continue;
            String pattern = patterns.iterator().next();
            // 3 chain riêng (portal/affiliate/talent) có anyRequest() CỦA RIÊNG chúng,
            // không đi qua securityFilterChain đang kiểm ở đây — loại đúng như
            // Muc1ContractTestIT/Muc2FallbackRouteInventoryIT đã làm.
            if (pattern.startsWith("/api/portal/") || pattern.startsWith("/api/affiliate/")
                    || pattern.startsWith("/api/talent/")) continue;

            var httpMethods = info.getMethodsCondition().getMethods();
            HttpMethod httpMethod = httpMethods.isEmpty() ? HttpMethod.GET
                    : HttpMethod.valueOf(httpMethods.iterator().next().name());

            String path = substitutePathVariables(pattern);
            MockHttpServletRequest req = new MockHttpServletRequest(httpMethod.name(), path);
            req.setServletPath(path);
            checked++;

            RequestMatcher firstMatch = null;
            for (var mapping : mappings) {
                if (mapping.getRequestMatcher().matches(req)) {
                    firstMatch = mapping.getRequestMatcher();
                    break;
                }
            }

            // firstMatch == null lẽ ra KHÔNG THỂ xảy ra — AnyRequestMatcher.matches() luôn
            // trả true vô điều kiện nên vòng lặp luôn dừng được ở entry cuối cùng. Coi cả
            // 2 trường hợp là "không phủ" để không có góc mù nếu Spring đổi hành vi sau này.
            if (firstMatch == AnyRequestMatcher.INSTANCE || firstMatch == null) {
                uncovered.add((firstMatch == null ? "[KHONG_KHOP_GI_CA] " : "")
                        + httpMethod + " " + pattern + "  ["
                        + handler.getMethod().getDeclaringClass().getSimpleName()
                        + "." + handler.getMethod().getName() + "]");
            }
        }

        uncovered.sort(String::compareTo);
        System.out.println("[SEC-COVERAGE] " + checked + " endpoint kiem tra, "
                + uncovered.size() + " roi vao anyRequest().denyAll() (khong khop rule tuong minh nao):");
        uncovered.forEach(u -> System.out.println("[SEC-COVERAGE][UNCOVERED] " + u));

        assertTrue(uncovered.isEmpty(), uncovered.size()
                + " endpoint khong khop bat ky requestMatchers(...) tuong minh nao trong SecurityConfig — "
                + "se bi anyRequest().denyAll() chan CUNG du dang nhap dung vai tro. "
                + "Them pattern cua chung vao mot nhom Endpoints phu hop (hoac AUTHENTICATED_FALLBACK_ROUTES "
                + "neu chi can dang nhap) TRUOC dong .anyRequest().denyAll() trong SecurityConfig. "
                + "Xem log [SEC-COVERAGE][UNCOVERED] phia tren.\n" + String.join("\n", uncovered));
    }

    /**
     * Field {@code mappings} của {@code RequestMatcherDelegatingAuthorizationManager}
     * là {@code private} — không có API public để duyệt lại danh sách rule đã đăng ký,
     * nên bắt buộc phải reflect. Đây CHÍNH LÀ danh sách Spring Security dùng thật lúc
     * request đi qua {@link AuthorizationFilter#doFilter}, không phải bản sao/suy diễn.
     */
    @SuppressWarnings("unchecked")
    private List<RequestMatcherEntry<AuthorizationManager<RequestAuthorizationContext>>> extractMappings() throws Exception {
        AuthorizationFilter filter = mainChain.getFilters().stream()
                .filter(AuthorizationFilter.class::isInstance)
                .map(AuthorizationFilter.class::cast)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "Khong tim thay AuthorizationFilter trong securityFilterChain — SecurityConfig doi cau truc?"));

        AuthorizationManager<?> manager = filter.getAuthorizationManager();
        // Micrometer observation (co actuator tren classpath) boc AuthorizationManager
        // that trong ObservationAuthorizationManager — go lop boc qua field "delegate"
        // truoc khi kiem kieu that ben trong.
        if (manager.getClass().getName().equals(
                "org.springframework.security.authorization.ObservationAuthorizationManager")) {
            Field delegateField = manager.getClass().getDeclaredField("delegate");
            delegateField.setAccessible(true);
            manager = (AuthorizationManager<?>) delegateField.get(manager);
        }
        if (!(manager instanceof RequestMatcherDelegatingAuthorizationManager)) {
            throw new IllegalStateException(
                    "AuthorizationManager khong phai RequestMatcherDelegatingAuthorizationManager: "
                            + manager.getClass() + " — SecurityConfig dung .authorizeHttpRequests() kieu khac?");
        }
        Field mappingsField = RequestMatcherDelegatingAuthorizationManager.class.getDeclaredField("mappings");
        mappingsField.setAccessible(true);
        return (List<RequestMatcherEntry<AuthorizationManager<RequestAuthorizationContext>>>) mappingsField.get(manager);
    }

    private String substitutePathVariables(String pattern) {
        Matcher m = PATH_VAR.matcher(pattern);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            String var = m.group(1).toLowerCase();
            String value = var.contains("slug") ? "test-slug" : "1";
            m.appendReplacement(sb, Matcher.quoteReplacement(value));
        }
        m.appendTail(sb);
        return sb.toString();
    }
}
