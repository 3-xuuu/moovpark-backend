package com.moovpark.moovparkbackend.security;

import org.springframework.http.HttpMethod;

import java.util.List;
import java.util.Set;

/**
 * Đợt E MỤC 1, Tầng 2 (khai báo) — chép lại TAY, ĐÚNG THỨ TỰ, toàn bộ chain
 * {@code .requestMatchers(...)} chính trong {@code SecurityConfig.securityFilterChain}
 * (bean thứ 4, {@code /api/portal|affiliate|talent/**} có chain riêng, KHÔNG chép ở
 * đây — xem {@link Muc1ContractTestIT}
 * phần loại trừ).
 *
 * <p>WHY chép tay thay vì đọc lại {@code SecurityConfig.java}/{@code Endpoints.java}
 * lúc test chạy: đây CHÍNH LÀ ý nghĩa "2 tầng" — tầng 1 (test) gọi HTTP thật, đi qua
 * {@code SecurityFilterChain} thật; tầng 2 (file này) là lời TUYÊN BỐ Ý ĐỊNH độc lập,
 * con người tự đọc và chép lại — nếu ai sửa thứ tự/role trong SecurityConfig mà quên
 * sửa file này, 2 tầng sẽ LỆCH NHAU và test đỏ, bắt buộc phải quyết định "sửa cái nào
 * mới đúng" thay vì âm thầm trôi. Nếu để test tự đọc lại chính SecurityConfig lúc
 * chạy thì mất hết ý nghĩa này — chỉ là echo lại chính nó, không bắt được gì.</p>
 *
 * <p>ĐÚNG THỨ TỰ ĐĂNG KÝ — {@code requestMatchers} khớp theo thứ tự, match ĐẦU thắng,
 * KHÔNG theo độ cụ thể của pattern (nhiều comment trong SecurityConfig.java đã nhắc
 * đi nhắc lại điều này, ví dụ P1-6/P0-6). Danh sách dưới PHẢI giữ đúng thứ tự đó.</p>
 */
final class SecurityRuleSnapshot {

    private SecurityRuleSnapshot() {}

    /** Toàn bộ 16 vai trò hệ thống (UserRole enum) — dùng làm "PUBLIC/AUTHENTICATED = mọi vai trò". */
    static final Set<String> ALL_ROLES = Set.of(
            "SYSTEM_ADMIN", "SYSTEM_ACCOUNTANT", "SYSTEM_SALES", "SYSTEM_MARKETING", "CENTER", "COMPLEX", "PARTNER",
            "RECEPTION", "ACADEMIC", "SALES", "ACCOUNTANT", "HR", "GATE_SCANNER", "CASHIER", "TEACHER", "PARENT");

    static final String[] STAFF_ROLES =
            {"CENTER", "COMPLEX", "PARTNER", "RECEPTION", "SALES", "ACADEMIC", "ACCOUNTANT", "HR"};

    record Rule(HttpMethod method, List<String> patterns, Set<String> roles) {
        Rule(List<String> patterns, Set<String> roles) { this(null, patterns, roles); }
    }

    private static Set<String> of(String... roles) { return Set.of(roles); }

    /**
     * ĐÚNG THỨ TỰ như {@code SecurityConfig.java} dòng ~173-311 (23/09/2026). Method
     * {@code null} = áp dụng mọi HTTP method.
     */
    static final List<Rule> RULES = List.of(
            new Rule(List.of("/actuator/health", "/actuator/health/**"), ALL_ROLES),
            new Rule(HttpMethod.POST, List.of(PUBLIC_POST()), ALL_ROLES),
            new Rule(HttpMethod.GET, List.of(PUBLIC_GET()), ALL_ROLES),

            new Rule(List.of("/api/key-configs/**", "/api/partners/admin/**", "/api/statistics/admin/**",
                    "/api/partner/teachers/admin/**", "/api/admin/talent/**", "/api/partner/affiliate/**",
                    "/api/academy/admin/**", "/api/system/ai/**", "/api/admin/franchise-catalogs/**", "/api/admin/master-franchise/**",
                    "/api/admin/tenants/*/legacy-tuition-credits", "/api/admin/tenants/*/legacy-tuition-credits/**",
                    "/api/admin/tenants/*/legacy-revenue-currency",
                    "/api/admin/tenants/*/evidence-batches", "/api/admin/evidence-batches/**",
                    "/api/admin/evidence-files/**", "/api/admin/evidence-links/**"),
                    of("SYSTEM_ADMIN")),

            // CRM email nội bộ — đứng ngay sau SYSTEM_ADMIN_ROUTES như trong SecurityConfig.
            new Rule(List.of("/api/admin/crm/**"), of("SYSTEM_ADMIN", "SYSTEM_SALES", "SYSTEM_MARKETING")),

            // L8: + ACCOUNTANT. L12: bỏ /api/statistics/center/revenue (endpoint đã xoá).
            new Rule(List.of("/api/partner/revenue", "/api/partner/revenue/**"),
                    of("CENTER", "COMPLEX", "PARTNER", "ACCOUNTANT")),

            // P3 (§10): đối soát root ↔ chi nhánh — đăng ký NGAY SAU REVENUE_ROUTES trong
            // SecurityConfig, cùng tập role.
            new Rule(List.of("/api/partner/settlements", "/api/partner/settlements/**"),
                    of("CENTER", "COMPLEX", "PARTNER", "ACCOUNTANT")),

            // docs/EXECUTIVE_DASHBOARD_PLAN.md đợt A (24/09/2026): EXECUTIVE_DASHBOARD_ROUTES
            // đứng NGAY SAU REVENUE_ROUTES và TRƯỚC PAYMENT_CHECKOUT_ROUTES trong
            // SecurityConfig (dòng ~191) — giữ đúng thứ tự đó ở đây.
            new Rule(List.of("/api/executive/**"), of("CENTER", "COMPLEX", "PARTNER", "SYSTEM_ADMIN")),

            new Rule(List.of("/api/payments/checkout/**"), of("CENTER", "COMPLEX", "PARTNER")),

            new Rule(List.of("/api/statistics/center/**", "/api/partners/center/**"),
                    of("COMPLEX", "CENTER", "PARTNER", "ACADEMIC", "RECEPTION")),

            new Rule(List.of("/api/statistics/partner/**"),
                    of("PARTNER", "CENTER", "COMPLEX", "ACADEMIC", "RECEPTION", "SALES")),

            new Rule(List.of("/api/partner/job-posts", "/api/partner/job-posts/**"),
                    of("HR", "CENTER", "COMPLEX", "PARTNER")),

            new Rule(List.of("/api/partner/leads", "/api/partner/leads/**"),
                    of("SALES", "CENTER", "COMPLEX", "PARTNER")),

            new Rule(List.of("/api/admin/guest-orders", "/api/admin/guest-orders/**",
                    "/api/event-registrations/**"), of("RECEPTION", "CENTER", "COMPLEX", "PARTNER")),

            new Rule(List.of("/api/admin/vat-invoice-requests", "/api/admin/vat-invoice-requests/**"),
                    of("ACCOUNTANT", "CENTER", "COMPLEX", "PARTNER")),

            new Rule(List.of("/api/partner/classes", "/api/partner/classes/**",
                    "/api/partner/students", "/api/partner/students/**",
                    "/api/partner/import-jobs", "/api/partner/import-jobs/**",
                    "/api/partner/migration", "/api/partner/migration/**"),
                    of("CENTER", "COMPLEX", "PARTNER", "RECEPTION", "SALES", "ACADEMIC")),

            new Rule(List.of("/api/course-data", "/api/course-data/**"),
                    of("CENTER", "COMPLEX", "PARTNER", "ACADEMIC")),

            new Rule(HttpMethod.GET, List.of("/api/partner/bank-accounts/for-payment"),
                    of("CENTER", "COMPLEX", "PARTNER", "RECEPTION", "SALES", "ACCOUNTANT")),

            new Rule(List.of("/api/partner/bank-accounts", "/api/partner/bank-accounts/**"),
                    of("CENTER", "COMPLEX", "PARTNER", "ACCOUNTANT")),

            new Rule(List.of("/api/faqs", "/api/faqs/**", "/api/testimonials", "/api/testimonials/**",
                    "/api/gallery-images", "/api/gallery-images/**", "/api/safety-pillars", "/api/safety-pillars/**",
                    "/api/stats", "/api/stats/**", "/api/about-page", "/api/about-page/**",
                    "/api/blog", "/api/blog/**", "/api/ai-suggested-questions", "/api/ai-suggested-questions/**",
                    "/api/franchise-page", "/api/franchise-page/**",
                    "/api/admin/franchise-inquiries", "/api/admin/franchise-inquiries/**"),
                    of("CENTER", "COMPLEX")),

            new Rule(List.of("/api/partner/manual-payment-proofs", "/api/partner/manual-payment-proofs/**"),
                    of("CENTER", "COMPLEX", "PARTNER", "RECEPTION", "ACCOUNTANT")),

            new Rule(List.of("/api/partner/collection/**"),
                    of("CENTER", "COMPLEX", "PARTNER", "RECEPTION", "ACCOUNTANT")),

            new Rule(List.of("/api/partner/finance-settings"),
                    of("CENTER", "COMPLEX", "PARTNER", "RECEPTION", "ACCOUNTANT", "SALES", "ACADEMIC", "HR")),

            // L9: xác nhận thanh toán học phí mở thêm ACCOUNTANT — đứng TRƯỚC luật registrations.
            new Rule(HttpMethod.POST, List.of("/api/partner/registrations/confirm-invoice"),
                    of("CENTER", "COMPLEX", "PARTNER", "RECEPTION", "SALES", "ACCOUNTANT")),

            new Rule(List.of("/api/partner/registrations", "/api/partner/registrations/**",
                    "/api/partner/tuition-plans", "/api/partner/tuition-plans/**"),
                    of("CENTER", "COMPLEX", "PARTNER", "RECEPTION", "SALES")),

            new Rule(List.of("/api/partner/payroll/me", "/api/partner/payroll/me/**"),
                    of("CENTER", "COMPLEX", "PARTNER", "RECEPTION", "SALES", "ACADEMIC", "ACCOUNTANT", "HR", "TEACHER")),

            new Rule(List.of("/api/partner/kpi", "/api/partner/kpi/**",
                    "/api/partner/message-templates", "/api/partner/message-templates/**",
                    "/api/partner/chat", "/api/partner/chat/**",
                    "/api/partner/me/context", "/api/partner/branches",
                    "/api/partner/social", "/api/partner/social/**",
                    "/api/partner/payroll", "/api/partner/payroll/**"), of(STAFF_ROLES)),

            new Rule(List.of("/api/partner/teachers", "/api/partner/teachers/**"),
                    of("CENTER", "COMPLEX", "PARTNER", "RECEPTION", "SALES", "ACADEMIC", "HR", "SYSTEM_ADMIN")),

            new Rule(List.of("/api/partner/teacher-assignments", "/api/partner/teacher-assignments/**"),
                    of("PARTNER", "ACADEMIC")),

            new Rule(HttpMethod.GET, List.of("/api/partner/invoices"),
                    of("CENTER", "COMPLEX", "PARTNER", "ACCOUNTANT", "RECEPTION")),

            new Rule(List.of("/api/partner/invoices", "/api/partner/invoices/**"),
                    of("CENTER", "COMPLEX", "PARTNER", "ACCOUNTANT")),

            new Rule(List.of("/api/partner/audit-logs", "/api/partner/audit-logs/**"),
                    of("CENTER", "COMPLEX", "PARTNER")),

            new Rule(List.of("/api/partner/data-deletion-requests", "/api/partner/data-deletion-requests/**"),
                    of("CENTER", "COMPLEX", "PARTNER")),

            new Rule(List.of("/api/me/onboarding", "/api/me/onboarding/**"), of("CENTER")),

            new Rule(List.of("/api/devices", "/api/devices/**"), of("TEACHER", "PARENT")),

            new Rule(List.of("/api/app/chat/**"),
                    of("TEACHER", "PARENT", "CENTER", "COMPLEX", "PARTNER", "RECEPTION", "SALES",
                            "ACADEMIC", "ACCOUNTANT", "SYSTEM_ADMIN")),

            new Rule(List.of("/api/app/**"), of("TEACHER", "PARENT")),

            new Rule(List.of("/api/moovpass/scan-dashboard", "/api/moovpass/scan-dashboard/**",
                    "/api/moovpass/lookup", "/api/moovpass/lookup/**"),
                    of("CENTER", "COMPLEX", "PARTNER", "RECEPTION", "GATE_SCANNER")),

            new Rule(HttpMethod.POST,List.of("/api/partner/moovpass-topup-requests/*/pay-with-credit"),
                    of("CENTER", "COMPLEX", "PARTNER", "RECEPTION", "SALES", "ACCOUNTANT")),

            new Rule(HttpMethod.GET,List.of("/api/partner/moovpass-topup-requests/approved"),
                    of("CENTER", "COMPLEX", "PARTNER", "RECEPTION", "SALES", "ACCOUNTANT")),

            new Rule(HttpMethod.POST,List.of("/api/partner/tuition-charges/*/pay-with-credit",
                    "/api/partner/tuition-charges/*/pay-with-credit-and-cash",
                    "/api/partner/tuition-charges/*/installment-collections"),
                    of("CENTER", "COMPLEX", "PARTNER", "RECEPTION", "SALES", "ACCOUNTANT")),

            new Rule(HttpMethod.GET,List.of("/api/partner/tuition-charges/*/installment-balance",
                    "/api/partner/registrations/*/installment-balance"),
                    of("CENTER", "COMPLEX", "PARTNER", "RECEPTION", "SALES", "ACCOUNTANT")),

            new Rule(List.of("/api/partner/moovpass-keys", "/api/partner/moovpass-keys/**",
                    "/api/partner/moovpass-topup-requests", "/api/partner/moovpass-topup-requests/**",
                    "/api/moovpass/keys", "/api/moovpass/keys/**",
                    "/api/moovpass/scan-history", "/api/moovpass/scan-history/**"),
                    of("CENTER", "COMPLEX", "PARTNER", "RECEPTION")),

            new Rule(List.of("/api/partner/moovpass-keys", "/api/partner/moovpass-keys/**",
                    "/api/partner/tenant-map", "/api/partner/tenant-map/**",
                    "/api/partner/custom-domain", "/api/partner/custom-domain/**",
                    "/api/certificate-templates", "/api/certificate-templates/**",
                    "/api/moovpass", "/api/moovpass/**",
                    "/api/partners/*/dashboard", "/api/partners/*/dashboard/**",
                    "/api/subscription/promo", "/api/subscription/promo/**"), of(STAFF_ROLES)),

            new Rule(HttpMethod.GET, List.of("/api/certificates", "/api/certificates/all", "/api/certificates/search"),
                    of(STAFF_ROLES)),

            new Rule(HttpMethod.GET, List.of("/api/reports", "/api/reports/page"),
                    of("CENTER", "COMPLEX", "PARTNER", "RECEPTION", "SALES", "ACADEMIC", "ACCOUNTANT", "HR", "TEACHER")),

            // Đợt E MỤC 0
            new Rule(List.of("/api/ai/**"), of(STAFF_ROLES)),
            new Rule(List.of("/api/partner/tenant-info/**", "/api/partner/legal-pages",
                    "/api/partner/legal-pages/**"), of("CENTER", "COMPLEX")),
            new Rule(List.of("/api/support/chat/inbox"), of("SYSTEM_ADMIN")),
            new Rule(List.of("/api/support/chat/my-room"),
                    of("TEACHER", "PARENT", "CENTER", "COMPLEX", "PARTNER", "RECEPTION", "SALES",
                            "ACADEMIC", "ACCOUNTANT", "HR", "GATE_SCANNER")),
            new Rule(List.of("/api/academy/**"),
                    of("TEACHER", "PARENT", "CENTER", "COMPLEX", "PARTNER", "RECEPTION", "SALES",
                            "ACADEMIC", "ACCOUNTANT", "HR", "GATE_SCANNER", "SYSTEM_ADMIN",
                            "SYSTEM_ACCOUNTANT", "SYSTEM_SALES")),

            // Đợt E MỤC 2: 219 route .authenticated() (không hasAnyRole) — tham chiếu THẲNG
            // mảng thật thay vì chép tay, vì mảng này TỰ THÂN được sinh cơ học từ
            // Muc2FallbackRouteInventoryIT (không phải "ý định" con người tự tay khai như
            // các rule ở trên) — không mất ý nghĩa "Tầng 2 độc lập" vì phần "độc lập" nằm ở
            // chỗ mảng NÀY (Endpoints.java) và tool sinh ra nó khác hẳn cơ chế
            // AuthorizationManager thật đang chạy trong SecurityConfig lúc dispatch request.
            new Rule(List.of(Endpoints.AUTHENTICATED_FALLBACK_ROUTES), ALL_ROLES)
    );

    private static String[] PUBLIC_GET() {
        return new String[]{
                "/api/public/tenants/**", "/api/public/job-posts/**", "/api/public/job-categories/**",
                "/api/public/ai-context/**", "/api/public/schedules/**", "/api/public/faqs/**",
                "/api/public/blog/**", "/api/public/academy/**", "/api/public/franchise/**",
                "/api/public/about/**", "/api/public/testimonials/**", "/api/public/stats/**",
                "/api/public/gallery-images/**", "/api/public/safety-pillars/**",
                "/api/public/ai-suggested-questions/**", "/api/subscription/ipn/vnpay", "/api/vnpay/ipn",
                "/api/payments/ipn/vnpay", "/api/partner/tuition-payment-provider/webhook/vnpay/{partnerId}",
                "/v3/api-docs/**", "/v3/api-docs.yaml", "/swagger-ui/**", "/swagger-ui.html", "/actuator/health",
                "/api/public/passes/**", "/api/public/meta/webhook", "/api/public/event-tickets/**",
                "/api/public/subscription/**", "/ws/chat/**", "/api/auth/confirm-reset-password", "/error",
        };
    }

    private static String[] PUBLIC_POST() {
        return new String[]{
                "/api/public/ai/**", "/api/auth/token", "/api/auth/token/refresh", "/api/auth/token/revoke",
                "/api/auth/app/login", "/api/auth/web/login", "/api/auth/academy/login",
                "/api/auth/reset-password", "/api/auth/app/activate", "/api/auth/app/activate/resend",
                "/api/auth/web/reset-password", "/api/partners/register", "/api/partners/create-account",
                "/api/subscription/webhook/stripe", "/api/subscription/callback/vnpay",
                "/api/subscription/callback/stripe", "/api/payments/callback/vnpay", "/api/payments/callback/stripe",
                "/api/payments/webhook/stripe", "/api/partner/tuition-payment-provider/webhook/payos/{partnerId}",
                "/api/partner/tuition-payment-provider/webhook/stripe/{partnerId}",
                "/api/public/tenants/{slug}/franchise-inquiries", "/api/public/tenants/{slug}/leads",
                "/api/public/tenants/{slug}/leads/webhook", "/api/public/meta/webhook",
                "/api/public/tenants/{slug}/orders", "/api/public/guest-orders/{orderId}/payment-intent",
                "/api/public/testimonials/{partnerId}/submit", "/api/public/events/{eventId}/register",
                "/api/public/teachers/apply", "/api/contact", "/api/public/affiliate/clicks",
                "/api/public/affiliate/register", "/api/public/talent/employer-inquiries",
        };
    }
}
