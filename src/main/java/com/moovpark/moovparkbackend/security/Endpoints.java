/*
 * @(#) Endpoints.java    1.0     4/21/2026
 *
 * Copyright (c) 2026 IUH. All rights reserved.
 */

package com.moovpark.moovparkbackend.security;

/**
 * Quản lý tập trung các endpoint của hệ thống.
 * Phân loại rõ ràng Public/Authenticated/Admin.
 *
 * @author: Tran Tan Dat
 * @version: 1.1
 */
public class Endpoints {

    // ──────────────────── PUBLIC GET ROUTES ────────────────────
    public static final String[] PUBLIC_GET_ENDPOINTS = {
            // ĐÃ GỠ "/api/kidsmoov/partners": endpoint chết từ commit 75056b7 (tách
            //   KidsmoovController). Chức năng chuyển sang GET /api/partners/active.
            //   Whitelist trỏ vào path không còn handler → chỉ gây nhiễu.
            "/api/public/tenants/**",
            // Form công khai do marketing tạo trong CRM (Phase F): đọc định nghĩa form. Xem CrmFormPublicController.
            "/api/public/crm/forms/**",
            // Trang xác nhận huỷ đăng ký chiến dịch CRM (GET chỉ hiện nút, không huỷ). Xem CrmUnsubscribeController.
            "/api/public/crm/unsubscribe",
            // Xác nhận đồng ý nhận bản tin (double opt-in): công khai, bảo mật bằng token HMAC trong link. Xem CrmConfirmController.
            "/api/public/crm/confirm-newsletter",
            // Khách mở link báo giá Phase D. Bảo mật = token HMAC trong path, kiểm ở CrmQuoteService.
            "/api/crm/quotes/public/**",
            // Meta xác minh webhook WhatsApp Cloud API (GET hub.challenge); token kiểm trong CrmWhatsAppWebhookController.
            "/api/public/webhooks/whatsapp",
            "/api/public/certificates/**", // tra cứu chứng chỉ theo mã (L4) — chỉ tên, khoá, ngày, trung tâm
            "/api/public/report-cards/**", // tra cứu chữ ký và dấu vân tay; không trả điểm/nhận xét
            "/api/public/job-posts/**", // talent.moovpark.com — browse job listing (Search + GET by slug)
            "/api/public/job-categories/**", // taxonomy nganh nghe — dung chung talent site + form Staff/Teacher trong /admin
            "/api/public/talent/centers", "/api/public/talent/centers/*",
            // Tìm việc kiểu JobsGo: search + facet, chi tiết theo id, catalog bộ lọc, feed sitemap.
            "/api/public/talent/jobs/search", "/api/public/talent/jobs/slugs", "/api/public/talent/jobs/*",
            "/api/public/talent/catalog", "/api/public/talent/seo-landing", "/api/public/talent/seo-landing/noindex",
            // Bảng tin lớp phụ huynh đăng (Phase 2c): danh sách, chi tiết theo slug/id, và trang quản lý của phụ huynh
            // (bảo mật = token trong path, kiểm ở TalentClassTokenService). DTO công khai không có liên hệ phụ huynh.
            "/api/public/talent/classes", "/api/public/talent/classes/*", "/api/public/talent/classes/respond/*",
            "/api/public/talent/tutors", "/api/public/talent/tutors/*", // hồ sơ gia sư công khai (opt-in), không lộ liên hệ
            // Gia sư đồng ý đăng hộ: bảo mật = token trong path (SHA-256 ở DB), kiểm ở TalentRosterConsentService.
            "/api/public/talent/roster/consent/*",
            // Huỷ thư báo tin mới: bảo mật = token HMAC trong link thư, kiểm ở TalentAlertTokens.
            "/api/public/talent/alerts/unsubscribe",
            "/api/public/talent/files", // CV / chứng chỉ ứng viên: link có chữ ký HMAC, hết hạn 15 phút (TalentFileLinks)
            "/api/public/talent/fee-rate", // muc phi Talent mac dinh — trang "Danh cho trung tam" tren talent.moovpark.com
            "/api/public/ai-context/**", // Moov AI đọc context per-partner (gate service-key ở controller)
            "/api/public/schedules/**",
            "/api/schedules/by-class/**", // TC-J-267: public class timetable (anonymous gets PII-safe DTO)
            "/api/public/faqs/**",
            "/api/public/blog/**",
            "/api/public/academy/**", // catalog + landing academy.moovpark.com (chưa đăng nhập)
            "/api/public/franchise/**",
            "/api/public/about/**",
            "/api/public/testimonials/**",
            "/api/public/stats/**",
            "/api/public/gallery-images/**",
            "/api/public/safety-pillars/**",
            // Câu hỏi gợi ý AI cho widget chat công khai trên landing page — đọc, keyed
            //   theo partnerId trong path, cùng mẫu với /api/public/tenants/**. Trước
            //   Đợt E route này KHÔNG có mặt ở đây, rơi vào anyRequest().authenticated()
            //   — không sai (chỉ bắt buộc đăng nhập oan cho 1 API công khai) nhưng cũng
            //   không đúng ý đồ, và là 1 trong 41 route "mồ côi" phát hiện ở Đợt E Bước 1.
            "/api/public/ai-suggested-questions/**",
            "/api/subscription/ipn/vnpay", // legacy — giữ để không vỡ tích hợp cũ
            "/api/vnpay/ipn",              // legacy
            // VNPAY IPN server-to-server gọi KHÔNG kèm JWT → BẮT BUỘC public ở
            // tầng Security. Bảo mật chuyển sang 2 lớp khác: (1) HMAC-SHA512 verify
            // trong gateway, (2) IP whitelist enforce ở VnPayIpnInterceptor.
            // Path này khớp PaymentController.ipnVnPay @GetMapping("/ipn/vnpay").
            "/api/payments/ipn/vnpay",
            // VNPAY IPN thu HOC PHI per-tenant — KHAC HAN dong tren (do la subscription
            // cua MoovPark, merchant chung). Day la merchant RIENG cua tung center.
            // Bao mat = HMAC-SHA512 verify bang hashSecret CUA CENTER trong
            // VnPayTuitionGateway.verifyWebhook; {partnerId} tren path chi de biet lay
            // credential nao ra giai ma, KHONG phai rao chan.
            // KHONG di qua VnPayIpnInterceptor (IP whitelist) — interceptor do gan cho
            // duong subscription; xem javadoc TuitionPaymentProviderController.vnpayWebhook.
            "/api/partner/tuition-payment-provider/webhook/vnpay/{partnerId}",
            "/v3/api-docs/**",
            // "/v3/api-docs/**" KHÔNG khớp biến thể YAML (path chính xác
            //   "/v3/api-docs.yaml", không có "/" trước ".yaml") — phát hiện ở Đợt E
            //   MỤC 2 khi liệt kê route rơi vào anyRequest().authenticated() để chuẩn
            //   bị đổi mặc định sang denyAll(). Không nhạy cảm (cùng dữ liệu OpenAPI
            //   JSON đã public), chỉ là thiếu sót khiến Swagger UI xin YAML bị đòi login.
            "/v3/api-docs.yaml",
            "/swagger-ui/**",
            // Thiếu dấu "/" đầu thì Spring Security log WARN mỗi lần khởi động và
            //   bản sau sẽ ném exception. Đuôi "/" thừa cũng khiến pattern không
            //   khớp chính "/swagger-ui.html".
            "/swagger-ui.html",
            "/actuator/health",
            // Trang lỗi mặc định của Spring Boot (BasicErrorController) — request lỗi
            //   (404/500...) forward nội bộ tới "/error" để dựng response, filter chain
            //   security vẫn chạy lại cho forward này. Đợt E MỤC 2: nếu để rơi vào
            //   denyAll() mặc định, người dùng CHƯA đăng nhập gặp lỗi (vd 404 route sai)
            //   sẽ nhận 403 che mất lỗi thật thay vì đúng mã lỗi ban đầu.
            "/error",
            "/api/public/passes/**",
            // Meta webhook GET verify challenge (Facebook/Instagram). POST event ở
            // PUBLIC_POST_ENDPOINTS. Bao mat = verify-token (GET) + X-Hub-Signature-256
            // App Secret (POST) trong MetaWebhookService, giong VNPAY IPN.
            "/api/public/meta/webhook",
            "/api/public/event-tickets/**",  // Khach mo link tu email → xem QR ve su kien
            "/api/public/subscription/**",   // Pricing public cho landing page (/try-platform)
            "/ws/chat/**",
            // WHY public: User click link reset password tu email → chua login →
            //   neu require auth se 401. Token trong query param da co chu ky JWT
            //   (verify chu ky + expiry) nen khong can session auth.
            "/api/auth/confirm-reset-password",
    };

    // ──────────────────── PUBLIC POST ROUTES ────────────────────
    public static final String[] PUBLIC_POST_ENDPOINTS = {
            // Moov AI server-to-server: create_lead / request_handoff (AiIntakeController).
            // Thiếu dòng này → Security trả 401 trước controller, lead AI_CHAT không bao giờ
            // được tạo (sự cố 2026-09-15). Bảo mật = X-AI-Service-Key kiểm trong controller,
            // giống /api/public/ai-context/** ở PUBLIC_GET_ENDPOINTS.
            "/api/public/ai/**",
            // Webhook Resend → CRM email: Resend gọi server-to-server nên không có JWT. Bảo mật = chữ ký
            // Svix (svix-id/timestamp/signature) kiểm trong CrmWebhookController, thiếu secret thì từ chối hết.
            "/api/public/webhooks/resend",
            // Webhook Zalo OA → CRM: Zalo gọi server-to-server; bảo mật = chữ ký X-ZEvent-Signature kiểm trong CrmZaloWebhookController.
            "/api/public/webhooks/zalo",
            // Webhook WhatsApp Cloud API → CRM: Meta gọi server-to-server; bảo mật = X-Hub-Signature-256 kiểm trong CrmWhatsAppWebhookController.
            "/api/public/webhooks/whatsapp",
            // Webhook LinkedIn Lead Gen → CRM; bảo mật = X-LI-Signature HMAC kiểm trong CrmLinkedInWebhookController.
            "/api/public/webhooks/linkedin",
            // Huỷ đăng ký chiến dịch CRM: công khai (khách bấm từ thư), bảo mật bằng token HMAC trong link.
            "/api/public/crm/unsubscribe",
            // Xác nhận đồng ý nhận bản tin (double opt-in): công khai, bảo mật bằng token HMAC trong link. Xem CrmConfirmController.
            "/api/public/crm/confirm-newsletter",
            // Khách chấp nhận/từ chối báo giá: công khai, bảo mật bằng token HMAC trong path.
            "/api/crm/quotes/public/**",
            "/api/auth/token",
            "/api/auth/token/refresh",
            "/api/auth/token/revoke",
            "/api/auth/app/login",          // [APP] Mobile login
            "/api/auth/web/login",          // [WEB] Portal login
            "/api/auth/academy/login",      // [WEB] Academy login — mọi vai trò
            "/api/auth/reset-password",     // [APP] Reset pw
            "/api/auth/reset-password/confirm", // [APP] Đặt mật khẩu mới bằng token từ link email
            "/api/auth/app/activate",       // [APP] Kích hoạt tài khoản tạo hộ (mã/link 1 lần)
            "/api/auth/app/activate/resend",
            "/api/auth/web/reset-password", // [WEB] Reset pw
            "/api/partners/register",
            "/api/partners/create-account",
            "/api/subscription/webhook/stripe",   // legacy
            "/api/subscription/callback/vnpay",   // legacy
            "/api/subscription/callback/stripe",  // legacy
            // PaymentController moi (/api/payments/*) — callback/webhook KHONG can
            // JWT: VNPAY/Stripe server goi server-to-server, hoac user da het session
            // khi redirect ve. Verify bang chu ky (HMAC / Stripe-Signature) trong gateway.
            "/api/payments/callback/vnpay",
            "/api/payments/callback/stripe",
            "/api/payments/webhook/stripe",
            // PayPal (subscription quoc te, tu 2026-10-07): callback verify bang cach BE tu
            // GET order tu PayPal; webhook verify qua verify-webhook-signature API.
            "/api/payments/callback/paypal",
            "/api/payments/webhook/paypal",
            // PayOS webhook thu HOC PHI per-tenant — KHAC HAN 3 dong tren (do la
            // subscription cua MoovPark). PayOS goi server-to-server, khong JWT.
            // Bao mat = chu ky PayOS verify trong PayOsGateway.verifyWebhook (SDK
            // tu tinh) — {partnerId} trong path chi de biet dung credential nao,
            // KHONG phai rao chan. Xem TuitionPaymentProviderController.payosWebhook.
            "/api/partner/tuition-payment-provider/webhook/payos/{partnerId}",
            // Stripe webhook thu hoc phi cua center quoc te — cung nguyen tac: goi
            // server-to-server khong JWT, rao chan that la chu ky HMAC verify bang
            // webhook secret RIENG cua center (StripeTuitionGateway.verifyWebhook).
            "/api/partner/tuition-payment-provider/webhook/stripe/{partnerId}",
            "/api/public/tenants/{slug}/franchise-inquiries",
            // Nộp hồ sơ chuyển sang /api/talent/jobs/{slug}/apply (bắt buộc đăng
            // nhập) — xem TalentSelfController#applyToJob.
            // Form tư vấn trên trang tenant đẩy thẳng vào phễu (trước 2026-07-10 là
            // /consultations, một bảng riêng không gán được SALES — đã gộp vào leads).
            "/api/public/tenants/{slug}/leads",
            // Đặt học thử công khai (L3): tạo lead + chiếm một chỗ của buổi; honeypot + rate limit trong controller.
            "/api/public/tenants/{slug}/trial-bookings",
            // Webhook fanpage/Zalo: permitAll ở Security, xác thực bằng HMAC-SHA256
            //   với partners.intake_token trong controller (giống VNPAY IPN).
            "/api/public/tenants/{slug}/leads/webhook",
            // Meta webhook POST event (Facebook/Instagram Lead Ads). Chu ky
            //   X-Hub-Signature-256 bang App Secret verify trong service.
            "/api/public/meta/webhook",
            "/api/public/tenants/{slug}/orders",
            // Tạo link thanh toán online (PayOS) cho guest order PENDING —
            //   bảo mật = order phải PENDING + PayOS credential đúng center,
            //   xem GuestOrderServiceImpl.createPaymentIntent.
            "/api/public/guest-orders/{orderId}/payment-intent",
            "/api/public/testimonials/{partnerId}/submit",
            "/api/public/events/{eventId}/register",
            "/api/public/teachers/apply",
            // Gửi form CRM công khai (Phase F): bảo vệ bằng Turnstile action crm_form, honeypot và hạn mức theo form.
            "/api/public/crm/forms/{slug}/submissions",
            // Chủ vé sự kiện tự huỷ (Phase F2): bảo mật bằng token 256 bit trong đường dẫn.
            "/api/public/crm/forms/tickets/{token}/cancel",
            "/api/contact",
            // Click link giới thiệu (affiliate) — người click CHƯA đăng nhập.
            "/api/public/affiliate/clicks",
            // KOL tự nộp hồ sơ làm đối tác giới thiệu — tạo account PENDING chờ duyệt.
            "/api/public/affiliate/register",
            // Trung tâm quan tâm đăng tin tuyển dụng — talent.moovpark.com/employer.
            // Không gắn partner_id (chưa là khách MoovPark), xem EmployerInquiry.java.
            "/api/public/talent/employer-inquiries",
            "/api/public/talent/centers/*/requests",
            // Phụ huynh đăng lớp công khai (Turnstile + honeypot + hạn mức ở controller) và thao tác bằng token.
            "/api/public/talent/classes",
            "/api/public/talent/classes/respond/*/close", "/api/public/talent/classes/respond/*/erase",
            "/api/public/talent/classes/respond/*/update",
            "/api/public/talent/classes/respond/*/takes/*/choose", "/api/public/talent/classes/respond/*/takes/*/decline",
            // Đăng hộ gia sư (Phase 2b): đồng ý / từ chối / rút bằng token, và form liên hệ gia sư qua trung tâm (Turnstile + hạn mức).
            "/api/public/talent/roster/consent/*/accept", "/api/public/talent/roster/consent/*/decline",
            "/api/public/talent/roster/consent/*/withdraw", "/api/public/talent/tutors/*/contact-centre",
            "/api/public/talent/alerts/unsubscribe", // nút huỷ một chạm của hộp thư (RFC 8058)
            "/api/public/job-posts/metrics", // beacon lượt hiển thị / lượt bấm tin (ẩn danh, giới hạn theo IP)
            "/api/public/talent/reports", // nút Báo cáo trên tin, hồ sơ gia sư, lớp (ẩn danh, có Turnstile + hạn mức IP)
    };

    // ──────────────────── ROLE-BASED ROUTES ────────────────────

    // System Admin only
    public static final String[] SYSTEM_ADMIN_ROUTES = {
            "/api/key-configs/**",
            "/api/partners/admin/**",
            "/api/statistics/admin/**",
            "/api/partner/teachers/admin/**",
            "/api/admin/talent/**",
            // TC-F-13: hàng yêu cầu xoá tenant và ẩn danh người dùng (controller còn @PreAuthorize SYSTEM_ADMIN).
            "/api/admin/system/tenant-deletion-requests", "/api/admin/system/tenant-deletion-requests/**",
            "/api/admin/system/users/*/anonymize",
            // UAT 15.6: hộp yêu cầu hỗ trợ từ portal (AdminPortalSupportController).
            "/api/admin/system/support-requests", "/api/admin/system/support-requests/*",
            // C8: đối soát và chuyển điểm cũ sang tuition credit (AdminLegacyTuitionCreditController).
            "/api/admin/tenants/*/legacy-tuition-credits", "/api/admin/tenants/*/legacy-tuition-credits/**",
            // GET is the audit view; POST applies a reviewed currency. Both stay SYSTEM_ADMIN.
            "/api/admin/tenants/*/legacy-revenue-currency",
            "/api/admin/tenants/*/evidence-batches", "/api/admin/evidence-batches/**",
            "/api/admin/evidence-files/**", "/api/admin/evidence-links/**",
            // Legacy partner self-service dashboard đã ẩn khỏi CENTER. Chặn API
            // trực tiếp ở SYSTEM_ADMIN boundary; cổng KOL /api/affiliate/** dùng
            // security chain riêng và không bị ảnh hưởng.
            "/api/partner/affiliate/**",
            // Soạn nội dung academy.moovpark.com. Bản đọc của người học nằm ở
            // /api/academy/** (authenticated) và /api/public/academy/** (permitAll).
            "/api/academy/admin/**",
            // Global KB cho Moov AI (partner_id 0) — MoovPark soạn chính sách chuỗi.
            "/api/system/ai/**",
            // Hồ sơ nhượng quyền phát cho khách đã đăng ký ở franchise.moovpark.com.
            "/api/admin/franchise-catalogs/**", "/api/admin/master-franchise/**"
    };

    // CRM email nội bộ của Moov (MKT + sales bán cho trung tâm). Cổng URL chỉ chọn "người nội bộ Moov";
    // phân quyền chi tiết theo từng thao tác (MKT gửi hàng loạt, sales đổi giai đoạn bán) nằm ở
    // @PreAuthorize trên method của controllers/admin/AdminCrm*Controller. Role SALES/CENTER của tenant
    // KHÔNG nằm trong tập này nên bị 403 — khách CRM là trung tâm, không để chính trung tâm đọc.
    public static final String[] CRM_ROUTES = {
            "/api/admin/crm/**"
    };

    // Center or Partner
    public static final String[] CHAIN_MANAGEMENT_ROUTES = {
            "/api/statistics/center/**",
            "/api/partners/center/**"
    };

    // Partner Admin only
    public static final String[] PARTNER_MGMT_ROUTES = {
            "/api/statistics/partner/**"
    };

    // ──────────────────── ROLE GROUPS (reuse trong SecurityConfig) ────────────────────
    /** Staff cấp Complex/Center — KHÔNG gồm TEACHER/PARENT (mobile) hay admin hệ thống. */
    // ACCOUNTANT là StaffRole hợp lệ (xem enum + staff-client badge) nhưng từng bị bỏ
    // sót ở đây, nên mọi tài khoản kế toán đăng nhập school-web đều ăn 403 ở mọi
    // endpoint staff. Không cần migration: giá trị enum đã tồn tại trong DB.
    public static final String[] STAFF_ROLES =
            {"CENTER", "COMPLEX", "PARTNER", "RECEPTION", "SALES", "ACADEMIC", "ACCOUNTANT", "HR"};

    // ──────────────────── Đợt E Bước 1: route "mồ côi" tìm thấy, vá tường minh ────────────────────
    // Cả 4 nhóm dưới đây trước đây KHÔNG khớp bất kỳ nhóm nào ở trên, rơi vào
    // .anyRequest().authenticated() — nghĩa là JWT hợp lệ của BẤT KỲ vai trò nào
    // trong 14 vai trò (kể cả TEACHER/PARENT/GATE_SCANNER) gọi được. Không phải mọi
    // route đó đều là lỗ hổng thật (xem docs/security/ROLE-FIX-LOG.md, Đợt E MỤC 0)
    // — nhưng khai báo tường minh là điều kiện bắt buộc để Bước 2 (denyAll()) không
    // vỡ ngầm, nên khai đủ cả 4 dù mức độ rủi ro khác nhau.

    /**
     * Moov AI — bảng điều khiển phía tenant (KB, settings, sandbox, credits, cache).
     * Vá thật (P1-2 MỤC 0): trước đây bất kỳ vai trò nào (kể cả TEACHER/PARENT) gọi
     * được; 10/12 endpoint tự chặn non-owner bằng {@code requireOwner()} nội bộ
     * (đúng, chỉ thiếu khai báo), nhưng {@code /chats} và {@code /chats/{id}/messages}
     * KHÔNG có gate nào — nhân viên trường xem được (đúng ý "SALES/lễ tân xem lịch sử
     * chat"), nhưng GV/PH cũng gọi được, không nên. Thu hẹp về STAFF_ROLES.
     */
    public static final String[] AI_ADMIN_ROUTES = {
            "/api/ai/**",
    };

    /**
     * ROLE-AUDIT Đợt F3 (23/09/2026): KB + settings của trợ lý AI là nội dung
     * học vụ (tài liệu tri thức, tone/hướng dẫn trả lời) — hẹp hơn phần còn lại
     * của {@code AI_ADMIN_ROUTES} (chat history, usage, credit — vẫn
     * {@code STAFF_ROLES}/owner tuỳ endpoint, xem {@code AiAdminController}).
     * PHẢI đứng TRƯỚC {@code AI_ADMIN_ROUTES} trong SecurityConfig — nếu để
     * sau sẽ bị nuốt bởi rule rộng hơn. Role ở đây chỉ là cửa NGOÀI (ai được
     * thử gọi); {@code requireOwnerOrAcademic} trong controller mới là chốt
     * thật (owner HOẶC ACADEMIC, RECEPTION/SALES/ACCOUNTANT/HR dù có role đúng
     * nhóm STAFF_ROLES cũng không qua được tầng đó).
     */
    public static final String[] AI_CONTENT_ROUTES = {
            "/api/ai/kb", "/api/ai/kb/**",
            "/api/ai/settings",
    };

    /**
     * Landing page subdomain + trang pháp lý — chỉ chủ trường root. {@code partnerId}
     * LUÔN tự suy từ {@code partnerService.findByUserId(caller)}, không nhận từ
     * client → không có đường IDOR cross-tenant (đã viết test khoá bất biến này,
     * xem {@code TenantInfoOwnershipIT}), nhưng KHÔNG có vai trò nào được khai —
     * mọi staff (kể cả GATE_SCANNER) hiện sửa/xuất bản được trang landing của
     * chính trường mình. Thu hẹp về CENTER/COMPLEX, cùng nhóm với
     * {@link #TENANT_CONTENT_ROUTES} (nội dung public-site khác đã theo đúng mẫu này).
     */
    public static final String[] TENANT_INFO_ROUTES = {
            "/api/partner/tenant-info/**",
            "/api/partner/legal-pages",
            "/api/partner/legal-pages/**",
            // TC-F-13: chủ trường root yêu cầu xoá tenant (controller còn kiểm isOwner + isRootNode).
            "/api/partner/tenant-deletion-request", "/api/partner/tenant-deletion-request/**",
    };

    /**
     * Người học academy.moovpark.com (khoá nội bộ). KHÔNG thu hẹp vai trò — service
     * {@code AcademyAudienceResolver} đã tự kiểm theo TỪNG khoá (ROLE_LOCKED/OPEN,
     * PARENT chỉ vào khoá khai PARENT, SYSTEM_ADMIN bypass) và luôn scope theo
     * {@code user.getId()} của caller, không nhận id người khác từ client. Khai
     * tường minh đủ cả 14 vai trò — hành vi KHÔNG đổi, chỉ để không còn "mồ côi".
     */
    public static final String[] ACADEMY_LEARNER_ROUTES = {
            "/api/academy/**",
    };

    /** Kênh hỗ trợ Trung tâm ↔ MoovPark — 2 route, 2 mức quyền khác hẳn nhau. */
    public static final String[] SUPPORT_CHAT_MY_ROOM_ROUTES = {
            "/api/support/chat/my-room",
    };
    /**
     * Hộp thư hỗ trợ MoovPark — code đã tự chặn đúng ({@code ChatMembershipService.
     * isSystemAdmin}, ném {@code ForbiddenException} nếu không phải SYSTEM_ADMIN).
     * Khai lại ở URL không đổi hành vi cho người gọi hợp lệ, chỉ chặn sớm hơn (trước
     * khi vào controller) cho vai trò khác — và là bằng chứng cho MỤC 1: đây đúng
     * là 1 trong các "kiểm tra vai trò viết tay bên trong service" mà contract test
     * URL/@PreAuthorize không tự bắt được nếu không khai ở đây.
     */
    public static final String[] SUPPORT_CHAT_INBOX_ROUTES = {
            "/api/support/chat/inbox",
    };

    /** Student/class operations used by admissions, reception and academic staff. */
    public static final String[] CORE_SCHOOL_ROUTES = {
            "/api/partner/classes", "/api/partner/classes/**",
            "/api/partner/students", "/api/partner/students/**",
            // Lịch sử import Excel (đợt A) — cùng nhóm người dùng import HS/lớp.
            "/api/partner/import-jobs", "/api/partner/import-jobs/**",
            // Migration Center (đợt B) — OWNER/ADMIN root chốt ở MigrationServiceImpl.requireRootAdmin.
            "/api/partner/migration", "/api/partner/migration/**",
    };

    /** Curriculum master data is writable only by tenant owners and Academic. */
    public static final String[] CURRICULUM_ROUTES = {
            "/api/course-data", "/api/course-data/**",
            "/api/academic/skill-dimensions", "/api/academic/skill-dimensions/**",
            "/api/academic/courses/{id}/insights-metadata",
            "/api/report-templates/{id}/skill-mappings",
            "/api/report-templates/{id}/skill-suggestions",
    };

    /** Active receiving accounts for staff who may confirm tuition payments. */
    public static final String[] BANK_ACCOUNT_PAYMENT_READ_ROUTES = {
            "/api/partner/bank-accounts/for-payment",
    };

    /** Financial configuration; kept separate from generic staff access. */
    public static final String[] TENANT_FINANCE_ROUTES = {
            "/api/partner/bank-accounts", "/api/partner/bank-accounts/**",
    };

    /** Complex/Center public-site content management. */
    public static final String[] TENANT_CONTENT_ROUTES = {
            "/api/faqs", "/api/faqs/**",
            "/api/testimonials", "/api/testimonials/**",
            "/api/gallery-images", "/api/gallery-images/**",
            "/api/safety-pillars", "/api/safety-pillars/**",
            "/api/stats", "/api/stats/**",
            "/api/about-page", "/api/about-page/**",
            "/api/blog", "/api/blog/**",
            "/api/ai-suggested-questions", "/api/ai-suggested-questions/**",
            "/api/franchise-page", "/api/franchise-page/**",
            "/api/admin/franchise-inquiries", "/api/admin/franchise-inquiries/**",
    };

    /**
     * Chuyển khoản tay + upload ảnh khi trung tâm CHƯA connect cổng thanh toán
     * (docs/TUITION_PLAN.md — fallback cho TUITION_CHARGE và MOOVPASS_TOPUP).
     * RECEPTION duyệt ở quầy, ACCOUNTANT đối chiếu sổ sách — cả hai đều là việc
     * bình thường của họ, không group nào có sẵn khớp đúng 2 role này.
     */
    public static final String[] MANUAL_PAYMENT_ROUTES = {
            "/api/partner/manual-payment-proofs", "/api/partner/manual-payment-proofs/**",
    };

    /**
     * Cấu hình "role nào được xác nhận tiền" (COLLECTION_HUB_PLAN đợt B). GET mở cho
     * mọi role tenant vì FE ẩn/hiện nút theo {@code callerCanConfirm}; PUT chặn ở
     * controller (chỉ chủ root). Không để rơi vào AUTHENTICATED_ROUTES kẻo PARENT đọc được.
     */
    public static final String[] FINANCE_SETTINGS_ROUTES = {
            "/api/partner/finance-settings",
    };

    /**
     * Hồ sơ bên bán in trên biên nhận + thuế suất tiền nạp (Đợt C / E): kế toán tự nhập nên phải mở cho ACCOUNTANT
     * ngoài chủ. Phải khai TRƯỚC rule mặc định của /api/partner. Controller / service chặn tiếp: chỉ chủ tổ hợp và
     * kế toán gắn tổ hợp được sửa.
     */
    public static final String[] FINANCE_PROFILE_ROUTES = {
            "/api/partner/finance-settings/seller-profile",
            "/api/partner/finance-settings/topup-vat-rate",
    };

    /** Hub Thu tiền (đợt C): khoản phải thu + giao dịch — cùng nhóm role với hàng chờ chuyển khoản. */
    public static final String[] COLLECTION_ROUTES = {
            "/api/partner/collection/**",
    };

    /** TC-E-12: cashier shift includes CASHIER, unlike the rest of /api/partner/**. */
    public static final String[] CASHIER_SHIFT_ROUTES = {
            "/api/partner/cashier-shifts", "/api/partner/cashier-shifts/**",
    };

    /**
     * Admissions lifecycle, not an HR/Accountant/Academic catch-all API.
     *
     * <p>{@code /api/reception/**} bỏ khỏi danh sách này (ROLE-AUDIT P0-6, 22/09/2026):
     * {@code ReceptionController}/{@code ReceptionServiceImpl} đã xoá hẳn — 0 client
     * (grep toàn bộ frontend/mobile/ai-service ra rỗng), mọi nghiệp vụ đã có controller
     * riêng thay thế (student → {@code StudentController}, MoovPass →
     * {@code MoovPassKeyController}, đơn đăng ký → route {@code /api/partner/registrations}
     * ngay bên dưới).</p>
     */
    /**
     * L9 (docs/ROLE_FUNCTION_MAP.md §7): xác nhận thanh toán học phí — thêm ACCOUNTANT so với
     * REGISTRATION_RECEPTION_ROUTES. Ai THỰC SỰ được bấm vẫn do finance_settings.confirmRoles
     * quyết định (PartnerRegistrationController gọi assertCanConfirmPayments; SALES chặn cứng); trước
     * đây route chặn ACCOUNTANT nên chọn "Kế toán" trong cấu hình không có tác dụng.
     * PHẢI đăng ký TRƯỚC REGISTRATION_RECEPTION_ROUTES (match đầu thắng).
     */
    public static final String[] REGISTRATION_CONFIRM_PAYMENT_ROUTES = {
            "/api/partner/registrations/confirm-invoice",
    };

    /** Credit quote for a registration; ACCOUNTANT may pay, so it must also be able to read the quote (P1-8). */
    public static final String[] TUITION_CREDIT_QUOTE_ROUTES = {
            "/api/partner/registrations/*/tuition-credit-quote",
    };

    public static final String[] REGISTRATION_RECEPTION_ROUTES = {
            "/api/partner/registrations", "/api/partner/registrations/**",
            // Bảng giá học phí center tự quản (docs/TUITION_PLAN.md) — RECEPTION/SALES
            // cần đọc để chọn gói lúc duyệt đơn; sửa giá bị chặn ở tầng controller
            // (TuitionPlanController.assertCanManagePricing), không phải ở đây.
            "/api/partner/tuition-plans", "/api/partner/tuition-plans/**",
    };

    // STAFF_ROLES + GATE_SCANNER — dùng riêng cho các endpoint quét cổng (read-only)
    // mà nhân viên GATE_SCANNER phải gọi được. GATE_SCANNER KHÔNG nằm trong STAFF_ROLES
    // (không được đụng quản trị tenant: phát hành vé, bank, tenant page...) nên phải
    // liệt kê tách bạch cho đúng phạm vi tối thiểu.
    public static final String[] SCANNER_ROLES =
            {"CENTER", "COMPLEX", "PARTNER", "RECEPTION", "GATE_SCANNER"};

    // ──────────────────── CONTROLLER GUARDS GOM VỀ ĐÂY ────────────────────
    // WHY: các controller dưới có @PreAuthorize ĐỒNG NHẤT (mọi method cùng 1 bộ role,
    //   không method nào override) → gỡ annotation, enforce path-based tập trung tại đây.
    //   Controller có biến thể per-method (Academic GET+TEACHER, Notification/Schedule
    //   PARENT override, HybeLive, Subscription, TrainingMaterial…) vẫn GIỮ @PreAuthorize
    //   vì path-based không diễn đạt được mức method. Mỗi path liệt kê cả base + "/**" để
    //   AntMatcher phủ luôn endpoint map ở root controller (vd @DeleteMapping rỗng).

    // Staff group — vận hành center (lớp / học viên / marketing khóa học / lead pipeline).
    public static final String[] STAFF_ROUTES = {
            // school-web Phase 3: KPI sale. leaderboard/target owner-only ở KpiService.
            "/api/partner/kpi", "/api/partner/kpi/**",
            // school-web: kịch bản trả lời. Staff ĐỌC được; chỉ chủ trường sửa
            // (gate owner nằm trong MessageTemplateService, không diễn đạt được theo path).
            "/api/partner/message-templates", "/api/partner/message-templates/**",
            // school-web: kênh phòng ban + hàng đợi Nhà trường + danh bạ phụ huynh.
            // Hàng đợi chỉ lễ tân/chủ trường — gate ở SchoolChatService.
            "/api/partner/chat", "/api/partner/chat/**",
            // school-web: ngữ cảnh tenant (tôi ở trung tâm hay chi nhánh) + list chi nhánh.
            "/api/partner/me/context",
            "/api/partner/branches",
            // school-web: kết nối Facebook/Instagram để hứng lead. Gate root-owner
            // (chủ trung tâm) nằm trong SocialConnectionService, không diễn đạt theo path.
            "/api/partner/social", "/api/partner/social/**",
            // Payroll P1: lương cứng + kỳ lương. Mọi staff GỌI được (xem payslip của
            // mình); quản lý + duyệt-chi (owner/ACCOUNTANT root) enforce trong
            // PayrollService, không diễn đạt theo path — mirror kpi/message-templates.
            "/api/partner/payroll", "/api/partner/payroll/**",
    };

    /**
     * Phiếu lương của CHÍNH người đang đăng nhập — nhân sự HOẶC giáo viên.
     *
     * <p>WHY tách khỏi nhóm payroll chung: phần còn lại của {@code /api/partner/payroll/**}
     * nằm trong STAFF_ONLY_ROUTES — token TEACHER bị chặn ngay tầng security, mà giáo
     * viên thì phải nhận được phiếu lương của mình. Mở riêng prefix {@code /me/**}
     * thay vì nới cả nhóm: không có endpoint quản trị nào lọt theo.</p>
     *
     * <p>PHẢI đăng ký TRƯỚC STAFF_ROUTES trong SecurityConfig — requestMatchers
     * xét theo thứ tự, để sau sẽ bị {@code /api/partner/payroll/**} nuốt.</p>
     */
    public static final String[] PAYROLL_SELF_ROUTES = {
            "/api/partner/payroll/me", "/api/partner/payroll/me/**",
    };

    /** Phễu tuyển sinh là nghiệp vụ của SALES và chủ trường, không phải mọi staff. */
    public static final String[] LEAD_ROUTES = {
            "/api/partner/leads", "/api/partner/leads/**",
    };

    /**
     * Vé khách vãng lai + đăng ký sự kiện là dữ liệu public-subdomain, việc của
     * lễ tân + chủ trường (giống LEAD_ROUTES) — trước đây không có matcher riêng
     * nên rơi vào fallback {@code anyRequest().authenticated()}, mọi role (kể cả
     * TEACHER/PARENT mobile token) gọi thẳng API được dù FE đã ẩn UI.
     */
    public static final String[] GUEST_EVENT_ROUTES = {
            "/api/admin/guest-orders", "/api/admin/guest-orders/**",
            "/api/event-registrations/**",
    };

    /**
     * Yêu cầu xuất VAT gộp từ Guest Order + Event Registration — việc của kế
     * toán + chủ trường, KHÔNG phải RECEPTION (RECEPTION chỉ thu thông tin lúc
     * confirm/approve, không phải người xuất hoá đơn thật).
     */
    public static final String[] VAT_INVOICE_REQUEST_ROUTES = {
            "/api/admin/vat-invoice-requests", "/api/admin/vat-invoice-requests/**",
    };

    // Staff group + SYSTEM_ADMIN — quản lý hồ sơ giáo viên.
    // Lưu ý thứ tự: /api/partner/teachers/admin/** đã thuộc SYSTEM_ADMIN_ROUTES (match trước).
    public static final String[] STAFF_OR_ADMIN_ROUTES = {
            "/api/partner/teachers", "/api/partner/teachers/**",
    };

    // PARTNER + ACADEMIC — phân công giáo viên vào lớp.
    public static final String[] PARTNER_ACADEMIC_ROUTES = {
            "/api/partner/teacher-assignments", "/api/partner/teacher-assignments/**",
    };

    /**
     * Soát menu 2026-10-01: lễ tân XEM danh sách hoá đơn (in cho khách tại quầy) — chỉ GET đúng
     * đường danh sách. Đánh dấu đã xuất hoá đơn điện tử ({@code PATCH .../einvoice}) vẫn là việc
     * của kế toán/chủ (INVOICE_VIEW_ROUTES bên dưới). PHẢI đăng ký TRƯỚC INVOICE_VIEW_ROUTES.
     */
    public static final String[] INVOICE_LIST_ROUTES = {
            "/api/partner/invoices",
    };

    // CENTER/COMPLEX/PARTNER + ACCOUNTANT — xem hóa đơn học phí của center.
    public static final String[] INVOICE_VIEW_ROUTES = {
            "/api/partner/invoices", "/api/partner/invoices/**",
    };

    /**
     * CENTER/COMPLEX/PARTNER + ACCOUNTANT — báo cáo doanh thu (revenue_ledger).
     *
     * <p>L8 (docs/ROLE_FUNCTION_MAP.md §7): kế toán xem được — trước đây phải hỏi chủ
     * trường số liệu. Kế toán gắn root thấy cả chuỗi, gắn chi nhánh thấy chi nhánh (service
     * scope theo node của người gọi). Lễ tân/học vụ/kinh doanh vẫn không xem (ROLE-AUDIT P1-6).</p>
     *
     * <p>L12: bỏ {@code /api/statistics/center/revenue} — endpoint cũ tính doanh thu thẳng từ
     * Invoice + MoovPassKey (lệch ledger), không client nào còn gọi, đã xoá.</p>
     */
    public static final String[] REVENUE_ROUTES = {
            "/api/partner/revenue", "/api/partner/revenue/**",
    };

    /**
     * CENTER/COMPLEX/PARTNER + ACCOUNTANT — đối soát root ↔ chi nhánh và bản chỉ-xem kỳ
     * royalty (P3, docs/ROLE_FUNCTION_MAP.md §10, §4 "Báo cáo tài chính").
     *
     * <p>Cùng tập role với {@link #REVENUE_ROUTES}: đối soát là mặt sau của báo cáo doanh
     * thu, ai xem được doanh thu thì xem được mình nợ ai bao nhiêu. Chủ chi nhánh
     * (PARTNER) CHỈ XEM — service trả đúng 1 dòng của chính chi nhánh, không rò số của
     * chi nhánh anh em.</p>
     *
     * <p>Chốt kỳ royalty vẫn là việc của MoovPark ({@code /api/admin/royalty/**}) — ở đây
     * không có endpoint ghi nào.</p>
     */
    public static final String[] SETTLEMENT_ROUTES = {
            "/api/partner/settlements", "/api/partner/settlements/**",
    };

    /**
     * CENTER/COMPLEX/PARTNER — Branch Matrix (Executive Dashboard): so sánh chi
     * nhánh nhiều trục (doanh thu/công nợ quá hạn/sĩ số ròng) — xem
     * docs/EXECUTIVE_DASHBOARD_PLAN.md.
     *
     * WHY PARTNER (chủ chi nhánh) cũng được phép, giống REVENUE_ROUTES?
     * -> ExecutiveDashboardServiceImpl tự giới hạn scope về đúng
     *    {@code CallerContext.visiblePartnerIds()} của caller — BRANCH_OWNER gọi
     *    vào chỉ nhận ma trận 1 dòng (chính họ), không rò dữ liệu chi nhánh khác.
     *    Chặn PARTNER ở tầng route là chặn oan chủ chi nhánh xem lại số của họ.
     *
     * WHY prefix riêng {@code /api/executive/**} không đụng route nào khác?
     * -> Không phải con của bất kỳ pattern nào đã đăng ký (khác REVENUE_ROUTES —
     *    xem comment ROLE-AUDIT P1-6 ở trên) nên không có rủi ro thứ tự match.
     */
    public static final String[] EXECUTIVE_DASHBOARD_ROUTES = {
            "/api/executive/**",
    };

    /**
     * Khởi tạo checkout (nâng gói, mua thêm slot, AI addon/credits...) — quyết định
     * TIỀN của trung tâm, chỉ chủ (ROLE-AUDIT P1-7, 22/09/2026). Trước đây không khớp
     * nhóm route nào, rơi xuống {@code anyRequest().authenticated()} — mọi role đăng
     * nhập (kể cả TEACHER/PARENT/staff) gọi được. Không cần {@code /**} rộng hơn:
     * callback/webhook/ipn/reconcile của {@code PaymentController} nằm ở path khác
     * ({@code /callback/**}, {@code /webhook/**}, {@code /ipn/**}, {@code /reconcile/**}),
     * không bị nhóm này chạm tới.
     */
    public static final String[] PAYMENT_CHECKOUT_ROUTES = {
            "/api/payments/checkout/**",
    };

    // CENTER/COMPLEX/PARTNER — tự xem audit log (vết thao tác ghi) của tenant mình.
    public static final String[] AUDIT_LOG_ROUTES = {
            "/api/partner/audit-logs", "/api/partner/audit-logs/**",
    };

    // CENTER/COMPLEX (chủ trung tâm gốc) — ví phí Talent: số dư và sổ. Nạp tiền đi qua PAYMENT_CHECKOUT_ROUTES. Controller còn
    // tự chặn chi nhánh / staff (cần owner ở node gốc).
    public static final String[] TALENT_WALLET_ROUTES = {
            "/api/partner/talent-wallet", "/api/partner/talent-wallet/**",
            // Gia sư Talent đang giao lớp: xem và kết thúc hợp tác (cùng chủ trung tâm gốc với ví).
            "/api/partner/talent-placements", "/api/partner/talent-placements/**",
    };

    // CENTER/COMPLEX/PARTNER — duyệt/từ chối yêu cầu "Right to be Forgotten" của tenant mình.
    public static final String[] DATA_DELETION_REQUEST_ROUTES = {
            "/api/partner/data-deletion-requests", "/api/partner/data-deletion-requests/**",
    };

    // CENTER only — onboarding/đào tạo bắt buộc.
    public static final String[] CENTER_ONLY_ROUTES = {
            "/api/me/onboarding", "/api/me/onboarding/**",
    };

    // Mobile: TEACHER + PARENT — đăng ký/gỡ device token push.
    public static final String[] MOBILE_DEVICE_ROUTES = {
            "/api/devices", "/api/devices/**",
    };

    // ──────────────────── VÁ LỖ HỔNG: trước đây chỉ authenticated() (mọi role JWT) ────────────────────
    // Toàn bộ /api/app/** là API cho app mobile → chỉ TEACHER + PARENT. Web staff dùng
    // /api/partner/*, /api/admin/* nên KHÔNG đụng. Đã verify: moovpark-web không gọi /api/app/*.
    // Một số path /api/app/teachers|parents|attendance được CẢ teacher-web lẫn family-web gọi
    // (vd /api/app/teachers/for-parent) nên để chung TEACHER+PARENT, scope chi tiết do service xử lý.
    /**
     * Chat dùng chung cho MỌI audience: giáo viên, phụ huynh và nhân viên trường
     * (school-web comms hub). Phải đứng TRƯỚC {@link #MOBILE_APP_ROUTES} vì
     * requestMatchers xét theo thứ tự — "/api/app/**" sẽ nuốt mất nếu để sau.
     *
     * <p>An toàn để mở rộng audience VÌ ChatController đã ràng mọi id
     * ({@code userId}/{@code senderId}) vào principal (xem {@code assertSelf}).
     * Trước khi có guard đó, mở thêm role = mở rộng phạm vi khai thác IDOR.</p>
     */
    public static final String[] CHAT_ROUTES = {
            "/api/app/chat/**",
    };

    public static final String[] MOBILE_APP_ROUTES = {
            "/api/app/**",
    };

    // Staff-only — trước đây hở: bất kỳ token JWT nào (kể cả PARENT/TEACHER) gọi được.
    // Đã verify family-web + teacher-web KHÔNG gọi các path này → siết về STAFF_ROLES an toàn.
    // CHỪA LẠI (mixed, cần method-level, KHÔNG đưa vào đây):
    //   /api/report-templates         → teacher-web (TEACHER) đọc template → mixed
    //   /api/partners/*/banners       → [BOTH] list cho app + [WEB] CRUD
    //   /api/reports,/certificates,/assignments → [WEB] parent đọc được (family-web)
    // (faqs/gallery-images/testimonials/stats/safety-pillars: bản đọc public ở /api/public/*,
    //  bản admin /api/<x>/* đã siết staff bên dưới — KHÔNG còn ở [D].)
    // Quét cổng (read-only) cho GATE_SCANNER + staff group: dashboard thống kê +
    // lookup tra cứu pass. PHẢI đứng TRƯỚC "/api/moovpass/**" trong STAFF_ONLY_ROUTES
    // (requestMatchers xét theo thứ tự) — nếu để sau sẽ bị nhóm STAFF_ROLES nuốt và
    // GATE_SCANNER ăn 403 (bug: dashboard tổng vé/tỉ lệ/biểu đồ trống). KHÔNG mở
    // /api/moovpass/keys|scan-history cho GATE_SCANNER — đó là quản trị/audit.
    public static final String[] SCANNER_READ_ROUTES = {
            "/api/moovpass/scan-dashboard", "/api/moovpass/scan-dashboard/**",
            "/api/moovpass/lookup", "/api/moovpass/lookup/**",
    };

    /** Payment of an approved top-up; finance permission still applies and key management stays separate. */
    public static final String[] TUITION_CREDIT_TOPUP_PAYMENT_ROUTES = {
            "/api/partner/moovpass-topup-requests/*/pay-with-credit",
    };

    /** Read-only payment queue; approval and rejection keep their narrower roles. */
    public static final String[] TUITION_CREDIT_TOPUP_APPROVED_ROUTES = {
            "/api/partner/moovpass-topup-requests/approved",
    };

    /** Staff pay a due tuition charge with credit (full or mixed with cash); finance permission still applies in the service. */
    public static final String[] TUITION_CREDIT_CHARGE_PAYMENT_ROUTES = {
            "/api/partner/tuition-charges/*/pay-with-credit",
            "/api/partner/tuition-charges/*/pay-with-credit-and-cash",
            "/api/partner/tuition-charges/*/installment-collections",
    };

    public static final String[] TUITION_INSTALLMENT_BALANCE_ROUTES = {
            "/api/partner/tuition-charges/*/installment-balance",
            "/api/partner/tuition-charges/*/installment-plan",
            "/api/partner/registrations/*/installment-balance",
    };

    /**
     * Quản trị MoovPass tại quầy: owner + RECEPTION. Tách khỏi STAFF_ONLY_ROUTES
     * vì SALES/ACADEMIC/ACCOUNTANT/HR không được tạo, in, top-up hoặc xem audit key.
     * SCANNER_READ_ROUTES phải match trước nhóm này để GATE_SCANNER vẫn chỉ đọc.
     */
    public static final String[] MOOVPASS_ADMIN_ROUTES = {
            "/api/partner/moovpass-keys", "/api/partner/moovpass-keys/**",
            // Duyệt/từ chối yêu cầu nạp buổi của phụ huynh (Pha 3, docs/TUITION_PLAN.md)
            // — cùng nhóm quyền vì cũng chạm thẻ và tiền của trung tâm.
            "/api/partner/moovpass-topup-requests", "/api/partner/moovpass-topup-requests/**",
            // "/api/reception/moovpass" bỏ (ROLE-AUDIT P0-6, 22/09/2026): ReceptionController
            // xoá hẳn — dòng này vốn đã chết (shadow) trước đó, đứng SAU
            // "/api/reception/**" trong REGISTRATION_RECEPTION_ROUTES nên chưa từng thật
            // sự áp dụng được, xem javadoc REGISTRATION_RECEPTION_ROUTES.
            "/api/moovpass/keys", "/api/moovpass/keys/**",
            "/api/moovpass/scan-history", "/api/moovpass/scan-history/**",
    };

    /**
     * Tuyển dụng: đăng tin, kanban ứng viên, đặt lịch + host phòng phỏng vấn.
     * Tách riêng khỏi STAFF_ONLY_ROUTES (mở cho toàn bộ STAFF_ROLES) vì đây là
     * việc của HR + chủ trường — kế toán/lễ tân/học vụ không cần đụng vào.
     * Trước 2026-08-03 chỉ rơi vào anyRequest().authenticated() nên token
     * TEACHER/PARENT cũng gọi tới được (service ném lỗi vì không resolve ra
     * partner, nhưng đó là chặn nhờ may chứ không phải nhờ thiết kế).
     *
     * PARTNER chỉ gọi được khi root đã cấp MANAGE_RECRUITMENT. JobPost giữ partnerId
     * là nơi đăng thực tế; repository union root + children để root thấy toàn chuỗi.
     */
    public static final String[] RECRUITMENT_ROUTES = {
            "/api/partner/job-posts", "/api/partner/job-posts/**",
    };

    /**
     * Danh sách chứng chỉ / báo cáo (ROLE-AUDIT H12 FO-3, P0-5). Trước đây rơi vào
     * {@code anyRequest().authenticated()} → token PARENT gọi được, và resolver fallback theo
     * {@code partnerId} client → đọc chứng chỉ/báo cáo của mọi học viên tenant bất kỳ.
     *
     * <p>CHÍNH XÁC từng path, KHÔNG {@code /**}: {@code /api/reports/{id}},
     * {@code /api/reports/{id}/report.pdf}, {@code /api/certificates/{id}/certificate.pdf}
     * là đường phụ huynh đọc của con mình (kiểm quyền theo học viên trong controller) và
     * PHẢI giữ nguyên. Ant matcher không có {@code /**} không khớp path con.</p>
     */
    public static final String[] CERTIFICATE_LIST_ROUTES = {
            "/api/certificates", "/api/certificates/all", "/api/certificates/search",
    };

    /** Như trên; thêm TEACHER vì giáo viên soạn/xem danh sách báo cáo. */
    public static final String[] REPORT_LIST_ROUTES = {
            "/api/reports", "/api/reports/page",
    };

    /** Internal growth evidence and draft workflow. Parent-facing approved-only route arrives in C5. */
    public static final String[] GROWTH_PROFILE_ROUTES = {
            "/api/growth-profiles/**",
    };

    /** Internal deterministic churn-risk evidence. Parents and teachers never receive this data. */
    public static final String[] CHURN_RISK_ROUTES = {
            "/api/churn-risks", "/api/churn-risks/**",
    };

    /** Monday executive summaries (F4.2) — root owner only, read-only history. */
    public static final String[] EXECUTIVE_SUMMARY_ROUTES = {
            "/api/executive-summaries", "/api/executive-summaries/**",
    };

    /**
     * Lịch học vụ cho học bạ (docs/HOC_BA_DIEN_TU_PLAN.md H1): năm học, loại kỳ, kỳ. Đọc: chủ, học vụ, chi nhánh và
     * giáo viên; ghi chỉ trung tâm mẹ (chủ + học vụ). Vai trò ghi siết thêm bằng {@code @PreAuthorize} và kiểm persona
     * trong controller — matcher này chỉ chặn PARENT, lễ tân, kinh doanh... khỏi toàn nhóm.
     */
    public static final String[] ACADEMIC_CALENDAR_ROUTES = {
            "/api/academic-years", "/api/academic-years/**",
            "/api/period-types", "/api/period-types/**",
            "/api/academic-periods", "/api/academic-periods/**",
    };

    /**
     * Khung đánh giá tuỳ biến (học bạ H2). Mọi nhân sự và giáo viên của chuỗi đọc được; chỉ trung tâm mẹ soạn / công bố —
     * từng thao tác siết thêm bằng {@code @PreAuthorize} và kiểm persona trong controller.
     */
    public static final String[] ASSESSMENT_FRAMEWORK_ROUTES = {
            "/api/assessment-frameworks", "/api/assessment-frameworks/**",
    };

    /** Trường tuỳ biến của phiếu kỳ (học bạ H3): mọi nhân sự và giáo viên đọc; chỉ trung tâm mẹ định nghĩa (siết trong controller). */
    public static final String[] CUSTOM_FIELD_ROUTES = {
            "/api/custom-field-defs", "/api/custom-field-defs/**",
    };

    /** Layout học bạ dạng khối (H3): học vụ / chủ đọc, chỉ trung tâm mẹ ghi (siết trong controller). */
    public static final String[] REPORT_LAYOUT_ROUTES = {
            "/api/report-layouts", "/api/report-layouts/**",
    };

    public static final String[] ACADEMIC_POLICY_ROUTES = {
            "/api/report-packs", "/api/report-packs/**",
            "/api/academic-policies", "/api/academic-policies/**",
    };

    /**
     * Phiếu kỳ — học bạ (H1). Nhân sự học vụ, chủ và giáo viên soạn / duyệt; phụ huynh đọc qua {@code /api/app/period-reports}
     * (đã thuộc MOBILE_APP_ROUTES). Từng thao tác siết thêm bằng {@code @PreAuthorize} và kiểm persona trong service.
     */
    public static final String[] PERIOD_REPORT_ROUTES = {
            "/api/period-reports", "/api/period-reports/**",
    };

    /**
     * Tuyển sinh có lịch (L3): kiểm tra đầu vào + học thử. Nhân sự tuyển sinh đặt lịch trên lead; giáo viên chỉ chấm test /
     * điểm danh / nhận xét học thử của chính mình. Từng thao tác siết thêm bằng {@code @PreAuthorize} và {@code AdmissionAccess}.
     */
    public static final String[] ADMISSION_ROUTES = {
            "/api/admissions", "/api/admissions/**",
    };

    /** Bảo lưu / chuyển lớp / xem trước nghỉ học (L2): chủ, lễ tân, học vụ. */
    public static final String[] ENROLLMENT_CHANGE_ROUTES = {
            "/api/partner/enrollments", "/api/partner/enrollments/**",
    };

    /** Lịch ngày nghỉ của trung tâm (A6-01): ghi chốt thêm trong controller (chủ, học vụ cấp gốc). */
    public static final String[] HOLIDAY_ROUTES = {
            "/api/partner/holidays", "/api/partner/holidays/**",
    };

    /** Duyệt đơn nghỉ và sửa điểm danh của nhân viên (A4-03/A4-04): chủ, lễ tân, học vụ; sửa điểm danh chốt thêm trong controller. */
    public static final String[] STAFF_ATTENDANCE_ROUTES = {
            "/api/partner/attendance", "/api/partner/attendance/**",
    };

    /** End-of-course renewal suggestions (AI Insights §3). Deterministic, internal staff only. */
    public static final String[] COURSE_RENEWAL_ROUTES = {
            "/api/course-renewals", "/api/course-renewals/**",
    };

    /** Internal satisfaction evidence and aggregates. Parent and teacher access stays forbidden. */
    public static final String[] SATISFACTION_INSIGHT_ROUTES = {
            "/api/satisfaction-insights", "/api/satisfaction-insights/**",
    };

    /** Private teacher coaching. Method-level guard limits to ACADEMIC and teacher self. */
    public static final String[] TEACHER_COACHING_ROUTES = {
            "/api/teacher-coaching", "/api/teacher-coaching/**",
    };

    /**
     * ROLE-AUDIT Đợt F2 (23/09/2026): domain riêng + bản đồ 2D là cấu hình hạ
     * tầng/thương hiệu của CẢ CHUỖI, không phải việc vận hành hàng ngày —
     * trước đây nằm chung {@code STAFF_ONLY_ROUTES} (mọi role staff kể cả
     * RECEPTION/SALES/ACCOUNTANT/HR gọi được), tách riêng hẹp còn CENTER/
     * COMPLEX. KHÔNG gồm PARTNER (chi nhánh) — dù {@code CustomDomainServiceImpl}
     * thao tác trực tiếp trên {@code partnerId} của caller (kỹ thuật cho phép 1
     * chi nhánh có domain riêng), sản phẩm hiện chưa có cơ chế
     * {@code DelegatedCapability} nào cho việc này (khác {@code MANAGE_RECRUITMENT}
     * ở RECRUITMENT_ROUTES) — thêm PARTNER vào đây bây giờ nghĩa là MỌI chi
     * nhánh tự ý đổi domain/bản đồ của chính nó mà root không cấp phép gì cả.
     * Cùng khuôn với {@code TENANT_CONTENT_ROUTES} (cũng CENTER/COMPLEX only).
     */
    public static final String[] TENANT_INFRA_ROUTES = {
            "/api/partner/tenant-map", "/api/partner/tenant-map/**",
            "/api/partner/custom-domain", "/api/partner/custom-domain/**",
    };

    /**
     * Ví điểm — cấu hình của tổ hợp (docs/WALLET_POINTS_PLAN.md W1). Đọc: chủ tổ hợp / chủ khu, lễ
     * tân (nạp và thu ở quầy cần gói + món), kế toán. Ghi: chỉ tài khoản chủ. Ai sửa cái gì (chủ tổ hợp:
     * chương trình, gói, món của tổ hợp và khu tự vận hành; chủ khu cho thuê: món của khu mình) do
     * service quyết. CENTER: chỉ chuỗi gói Hyper License có ví điểm (Q1) — {@code PointsAccessGuard} chặn gói khác.
     */
    public static final String[] POINTS_ROUTES = {
            "/api/partner/points", "/api/partner/points/**",
    };

    /**
     * Ví điểm — quầy (W2: nạp tại quầy; W3 thêm trừ điểm). Mở cho chủ tổ hợp / chủ khu, lễ tân, kế
     * toán; service chặn tiếp theo node (nạp: chỉ chủ tổ hợp + lễ tân / kế toán GẮN TỔ HỢP, §5.2).
     * Phải khai TRƯỚC {@link #POINTS_ROUTES} vì rule đó chỉ cho tài khoản chủ ghi.
     */
    public static final String[] POINTS_POS_ROUTES = {
            "/api/partner/points/pos", "/api/partner/points/pos/**",
    };

    /**
     * Ví điểm — phần thu ngân (CASHIER) được ĐỌC ngoài quầy: tên / mệnh giá điểm và danh mục món để bán.
     * Phải khai TRƯỚC {@link #POINTS_ROUTES}. Gói nạp, ví khách, đơn, báo cáo: không nằm ở đây.
     */
    public static final String[] POINTS_CASHIER_READ_ROUTES = {
            "/api/partner/points/program", "/api/partner/points/catalog",
    };

    /**
     * Ví điểm — thao tác trên ví khách (W4: khoá / mở, điều chỉnh; §7.17: huỷ lần nạp nhầm). Lễ tân gắn tổ hợp khoá
     * ví được, kế toán điều chỉnh / huỷ lần nạp được — nên phải khai TRƯỚC {@link #POINTS_ROUTES} (ghi chỉ tài khoản
     * chủ). Service chặn tiếp theo vai trò + node.
     */
    public static final String[] POINTS_WALLET_ROUTES = {
            "/api/partner/points/wallets/**",
            "/api/partner/points/topups/*/void",
    };

    /**
     * Ví điểm — duyệt yêu cầu huỷ đơn quá 15 phút (Đợt E). Kế toán duyệt được nên phải khai TRƯỚC
     * {@link #POINTS_ROUTES} (ghi chỉ tài khoản chủ). Service chặn tiếp: chủ / kế toán gắn tổ hợp duyệt mọi yêu cầu,
     * chủ khu chỉ yêu cầu của khu mình; lễ tân / thu ngân bị từ chối.
     */
    public static final String[] POINTS_VOID_REQUEST_ROUTES = {
            "/api/partner/points/void-requests", "/api/partner/points/void-requests/**",
    };

    public static final String[] STAFF_ONLY_ROUTES = {
            "/api/partner/moovpass-keys", "/api/partner/moovpass-keys/**",
            "/api/certificate-templates", "/api/certificate-templates/**",
            "/api/moovpass", "/api/moovpass/**",          // non-app: keys/lookup/scan (cards ở /api/app/moovpass đã thuộc MOBILE_APP_ROUTES)
            "/api/partners/*/dashboard", "/api/partners/*/dashboard/**",
            "/api/subscription/promo", "/api/subscription/promo/**",
            // Tenant-page self-service CRUD. Bản đọc cho website chưa login nằm ở
            // /api/public/<x>/{partnerId} (đã permitAll trong PUBLIC_GET_ENDPOINTS) nên
            // KHÔNG đụng. Đây là path admin /api/<x>/* (by-partner + create/update/delete) —
            // chỉ moovpark-web gọi, family/teacher app không đụng → siết staff.
            // (Gate chi tiết "tenant page = COMPLEX only" vẫn ở service layer.)
    };

    /**
     * Đợt E MỤC 2 — 219 route trước đây CHỈ sống nhờ {@code anyRequest().authenticated()}
     * ở tầng URL (không path rule nào ở trên khớp) — khai tường minh ở đây để
     * {@code anyRequest()} đổi được thành {@code denyAll()} mà không vỡ các route này.
     *
     * <p><b>Danh sách này lấy từ đâu:</b> KHÔNG chép tay — {@code Muc2FallbackRouteInventoryIT}
     * (src/test) dùng {@code RequestMappingHandlerMapping} THẬT của Spring lúc chạy, đối
     * chiếu với {@code SecurityRuleSnapshot} (bản khai Tầng 2 của MỤC 1), in ra đúng danh
     * sách route không khớp rule nào. Chạy 1 lần đầu chỉ lọc "không @PreAuthorize" (23
     * route) — THIẾU, vì {@code @PreAuthorize} chỉ là lớp NGOÀI VIỆC chạy SAU lớp URL:
     * route có {@code @PreAuthorize} nhưng KHÔNG có rule URL vẫn bị {@code denyAll()} chặn
     * trước khi {@code @PreAuthorize} kịp chạy — phát hiện bằng cách đau (17 test vỡ ngay
     * khi đổi {@code denyAll()} lần đầu, trong đó có {@code PartnerController.getStaff}
     * dùng {@code @org.springframework.security.access.prepost.PreAuthorize} viết đủ tên
     * gói thay vì import ngắn — 1 script bash rà bằng regex text trước đó bị sót đúng
     * kiểu này). Sửa: bỏ điều kiện lọc, liệt kê ĐỦ mọi route không khớp rule URL nào,
     * không phân biệt có/không {@code @PreAuthorize} — cả 2 loại đều cần
     * {@code .authenticated()} ở đây để sống sót qua {@code denyAll()}.</p>
     *
     * <p><b>KHÔNG đổi hành vi/phạm vi dữ liệu nào:</b> {@code .authenticated()} (không
     * {@code hasAnyRole}) giữ ĐÚNG mức hiện tại — route nào có {@code @PreAuthorize} thì
     * annotation đó tiếp tục thu hẹp vai trò y hệt trước giờ; route nào không có thì vẫn
     * mở cho mọi vai trò đã đăng nhập y hệt trước giờ (đa số tự kiểm ownership theo chính
     * người gọi bên trong — đọc điểm/chứng chỉ/báo cáo của con mình, ví/token/mật khẩu của
     * chính mình...). Chi tiết đối chiếu xem docs/security/ROLE-FIX-LOG.md Đợt E MỤC 2.</p>
     */
    public static final String[] AUTHENTICATED_FALLBACK_ROUTES = {
            // TC-I-04: opaque private-file token; controller checks tenant scope.
            "/api/files/private/{token}",
            "/api/academic/attachments/{id}",
            "/api/academic/courses",
            "/api/academic/courses/{courseId}/lessons",
            "/api/academic/courses/{id}",
            "/api/academic/courses/{id}/clone",
            "/api/academic/courses/{id}/visibility",
            "/api/academic/import",
            "/api/academic/import/annotated",
            "/api/academic/import/template",
            "/api/academic/lessons/{id}",
            "/api/academic/lessons/{id}/visibility",
            "/api/academic/lessons/{lessonId}/attachments",
            "/api/academic/programs",
            "/api/academic/programs/{id}",
            "/api/academic/programs/{id}/clone",
            "/api/academic/programs/{id}/visibility",
            "/api/academic/programs/{programId}/courses",

            "/api/admin/affiliate/accounts",
            "/api/admin/affiliate/accounts/{id}",
            "/api/admin/affiliate/accounts/{id}/approve",
            "/api/admin/affiliate/accounts/{id}/balance",
            "/api/admin/affiliate/accounts/{id}/commissions",
            "/api/admin/affiliate/accounts/{id}/contract",
            "/api/admin/affiliate/accounts/{id}/contract/download",
            "/api/admin/affiliate/accounts/{id}/contract/preview",
            "/api/admin/affiliate/accounts/{id}/contract/countersign",
            "/api/admin/affiliate/accounts/{id}/contract/reject",
            "/api/admin/affiliate/accounts/{id}/documents",
            "/api/admin/affiliate/accounts/{id}/kyc",
            "/api/admin/affiliate/accounts/{id}/referrals",
            "/api/admin/affiliate/accounts/{id}/reject",
            "/api/admin/affiliate/commissions",
            "/api/admin/affiliate/commissions/bulk-approve",
            "/api/admin/affiliate/commissions/{id}/approve",
            "/api/admin/affiliate/commissions/{id}/reject",
            "/api/admin/affiliate/diagnose",
            "/api/admin/affiliate/documents/{docId}/reject",
            "/api/admin/affiliate/documents/{docId}/verify",
            "/api/admin/affiliate/payouts",
            "/api/admin/affiliate/payouts/{id}",
            "/api/admin/affiliate/payouts/{id}/mark-paid",
            "/api/admin/affiliate/pending-counts",
            "/api/admin/affiliate/rules",
            "/api/admin/affiliate/rules/{id}/expire",
            "/api/admin/bookings",
            "/api/admin/bookings/{id}/host-token",
            "/api/admin/bookings/{id}/room",
            "/api/admin/bookings/{id}/status",
            "/api/admin/investments",
            "/api/admin/investments/comments/{commentId}/resolve",
            "/api/admin/investments/reassign-unassigned",
            "/api/admin/investments/{id}",
            "/api/admin/investments/{id}/approve",
            "/api/admin/investments/{id}/assigned-sales",
            "/api/admin/investments/{id}/comments/{type}",
            "/api/admin/investments/{id}/comments/{type}/reply",
            "/api/admin/investments/{id}/contract/signature-certificate",
            "/api/admin/investments/{id}/countersign",
            "/api/admin/investments/{id}/countersign/draw",
            "/api/admin/investments/{id}/country",
            "/api/admin/investments/{id}/documents/{type}/versions",
            "/api/admin/investments/{id}/docusign/download",
            "/api/admin/investments/{id}/signed-contract",
            "/api/admin/investments/{id}/docusign/status",
            "/api/admin/investments/{id}/finance-review",
            "/api/admin/investments/{id}/initialize-center",
            "/api/admin/investments/{id}/meetings",
            "/api/admin/investments/{id}/meetings/{bookingId}/status",
            "/api/admin/investments/{id}/journey/go-live",
            "/api/admin/investments/{id}/negotiations/{negotiationId}/respond",
            "/api/admin/investments/{id}/payments",
            "/api/admin/investments/{id}/physical-contract/upload",
            "/api/admin/investments/{id}/reject",
            "/api/admin/investments/{id}/timeline",
            "/api/admin/investments/{id}/timeline/{milestoneKey}",
            "/api/admin/job-categories",
            "/api/admin/job-categories/{id}",
            "/api/admin/plan-limits",
            "/api/admin/plan-limits/{planId}",
            "/api/admin/revenue",
            "/api/admin/revenue/ledger",
            "/api/admin/roi-assumptions",
            "/api/admin/roi-assumptions/{id}/approve",
            "/api/admin/sales-commissions",
            "/api/admin/sales-commissions/export",
            "/api/admin/sales-commissions/policies",
            "/api/admin/sales-commissions/policies/{id}",
            "/api/admin/sales-commissions/totals",
            "/api/admin/sales-commissions/{id}",
            "/api/admin/sales-commissions/{id}/approve",
            "/api/admin/sales-commissions/{id}/collect",
            "/api/admin/sales-commissions/{id}/invoice-candidates",
            "/api/admin/sales-commissions/{id}/pay",
            "/api/admin/sales-commissions/{id}/percent",
            "/api/admin/royalty/eligible-partners",
            "/api/admin/royalty/fee-rules",
            "/api/admin/royalty/fee-rules/{id}/expire",
            "/api/admin/royalty/periods",
            "/api/admin/royalty/periods/{id}/adjustments",
            "/api/admin/royalty/periods/{id}/close",
            "/api/admin/royalty/periods/{id}/collect",
            "/api/admin/royalty/periods/{id}/refresh",
            "/api/admin/royalty/periods/{id}/reopen",
            "/api/admin/staff-territories",
            "/api/admin/staff-territories/{userId}/{country}/{role}",
            "/api/admin/staff-territories/{userId}/{country}/{role}/manager",
            "/api/admin/subscription/invoices",
            "/api/admin/subscription/invoices/scope",
            "/api/admin/subscription/invoices/stats",
            "/api/admin/subscription/invoices/{orderId}/einvoice",
            "/api/admin/subscription/plans",
            "/api/admin/subscription/plans/{planId}",
            "/api/admin/subscription/plans/{planId}/pricing",
            "/api/admin/subscription/plans/{planId}/pricing-history",
            "/api/admin/subscription/pricing/{pricingId}/expire",
            "/api/admin/subscription/promo-codes",
            "/api/admin/subscription/promo-codes/{id}",
            "/api/admin/system-accountants",
            "/api/admin/system-accountants/{id}/toggle-active",
            "/api/admin/system-sales",
            "/api/admin/system-sales/{id}/toggle-active",
            "/api/admin/system/audit-logs",
            "/api/admin/system/audit-logs/export",
            "/api/admin/system/settings/flags",
            "/api/admin/system/settings/flags/{key}",

            "/api/assignments",
            "/api/assignments/{id}",

            "/api/auth/change-password",
            "/api/auth/checkin",
            "/api/auth/checkin-history",
            "/api/auth/checkin-history/today",
            "/api/auth/getListClass",
            "/api/auth/token/info",

            "/api/certificates",
            "/api/certificates/class/{classId}/certified-students",
            "/api/certificates/issue",
            "/api/certificates/class/{classId}/issue-bulk",
            "/api/certificates/{id}",
            "/api/certificates/{id}/certificate.pdf",

            "/api/event-check-in/events/{eventId}",
            "/api/event-check-in/history",
            "/api/event-check-in/scan",

            "/api/events",
            "/api/events/{id}",
            "/api/events/{id}/toggle",

            "/api/hybelive/call-cancel-push",
            "/api/hybelive/call-push",
            "/api/hybelive/call-reject",
            "/api/hybelive/live-announce",
            "/api/hybelive/sessions",
            "/api/hybelive/token",

            "/api/messages",
            "/api/messages/thread",
            "/api/messages/unread-count",

            "/api/notifications",
            "/api/notifications/all",
            "/api/notifications/classes",
            "/api/notifications/read-all",
            "/api/notifications/send",
            "/api/notifications/unread-count",
            "/api/notifications/{id}/read",

            "/api/partner/tuition-payment-provider",
            "/api/partner/tuition-payment-provider/payos",
            "/api/partner/tuition-payment-provider/stripe",
            "/api/partner/tuition-payment-provider/vnpay",

            "/api/partners/accounts",
            "/api/partners/active",
            "/api/partners/by-user/{userId}",
            "/api/partners/me/capabilities",
            "/api/partners/siblings",
            "/api/partners/zones",
            "/api/partners/{id}",
            "/api/partners/{id}/profile-completed",
            "/api/partners/{id}/status",
            "/api/partners/{parentId}/sub-partners",
            "/api/partners/{parentId}/sub-partners/{zoneId}/capabilities",
            "/api/partners/{parentId}/sub-partners/{zoneId}/commission",
            "/api/partners/{parentId}/sub-partners/{zoneId}/geo",
            "/api/partners/{parentId}/sub-partners/{zoneId}/operator",
            "/api/partners/{partnerId}/banners",
            "/api/partners/{partnerId}/banners/{id}",
            "/api/partners/{partnerId}/banners/{id}/toggle-active",
            "/api/partners/{partnerId}/key-configs",
            "/api/partners/{partnerId}/key-configs/{configId}/disable",
            "/api/partners/{partnerId}/registration-requests",
            "/api/partners/{partnerId}/registration-requests/{requestId}/approve",
            "/api/partners/{partnerId}/registration-requests/{requestId}/reject",
            "/api/partners/{partnerId}/staff",
            "/api/partners/{partnerId}/staff/{staffId}",
            "/api/partners/{partnerId}/staff/{staffId}/toggle-status",

            "/api/payments/reconcile/{orderId}",

            "/api/report-templates",
            "/api/report-templates/by-course",
            "/api/report-templates/structured",
            "/api/report-templates/{id}",
            "/api/report-templates/{id}/detail",
            "/api/report-templates/{id}/preview.pdf",
            "/api/report-templates/{id}/structured",

            "/api/reports",
            "/api/reports/ai-draft",
            "/api/reports/ai-entitlement",
            "/api/reports/previous-section-scores",
            "/api/reports/{id}",
            "/api/reports/{id}/approval",
            "/api/reports/{id}/report.pdf",

            "/api/reviews/by-partner",

            "/api/schedules",
            "/api/schedules/by-class/{classId}",
            "/api/schedules/by-partner/{partnerId}",
            "/api/schedules/by-teacher/{teacherId}",
            "/api/schedules/by-week",
            "/api/schedules/lessons/{courseId}",
            "/api/schedules/weekly",
            "/api/schedules/{id}",

            "/api/statistics/students",
            "/api/statistics/teachers",

            "/api/subscription/addons",
            "/api/subscription/addons/talent/trial",
            "/api/subscription/addons/{addonCode}/cancel",
            "/api/subscription/invoices",
            "/api/subscription/invoices/{orderId}/invoice-request",
            "/api/subscription/invoices/{orderId}/pdf",
            "/api/subscription/downgrade",
            "/api/subscription/plan-usage",
            "/api/subscription/plans",
            "/api/subscription/top-up/preview",
            "/api/subscription/top-up/students/preview",

            "/api/training-materials",
            "/api/training-materials/{id}",
            "/api/training-materials/{id}/mandatory",

            "/api/translation-jobs",
            "/api/translation-jobs/status",
            "/api/translation-jobs/{id}",

            "/api/translation-reviews",
            "/api/translation-reviews/all",
            "/api/translation-reviews/approve-all",
            "/api/translation-reviews/count",
            "/api/translation-reviews/{id}",
            "/api/translation-reviews/{id}/retry",
            "/api/translation-reviews/{id}/history",
            "/api/translation-reviews/{id}/reject",

            "/api/upload",
            "/api/upload/chat-document",
            "/api/upload/chat-image",
            "/api/upload/document",
            "/api/upload/image",
            "/api/upload/media",
    };

    // ──────────────────── AUTHENTICATED BASE PATHS (For reference) ────────────────────
    // Những controllers bắt buộc cần JWT Authentication
    public static final String[] AUTHENTICATED_ROUTES = {
            "/api/academic/**",
            "/api/auth/**",
            "/api/vnpay/**",
            "/api/upload/**",
            "/api/translation-jobs/**",
            "/api/partner/**",
            "/api/partners/**",
            "/api/app/**",
            "/api/key-configs/**",
            "/api/statistics/**",
            "/api/report-templates/**",
            "/api/course-data/**",
            "/api/events/**",
            "/api/partners/{partnerId}/dashboard/**",
            "/api/admin/**"
    };

    // ──────────────────── PORTAL ROUTES ────────────────────
    public static final String[] PORTAL_PUBLIC_ENDPOINTS = {
            "/api/portal/auth/login",
            "/api/portal/auth/forgot-password",
            "/api/portal/registration",
            "/api/portal/guest/live-token",
            "/api/portal/docusign/webhook"
    };

    public static final String[] PORTAL_SECURE_ENDPOINTS = {
            "/api/portal/**"
    };

    // ════════════════════════════════════════════════════════════════════════
    // BẢN ĐỒ PHÂN QUYỀN API — "ai gọi được gì"
    // ════════════════════════════════════════════════════════════════════════
    // Nhóm staff (Complex/Center) = CENTER, COMPLEX, PARTNER, RECEPTION, SALES, ACADEMIC (= STAFF_ROLES).
    //
    // ┌─ [A] ENFORCE PATH-BASED tại SecurityConfig (đã gỡ @PreAuthorize ở controller) ─┐
    //   SYSTEM_ADMIN                       SYSTEM_ADMIN_ROUTES (key-configs, partners/admin, statistics/admin, partner/teachers/admin)
    //   Staff group                        STAFF_ROUTES         → ClassController, StudentController, CourseDataController
    //   Staff + SYSTEM_ADMIN               STAFF_OR_ADMIN_ROUTES→ TeacherManagementController
    //   PARTNER + ACADEMIC                 PARTNER_ACADEMIC_ROUTES → TeacherAssignmentController
    //   CENTER/COMPLEX/PARTNER + ACCOUNTANT INVOICE_VIEW_ROUTES  → PartnerInvoiceController
    //   CENTER/COMPLEX/PARTNER             REVENUE_ROUTES       → PartnerRevenueController
    //   CENTER                             CENTER_ONLY_ROUTES   → OnboardingController
    //   TEACHER + PARENT                   MOBILE_DEVICE_ROUTES → DeviceController
    //   TEACHER + PARENT (toàn app)        MOBILE_APP_ROUTES    → mọi /api/app/** (AppTeacher/Parent/Attendance/AppRegistration/app-assignments/app-moovpass)
    //   Staff group (vá lỗ hổng)           STAFF_ONLY_ROUTES    → BankAccount, MoovPassKey, TenantMap, PartnerRegistration, CustomDomain, Reception, CertificateTemplate, MoovPass(non-app), Dashboard, Promo,
    //                                                            + tenant-page admin: Faq/Testimonial/GalleryImage/SafetyPillar/Stat (bản đọc public ở /api/public/*)
    //
    // ┌─ [B] VẪN @PreAuthorize tại controller/method (có biến thể per-method, KHÔNG gom được) ─┐
    //   /api/academic/**       AcademicController       staff; GET method nới +TEACHER (app GV)
    //   /api/notifications/**  NotificationController   staff class-level; 1 method override hasRole('PARENT')
    //   /api/...schedules      ScheduleController       staff; có permitAll() đọc public + 1 method PARENT
    //   /api/hybelive/**       HybeLiveController        create/end: TEACHER; join/chat: TEACHER+PARENT
    //   /api/subscription/**   SubscriptionController   controller hỗn hợp; method xem hóa đơn = +ACCOUNTANT
    //   /api/training-materials TrainingMaterialController  write: SYSTEM_ADMIN; GET: authenticated
    //   /api/translate (#82)   TranslationController    1 method admin op = SYSTEM_ADMIN
    //   /api/payments (#166)   PaymentController        1 method admin op = SYSTEM_ADMIN
    //   /api/admin/** (toàn bộ Admin*Controller)        SYSTEM_ADMIN; riêng .../subscription/invoices = +SYSTEM_ACCOUNTANT
    //
    // ┌─ [C] Chỉ JWT authenticated (scope-based trong service, không khóa role cứng) ─┐
    //   /api/translation-reviews/** (scope theo getEffectivePartnerId)
    //
    // ┌─ [D] MIXED — ĐÃ siết method-level (@PreAuthorize trên endpoint GHI; GET giữ cho parent/teacher đọc) ─┐
    //   WalletController         deposits/withdrawals/transfers → CENTER/COMPLEX/PARTNER (GET ví: parent đọc)
    //   ReportTemplateController CRUD (kể cả /structured) → owner + ACADEMIC (GET: teacher đọc)
    //   BannerController         POST/PATCH/DELETE → staff (GET list: app/parent đọc)
    //   ReportController         POST/PUT/DELETE /api/reports → TEACHER+staff (GV soạn; GET: parent đọc)
    //   CertificateController    create/issue/delete → staff (GET pdf: parent đọc)
    //   AssignmentController     DELETE /api/assignments/{id} → TEACHER+staff (app endpoints đã ở MOBILE_APP_ROUTES)
    //   EventController          class-level → staff (đọc public ở /api/public/events/*)
    //   EventCheckInController   class-level → staff (scan QR tại sự kiện)
    //   /api/contact = public (PUBLIC_POST_ENDPOINTS) — không cần siết.
    //   CÒN LẠI cần rà: /api/app/assignments/.../grade hiện TEACHER+PARENT qua path — nên siết TEACHER-only ở method (chấm điểm).
    //
    // QUY TẮC SỬA: đổi role nhóm [A] → sửa array tương ứng ở trên (1 chỗ).
    //              đổi role nhóm [B] → sửa @PreAuthorize trong controller + cập nhật dòng map này.
    // ════════════════════════════════════════════════════════════════════════
}
