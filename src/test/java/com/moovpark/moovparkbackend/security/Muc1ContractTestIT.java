package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.PartnerStatus;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpMethod;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

/**
 * Đợt E MỤC 1 — contract test 2 tầng phủ toàn bộ route (không lấy mẫu vai trò):
 *
 * <ul>
 *   <li><b>Tầng 1 (thực thi):</b> gọi HTTP THẬT qua {@code MockMvc} — đi qua đúng
 *       {@code SecurityFilterChain} + {@code @PreAuthorize} thật đang chạy trong
 *       app, không mock/không bypass gì.</li>
 *   <li><b>Tầng 2 (khai báo):</b> {@link SecurityRuleSnapshot} — chép tay, độc lập,
 *       thứ tự rule đúng như {@code SecurityConfig.java}. Endpoint không khớp rule
 *       nào ở tầng 2 thì tra tiếp {@code @PreAuthorize} THẬT trên method/class qua
 *       reflection (đọc annotation, KHÔNG chạy nó) để suy vai trò được phép.</li>
 * </ul>
 *
 * <p>Danh sách 761 endpoint (loại 3 chain riêng portal/affiliate/talent — actor
 * khác hẳn 14 role chính, xem {@code SecurityConfig} bean order 1-3) lấy trực tiếp
 * từ {@link RequestMappingHandlerMapping} thật của Spring lúc chạy — KHÔNG parse
 * lại source .java bằng tay (dễ sai, dễ lệch khi code đổi mà quên cập nhật danh
 * sách) — chỉ có {@link SecurityRuleSnapshot} (tầng 2) là chép tay có chủ đích.</p>
 *
 * <p><b>KHÔNG gửi body hợp lệ về NGHIỆP VỤ</b> (không tra id thật, không setup
 * state thật) — {@link DummyBodyFactory} chỉ điền đủ để qua {@code @Valid} (tránh
 * 400 che mất tín hiệu 403 ở method-level {@code @PreAuthorize}, xem javadoc factory).
 * Vai trò ĐÚNG có thể vẫn nhận 400/404/409/500 sau đó — CHỈ cần KHÔNG PHẢI 403.</p>
 *
 * <p><b>Bỏ qua có chủ đích</b> (log riêng, không assert): 37 endpoint multipart
 * (form-data không tự sinh được qua JSON factory — cần file part thật) và các
 * endpoint có {@code @PreAuthorize} dùng SpEL phức tạp hơn
 * {@code hasRole()}/{@code hasAnyRole()} literal (không tự parse được vai trò).</p>
 *
 * <p><b>Kết quả chạy đầu (23/09/2026):</b> 795 endpoint kiểm được, 11.130 phép so
 * khớp, 49 bỏ qua có chủ đích, {@code 1.237} lệch trên {@code 266} endpoint. QUAN
 * TRỌNG — 0 trong số đó là "vai trò đáng lẽ bị chặn nhưng lại 2xx thành công": mọi
 * lệch hướng "đáng lẽ 403" đều ra 400/401/500 (vẫn bị chặn, chỉ SAI MÃ — cùng dạng
 * lỗi với {@code GlobalExceptionHandler} đã vá ở MỤC 0-A, có vẻ còn rải rác nơi
 * khác). Hướng còn lại ("đáng lẽ qua nhưng lại 403") phần lớn là do Tầng 2 (rule
 * tĩnh) chỉ bắt được lớp permission THÔ ở URL — nhiều endpoint còn 1 lớp kiểm
 * ownership/delegation SÂU HƠN trong service (vd {@code SocialConnectionService}
 * chỉ cho root-owner dù URL-level cho phép cả nhóm STAFF_ROLES) mà Tầng 2 không
 * "nhìn" thấy được (chỉ ghi trong javadoc/comment, không phải annotation máy đọc
 * được) — CHƯA rà từng cái để phân biệt "đúng, chỉ Tầng 2 thô" khỏi "sai thật".
 * Tag {@code contract-baseline}: KHÔNG chặn build chính (giống quy ước
 * {@code known-vulnerabilities}/{@code RoleAuditVerificationIT}), chạy qua task
 * riêng {@code contractBaseline}. Backlog rà 266 endpoint — xem
 * docs/security/ROLE-FIX-LOG.md Đợt E MỤC 1.</p>
 */
@Tag("contract-baseline")
class Muc1ContractTestIT extends RoleAuditTestSupport {

    /**
     * {@code RestTemplate} thật ({@code AppConfig.restTemplate()}) KHÔNG set timeout nào
     * (JDK HttpClient mặc định — có thể treo hàng phút nếu host đích không phản hồi/bị
     * chặn egress). Test này gọi cả những endpoint có thể bắn request thật ra ngoài
     * (OneSignal/Azure/Meta/Vercel/HybeLive...) — không mock từng service riêng lẻ (quá
     * nhiều chỗ), thay vào đó ghi đè {@code RestTemplate} dùng timeout NGẮN: request thật
     * ra ngoài fail nhanh (IOException -> 500 qua GlobalExceptionHandler), vẫn đủ để kiểm
     * tầng phân quyền (chỉ cần KHÔNG PHẢI 403, không cần request đó thành công).
     */
    @org.springframework.boot.test.context.TestConfiguration
    static class FastFailRestTemplateConfig {
        @Bean
        @org.springframework.context.annotation.Primary
        RestTemplate fastFailRestTemplate() {
            var httpClient = java.net.http.HttpClient.newBuilder()
                    .connectTimeout(java.time.Duration.ofSeconds(2))
                    .build();
            var factory = new org.springframework.http.client.JdkClientHttpRequestFactory(httpClient);
            factory.setReadTimeout(java.time.Duration.ofSeconds(2));
            return new RestTemplate(factory);
        }
    }

    @Autowired @Qualifier("requestMappingHandlerMapping") RequestMappingHandlerMapping handlerMapping;
    @Autowired MockMvc mvcClient;
    @Autowired ObjectMapper json;

    private static final Pattern PATH_VAR = Pattern.compile("\\{([^}/]+)\\}");
    private static final Pattern HAS_ROLE = Pattern.compile("hasRole\\('([A-Z_]+)'\\)");
    private static final Pattern HAS_ANY_ROLE = Pattern.compile("hasAnyRole\\(([^)]+)\\)");
    private static final Pattern ROLE_LITERAL = Pattern.compile("'([A-Z_]+)'");

    @Test
    void everyEndpointRejectsRolesOutsideItsDeclaredSet() throws Exception {
        Map<String, User> principals = buildOnePrincipalPerRole();

        List<String> mismatches = new ArrayList<>();
        List<String> skipped = new ArrayList<>();
        int endpointsChecked = 0;
        int assertionsRun = 0;

        for (Map.Entry<RequestMappingInfo, HandlerMethod> entry : handlerMapping.getHandlerMethods().entrySet()) {
            RequestMappingInfo info = entry.getKey();
            HandlerMethod handler = entry.getValue();

            Set<String> patterns = info.getPatternValues();
            if (patterns.isEmpty()) continue;
            String pattern = patterns.iterator().next();
            if (isSeparateChain(pattern)) continue;

            Set<org.springframework.web.bind.annotation.RequestMethod> httpMethods = info.getMethodsCondition().getMethods();
            HttpMethod httpMethod = httpMethods.isEmpty() ? HttpMethod.GET
                    : HttpMethod.valueOf(httpMethods.iterator().next().name());

            if (isMultipart(info)) {
                skipped.add("multipart: " + httpMethod + " " + pattern);
                continue;
            }

            Set<String> expectedRoles = resolveExpectedRoles(httpMethod, pattern, handler.getMethod());
            if (expectedRoles == null) {
                skipped.add("@PreAuthorize SpEL không parse được: " + httpMethod + " " + pattern
                        + " -> " + preAuthorizeExpression(handler.getMethod()));
                continue;
            }

            if (endpointsChecked % 25 == 0) {
                System.out.println("[MỤC1][progress] endpoint #" + endpointsChecked
                        + " assertions=" + assertionsRun + " now on " + httpMethod + " " + pattern);
            }

            String url = substitutePathVariables(pattern);
            String body;
            try {
                body = buildBody(handler.getMethod());
            } catch (Exception e) {
                skipped.add("body khong serialize duoc: " + httpMethod + " " + pattern + " -> " + e);
                continue;
            }
            endpointsChecked++;

            for (Map.Entry<String, User> roleEntry : principals.entrySet()) {
                String role = roleEntry.getKey();
                User principal = roleEntry.getValue();
                boolean shouldPass = expectedRoles.contains(role);

                var req = request(httpMethod, url).header("Authorization", bearer(principal));
                if (body != null) {
                    req = req.contentType(org.springframework.http.MediaType.APPLICATION_JSON).content(body);
                }
                int status;
                try {
                    status = mvcClient.perform(req).andReturn().getResponse().getStatus();
                } catch (Exception e) {
                    mismatches.add(String.format("%s %s role=%s -> EXCEPTION %s", httpMethod, pattern, role, e));
                    continue;
                }
                assertionsRun++;

                boolean actualPass = status != 403;
                if (actualPass != shouldPass) {
                    mismatches.add(String.format(
                            "%s %s role=%s expected=%s actualStatus=%d",
                            httpMethod, pattern, role, shouldPass ? "PASS(!=403)" : "403", status));
                }
            }
        }

        System.out.println("[MỤC1] endpoints checked=" + endpointsChecked
                + " assertions=" + assertionsRun + " skipped=" + skipped.size());
        skipped.forEach(s -> System.out.println("[MỤC1][SKIP] " + s));
        mismatches.forEach(m -> System.out.println("[MỤC1][MISMATCH] " + m));

        assertTrue(mismatches.isEmpty(),
                mismatches.size() + " endpoint×role mismatch(es) — xem log [MỤC1][MISMATCH] phía trên.\n"
                        + String.join("\n", mismatches));
    }

    private boolean isSeparateChain(String pattern) {
        return pattern.startsWith("/api/portal/") || pattern.startsWith("/api/affiliate/")
                || pattern.startsWith("/api/talent/");
    }

    private boolean isMultipart(RequestMappingInfo info) {
        return info.getConsumesCondition().toString().contains("multipart/form-data");
    }

    /** Tầng 2: SecurityRuleSnapshot trước (path-based), rồi @PreAuthorize thật qua reflection. */
    private Set<String> resolveExpectedRoles(HttpMethod method, String pattern, Method javaMethod) {
        for (SecurityRuleSnapshot.Rule rule : SecurityRuleSnapshot.RULES) {
            if (rule.method() != null && rule.method() != method) continue;
            for (String rulePattern : rule.patterns()) {
                if (antMatch(rulePattern, pattern)) {
                    // Đợt E MỤC 2 sau khi bài này viết: AUTHENTICATED_FALLBACK_ROUTES
                    // (.authenticated(), ALL_ROLES) là lớp URL — @PreAuthorize (nếu có)
                    // vẫn áp ĐỘC LẬP phía sau, THU HẸP tiếp, không phải "khớp path là
                    // xong". Bug này gây ~2047 "regression" giả khi so sánh trước/sau
                    // denyAll() (23/09/2026) — chỉ coi role set của rule là CUỐI CÙNG khi
                    // nó ĐÃ hẹp hơn ALL_ROLES (rule thật từ SecurityConfig).
                    if (!rule.roles().equals(SecurityRuleSnapshot.ALL_ROLES)) {
                        return rule.roles();
                    }
                    break;
                }
            }
        }
        PreAuthorize methodAuth = javaMethod.getAnnotation(PreAuthorize.class);
        PreAuthorize classAuth = javaMethod.getDeclaringClass().getAnnotation(PreAuthorize.class);
        PreAuthorize effective = methodAuth != null ? methodAuth : classAuth;
        if (effective == null) {
            return SecurityRuleSnapshot.ALL_ROLES;
        }
        Set<String> parsed = parseRoles(effective.value());
        return parsed != null ? parsed : SecurityRuleSnapshot.ALL_ROLES;
    }

    private String preAuthorizeExpression(Method javaMethod) {
        PreAuthorize m = javaMethod.getAnnotation(PreAuthorize.class);
        PreAuthorize c = javaMethod.getDeclaringClass().getAnnotation(PreAuthorize.class);
        PreAuthorize effective = m != null ? m : c;
        return effective == null ? "(none)" : effective.value();
    }

    /** Chỉ parse hasRole('X') / hasAnyRole('A','B',...) literal — SpEL khác trả null (bỏ qua, log riêng). */
    private Set<String> parseRoles(String spel) {
        Matcher hasRole = HAS_ROLE.matcher(spel);
        if (hasRole.matches()) {
            return Set.of(hasRole.group(1));
        }
        Matcher hasAnyRole = HAS_ANY_ROLE.matcher(spel);
        if (hasAnyRole.matches()) {
            Set<String> roles = new java.util.HashSet<>();
            Matcher lit = ROLE_LITERAL.matcher(hasAnyRole.group(1));
            while (lit.find()) roles.add(lit.group(1));
            return roles.isEmpty() ? null : roles;
        }
        return null;
    }

    /** AntPathMatcher đơn giản hoá: "/**" = prefix, path chính xác = so bằng. */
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

    private String buildBody(Method method) throws Exception {
        for (Parameter p : method.getParameters()) {
            if (p.isAnnotationPresent(RequestBody.class)) {
                Object dummy = DummyBodyFactory.create(p.getType());
                return json.writeValueAsString(dummy);
            }
        }
        return null;
    }

    private Map<String, User> buildOnePrincipalPerRole() {
        Map<String, User> map = new LinkedHashMap<>();
        map.put("SYSTEM_ADMIN", user("m1-sysadmin", UserRole.SYSTEM_ADMIN));
        map.put("SYSTEM_ACCOUNTANT", user("m1-sysacct", UserRole.SYSTEM_ACCOUNTANT));
        map.put("SYSTEM_SALES", user("m1-syssales", UserRole.SYSTEM_SALES));
        map.put("SYSTEM_MARKETING", user("m1-sysmkt", UserRole.SYSTEM_MARKETING));

        Partner center = rootCenter("Muc1Center");
        map.put("CENTER", ownerUserOf(center));
        map.put("RECEPTION", staffOf(center, StaffRole.RECEPTION));
        map.put("ACADEMIC", staffOf(center, StaffRole.ACADEMIC));
        map.put("SALES", staffOf(center, StaffRole.SALES));
        map.put("ACCOUNTANT", staffOf(center, StaffRole.ACCOUNTANT));
        map.put("HR", staffOf(center, StaffRole.HR));
        map.put("GATE_SCANNER", staffOf(center, StaffRole.GATE_SCANNER));
        map.put("TEACHER", teacherOf(center));
        map.put("PARENT", parentOf(center));

        User complexOwner = user("m1-complex-owner", UserRole.COMPLEX);
        Partner complex = partnerRepository.save(Partner.builder()
                .name("Muc1Complex-" + uid()).type(PartnerType.COMPLEX)
                .userId(complexOwner.getId()).status(PartnerStatus.ACTIVATE).planName("Enterprise").build());
        map.put("COMPLEX", ownerUserOf(complex));

        Partner branch = branchOf(center, "Muc1Branch");
        map.put("PARTNER", ownerUserOf(branch));

        return map;
    }
}
