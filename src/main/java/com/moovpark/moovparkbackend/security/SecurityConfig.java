package com.moovpark.moovparkbackend.security;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity(prePostEnabled = true) // cho phép @PreAuthorize
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthFilter;
    private final AuditLogFilter auditLogFilter;
    private final TrialReadOnlyFilter trialReadOnlyFilter;
    private final JwtAuthEntryPoint jwtAuthEntryPoint;
    private final JwtAccessDeniedHandler jwtAccessDeniedHandler;
    private final AuthenticationProvider authenticationProvider;

    // Deps để dựng portal JWT filter riêng (resolve investor-only, tách khỏi users).
    private final JwtService jwtService;
    private final com.fasterxml.jackson.databind.ObjectMapper objectMapper;
    private final org.springframework.security.core.userdetails.UserDetailsService investorUserDetailsService;
    private final org.springframework.security.core.userdetails.UserDetailsService affiliateUserDetailsService;
    private final org.springframework.security.core.userdetails.UserDetailsService talentUserDetailsService;
    private final org.springframework.security.core.userdetails.UserDetailsService talentEmployerUserDetailsService;
    // P1-4: JwtAuthenticationFilter giờ cần StaffRepository để kiểm staff.isActive khi
    // xác thực. 3 chain investor/affiliate/talent bên dưới new JwtAuthenticationFilter
    // riêng (UserDetails KHÔNG phải User — instanceof guard trong filter tự no-op cho
    // chúng), nhưng vẫn phải truyền đủ tham số constructor.
    private final com.moovpark.moovparkbackend.repositories.StaffRepository staffRepository;
    private final AuthCookieService authCookieService;

    /**
     * Separate management port (TC-I-09): when {@code management.server.port} AND {@code management.server.address} are both set
     * (ops bind it to 127.0.0.1), a local Prometheus/health scraper can reach {@code /actuator/**} on that port without a JWT.
     * WHY both: the port alone would also open it on 0.0.0.0 if the address were forgotten. Unset = old behaviour: only
     * /actuator/health is public and /actuator/prometheus needs a Bearer token on the main port.
     */
    @org.springframework.beans.factory.annotation.Value("${management.server.port:-1}")
    private int managementPort;
    @org.springframework.beans.factory.annotation.Value("${management.server.address:}")
    private String managementAddress;

    /** True for /actuator requests that arrived on the dedicated, explicitly-bound management port. */
    static boolean isManagementRequest(int localPort, int managementPort, String managementAddress, String uri) {
        return managementPort > 0 && managementAddress != null && !managementAddress.isBlank()
                && localPort == managementPort && uri != null && uri.startsWith("/actuator/");
    }

    // ──────────────────── Security Filter Chain ────────────────────

    @Bean
    @org.springframework.core.annotation.Order(1)
    public SecurityFilterChain portalSecurityFilterChain(HttpSecurity http) throws Exception {
        // Filter riêng cho portal: validate token bằng investorUserDetailsService
        // (bảng investments), KHÔNG dùng global UDS (users). Ngăn token investor bị
        // resolve nhầm sang User trùng username → 403 ở anyRequest().hasRole("INVESTOR").
        JwtAuthenticationFilter portalJwtAuthFilter =
                new JwtAuthenticationFilter(jwtService, investorUserDetailsService, objectMapper, staffRepository, authCookieService);

        http.securityMatcher("/api/portal/**")
                .csrf(AbstractHttpConfigurer::disable)
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint(jwtAuthEntryPoint)
                        .accessDeniedHandler(jwtAccessDeniedHandler)
                )
                .sessionManagement(session -> session
                        .sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.POST, Endpoints.PORTAL_PUBLIC_ENDPOINTS).permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/portal/catalogs/*").permitAll()
                        .anyRequest().hasRole("INVESTOR")
                )
                .addFilterBefore(portalJwtAuthFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    /**
     * Chain riêng cho affiliate (KOL tự đăng ký) — mirror portalSecurityFilterChain.
     *
     * WHY tách chain thay vì nhét vào chain chính?
     * -> KOL không có row trong `users`, token của họ phải validate bằng
     *    affiliateUserDetailsService (bảng affiliate_accounts). Dùng chung chain
     *    chính sẽ khiến global UDS lookup `users` và ném UsernameNotFound.
     *    Cùng lý do portal investor đã tách (xem AppConfig#investorUserDetailsService).
     *
     * WHY /api/affiliate/auth/** permitAll?
     * -> login/forgot-password phải gọi được khi CHƯA có token.
     */
    @Bean
    @org.springframework.core.annotation.Order(2)
    public SecurityFilterChain affiliateSecurityFilterChain(HttpSecurity http) throws Exception {
        JwtAuthenticationFilter affiliateJwtAuthFilter =
                new JwtAuthenticationFilter(jwtService, affiliateUserDetailsService, objectMapper, staffRepository, authCookieService);

        http.securityMatcher("/api/affiliate/**")
                .csrf(AbstractHttpConfigurer::disable)
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint(jwtAuthEntryPoint)
                        .accessDeniedHandler(jwtAccessDeniedHandler)
                )
                .sessionManagement(session -> session
                        .sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/affiliate/auth/**").permitAll()
                        .anyRequest().hasRole("AFFILIATE")
                )
                .addFilterBefore(affiliateJwtAuthFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    /**
     * Chain riêng cho nhà tuyển dụng Talent Lite (docs/TALENT_PLAN.md Phase 1) — mirror talentSecurityFilterChain.
     *
     * WHY Order(2) (cùng số với affiliate): phải đứng TRƯỚC chain ứng viên vì /api/talent/** bao cả
     * /api/talent/employer/**. Matcher không giao với /api/affiliate/** nên trùng số thứ tự với affiliate vô hại.
     *
     * WHY UDS riêng: token Lite có subject "talent-employer:&lt;email&gt;" (TalentEmployerPrincipal) — token ứng viên
     * (subject email trần) không resolve được ở đây và ngược lại, nên TALENT không dùng được route nhà tuyển dụng.
     */
    @Bean
    @org.springframework.core.annotation.Order(2)
    public SecurityFilterChain talentEmployerSecurityFilterChain(HttpSecurity http) throws Exception {
        JwtAuthenticationFilter employerJwtAuthFilter =
                new JwtAuthenticationFilter(jwtService, talentEmployerUserDetailsService, objectMapper, staffRepository, authCookieService);

        http.securityMatcher("/api/talent/employer/**")
                .csrf(AbstractHttpConfigurer::disable)
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint(jwtAuthEntryPoint)
                        .accessDeniedHandler(jwtAccessDeniedHandler)
                )
                .sessionManagement(session -> session
                        .sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/talent/employer/auth/**").permitAll()
                        .anyRequest().hasRole(TalentEmployerPrincipal.ROLE)
                )
                .addFilterBefore(employerJwtAuthFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    /**
     * Chain riêng cho ứng viên (talent.moovpark.com) — mirror affiliateSecurityFilterChain.
     *
     * WHY tách chain: talent_profiles không có row `users`, JWT của ứng viên
     * phải validate bằng talentUserDetailsService, không phải global UDS.
     *
     * WHY /api/talent/auth/** permitAll: request-otp/verify-otp phải gọi được
     * khi CHƯA có token. Endpoint public khác của module này (search job, apply)
     * nằm ở /api/public/job-posts/** — đã permitAll qua Endpoints.PUBLIC_*.
     */
    @Bean
    @org.springframework.core.annotation.Order(3)
    public SecurityFilterChain talentSecurityFilterChain(HttpSecurity http) throws Exception {
        JwtAuthenticationFilter talentJwtAuthFilter =
                new JwtAuthenticationFilter(jwtService, talentUserDetailsService, objectMapper, staffRepository, authCookieService);

        http.securityMatcher("/api/talent/**")
                .csrf(AbstractHttpConfigurer::disable)
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint(jwtAuthEntryPoint)
                        .accessDeniedHandler(jwtAccessDeniedHandler)
                )
                .sessionManagement(session -> session
                        .sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/talent/auth/**").permitAll()
                        .anyRequest().hasRole("TALENT")
                )
                .addFilterBefore(talentJwtAuthFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    @org.springframework.core.annotation.Order(4)
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                // 1. Disable CSRF — không cần vì stateless JWT
                .csrf(AbstractHttpConfigurer::disable)

                // 2. CORS configuration
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))

                // 3. Exception handling — custom JSON responses
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint(jwtAuthEntryPoint) // 401
                        .accessDeniedHandler(jwtAccessDeniedHandler) // 403
                )

                // 4. Stateless session — no HttpSession
                .sessionManagement(session -> session
                        .sessionCreationPolicy(SessionCreationPolicy.STATELESS))

                // 5. Authorization rules
                .authorizeHttpRequests(auth -> auth
                        // WHY mo /actuator/health public:
                        //   - Docker HEALTHCHECK + CI smoke test goi endpoint nay khong co JWT.
                        //   - Spring Boot Actuator mac dinh chi expose 'health' (xem
                        //     application.yml management.endpoints.web.exposure.include).
                        //   - Health endpoint chi tra ve {"status":"UP"} khi nhom 'never',
                        //     KHONG leak DB version / disk / mem -> an toan public.
                        .requestMatchers("/actuator/health", "/actuator/health/**").permitAll()
                        .requestMatchers(req -> isManagementRequest(req.getLocalPort(), managementPort, managementAddress, req.getRequestURI())).permitAll()
                        // Local QA file mode only (no handler exists in default GCS mode -> 404).
                        .requestMatchers(HttpMethod.GET, "/local-files/**").permitAll()

                        // Public POST endpoints
                        .requestMatchers(HttpMethod.POST, Endpoints.PUBLIC_POST_ENDPOINTS).permitAll()
                        // Public GET endpoints
                        .requestMatchers(HttpMethod.GET, Endpoints.PUBLIC_GET_ENDPOINTS).permitAll()

                        // Role-based endpoints
                        .requestMatchers(Endpoints.SYSTEM_ADMIN_ROUTES).hasRole("SYSTEM_ADMIN")
                        // CRM email nội bộ: chỉ 3 role hệ thống Moov, role nào làm được thao tác nào do @PreAuthorize.
                        .requestMatchers(Endpoints.CRM_ROUTES)
                        .hasAnyRole("SYSTEM_ADMIN", "SYSTEM_SALES", "SYSTEM_MARKETING")
                        // ROLE-AUDIT P1-6 (22/09/2026): PHẢI đứng TRƯỚC CHAIN_MANAGEMENT_ROUTES —
                        //   requestMatchers khớp theo THỨ TỰ đăng ký (match đầu thắng, không theo độ
                        //   cụ thể). L8: thêm ACCOUNTANT; L12: bỏ /api/statistics/center/revenue.
                        .requestMatchers(Endpoints.REVENUE_ROUTES).hasAnyRole("CENTER", "COMPLEX", "PARTNER", "ACCOUNTANT")
                        // P3: đối soát root ↔ chi nhánh — cùng tập role với REVENUE_ROUTES, cũng
                        //   phải đứng TRƯỚC CHAIN_MANAGEMENT_ROUTES vì /api/partner/** khớp sau.
                        .requestMatchers(Endpoints.SETTLEMENT_ROUTES).hasAnyRole("CENTER", "COMPLEX", "PARTNER", "ACCOUNTANT")
                        // docs/EXECUTIVE_DASHBOARD_PLAN.md: Branch Matrix — xem WHY ở
                        // Endpoints.EXECUTIVE_DASHBOARD_ROUTES.
                        .requestMatchers(Endpoints.EXECUTIVE_DASHBOARD_ROUTES).hasAnyRole("CENTER", "COMPLEX", "PARTNER", "SYSTEM_ADMIN")
                        // ROLE-AUDIT P1-7 (22/09/2026): checkout (nâng gói/mua slot/AI
                        // addon) là quyết định tiền, chỉ chủ.
                        .requestMatchers(Endpoints.PAYMENT_CHECKOUT_ROUTES).hasAnyRole("CENTER", "COMPLEX", "PARTNER")
                        // WHY +ACADEMIC,RECEPTION: staff cấp root cần đọc danh sách chi nhánh
                        //   (/api/partners/center/sub-partners) để đổ dropdown "chọn chi nhánh"
                        //   khi tạo học viên, và xem KPI center (/api/statistics/center/**, TRỪ
                        //   /revenue — đã tách riêng ở trên, P1-6).
                        //   Cả 2 path đều read-only + service đã scope theo centerId/rootTenant.
                        .requestMatchers(Endpoints.CHAIN_MANAGEMENT_ROUTES)
                        .hasAnyRole("COMPLEX", "CENTER", "PARTNER", "ACADEMIC", "RECEPTION")
                        // WHY mo cho ca staff roles: /api/statistics/partner/** la dashboard KPI
                        //   chung — Partner zone admin, root admin (CENTER/COMPLEX), va staff
                        //   (ACADEMIC/RECEPTION/SALES) deu can xem stat cua tenant. Chi PARTNER
                        //   khien staff 403 silent → FE hien 0 ma khong log gi o BE.
                        //   Authorization fine-grained (caller co quyen xem tenant nao) da xu ly
                        //   o service layer qua resolveRootTenantId, khong can siet o filter.
                        .requestMatchers(Endpoints.PARTNER_MGMT_ROUTES)
                        .hasAnyRole("PARTNER", "CENTER", "COMPLEX",
                                        "ACADEMIC", "RECEPTION", "SALES")

                        // ─── Controller guards gom về path-based (xem Endpoints [A]) ───
                        // WHY đặt SAU SYSTEM_ADMIN_ROUTES: /api/partner/teachers/admin/** phải
                        //   match SYSTEM_ADMIN trước, phần còn lại /api/partner/teachers/** mới
                        //   rơi vào staff+admin. requestMatchers xét theo THỨ TỰ, match đầu thắng.
                        // Tuyển dụng: chỉ HR + chủ trường (KHÔNG PARTNER/zone — xem WHY ở
                        // Endpoints.RECRUITMENT_ROUTES) — hẹp hơn STAFF_ROLES.
                        // PHẢI đứng TRƯỚC STAFF_ROUTES vì không nằm trong mảng đó.
                        .requestMatchers(Endpoints.RECRUITMENT_ROUTES)
                        .hasAnyRole("HR", "CENTER", "COMPLEX", "PARTNER")
                        // Phễu tư vấn chỉ dành cho SALES và chủ trường. Đặt trước STAFF_ROUTES
                        // để RECEPTION/ACADEMIC/ACCOUNTANT/HR không gọi trực tiếp được API lead.
                        .requestMatchers(Endpoints.LEAD_ROUTES)
                        .hasAnyRole("SALES", "CENTER", "COMPLEX", "PARTNER")
                        // Guest Orders + Event Registrations: khớp đúng FE (RECEPTION + chủ
                        // trường), trước đây không match matcher nào → lọt xuống
                        // anyRequest().authenticated() (mọi role kể cả TEACHER/PARENT).
                        .requestMatchers(Endpoints.GUEST_EVENT_ROUTES)
                        .hasAnyRole("RECEPTION", "CENTER", "COMPLEX", "PARTNER")
                        // Xuất VAT invoice: kế toán + chủ trường, khác phạm vi RECEPTION ở trên.
                        .requestMatchers(Endpoints.VAT_INVOICE_REQUEST_ROUTES)
                        .hasAnyRole("ACCOUNTANT", "CENTER", "COMPLEX", "PARTNER")
                        .requestMatchers(Endpoints.CORE_SCHOOL_ROUTES)
                        .hasAnyRole("CENTER", "COMPLEX", "PARTNER", "RECEPTION", "SALES", "ACADEMIC")
                        .requestMatchers(Endpoints.CURRICULUM_ROUTES)
                        .hasAnyRole("CENTER", "COMPLEX", "PARTNER", "ACADEMIC")
                        .requestMatchers(HttpMethod.GET, Endpoints.BANK_ACCOUNT_PAYMENT_READ_ROUTES)
                        .hasAnyRole("CENTER", "COMPLEX", "PARTNER", "RECEPTION", "SALES", "ACCOUNTANT")
                        .requestMatchers(Endpoints.TENANT_FINANCE_ROUTES)
                        .hasAnyRole("CENTER", "COMPLEX", "PARTNER", "ACCOUNTANT")
                        .requestMatchers(Endpoints.TENANT_CONTENT_ROUTES)
                        .hasAnyRole("CENTER", "COMPLEX")
                        .requestMatchers(Endpoints.MANUAL_PAYMENT_ROUTES)
                        .hasAnyRole("CENTER", "COMPLEX", "PARTNER", "RECEPTION", "ACCOUNTANT")
                        .requestMatchers(Endpoints.COLLECTION_ROUTES)
                        .hasAnyRole("CENTER", "COMPLEX", "PARTNER", "RECEPTION", "ACCOUNTANT")
                        .requestMatchers(Endpoints.FINANCE_PROFILE_ROUTES)
                        .hasAnyRole("CENTER", "COMPLEX", "PARTNER", "RECEPTION", "ACCOUNTANT")
                        .requestMatchers(Endpoints.FINANCE_SETTINGS_ROUTES)
                        .hasAnyRole("CENTER", "COMPLEX", "PARTNER", "RECEPTION", "ACCOUNTANT", "SALES", "ACADEMIC", "HR")
                        // L9 — PHẢI đứng trước REGISTRATION_RECEPTION_ROUTES, xem Endpoints.
                        .requestMatchers(HttpMethod.POST, Endpoints.REGISTRATION_CONFIRM_PAYMENT_ROUTES)
                        .hasAnyRole("CENTER", "COMPLEX", "PARTNER", "RECEPTION", "SALES", "ACCOUNTANT")
                        .requestMatchers(HttpMethod.GET, Endpoints.TUITION_CREDIT_QUOTE_ROUTES)
                        .hasAnyRole("CENTER", "COMPLEX", "PARTNER", "RECEPTION", "SALES", "ACCOUNTANT")
                        .requestMatchers(Endpoints.REGISTRATION_RECEPTION_ROUTES)
                        .hasAnyRole("CENTER", "COMPLEX", "PARTNER", "RECEPTION", "SALES")
                        // Phiếu lương của chính mình: staff + giáo viên. PHẢI đứng TRƯỚC
                        // STAFF_ROUTES — "/api/partner/payroll/**" ở đó sẽ nuốt nếu để sau
                        // → giáo viên 403. Ai xem được phiếu nào vẫn do PayrollService quyết
                        // định (chủ thể = tài khoản đang đăng nhập, kỳ phải đã duyệt chi).
                        .requestMatchers(Endpoints.PAYROLL_SELF_ROUTES)
                        .hasAnyRole("CENTER", "COMPLEX", "PARTNER", "RECEPTION", "SALES", "ACADEMIC",
                                    "ACCOUNTANT", "HR", "TEACHER")
                        .requestMatchers(Endpoints.STAFF_ROUTES).hasAnyRole(Endpoints.STAFF_ROLES)
                        .requestMatchers(Endpoints.STAFF_OR_ADMIN_ROUTES)
                        .hasAnyRole("CENTER", "COMPLEX", "PARTNER", "RECEPTION", "SALES", "ACADEMIC", "HR", "SYSTEM_ADMIN")
                        .requestMatchers(Endpoints.PARTNER_ACADEMIC_ROUTES).hasAnyRole("PARTNER", "ACADEMIC")
                        .requestMatchers(HttpMethod.GET, Endpoints.INVOICE_LIST_ROUTES)
                        .hasAnyRole("CENTER", "COMPLEX", "PARTNER", "ACCOUNTANT", "RECEPTION")
                        .requestMatchers(Endpoints.INVOICE_VIEW_ROUTES)
                        .hasAnyRole("CENTER", "COMPLEX", "PARTNER", "ACCOUNTANT")
                        // REVENUE_ROUTES đăng ký sớm hơn (trước CHAIN_MANAGEMENT_ROUTES) —
                        // xem WHY ở đó, P1-6.
                        .requestMatchers(Endpoints.AUDIT_LOG_ROUTES).hasAnyRole("CENTER", "COMPLEX", "PARTNER")
                        .requestMatchers(Endpoints.TALENT_WALLET_ROUTES).hasAnyRole("CENTER", "COMPLEX")
                        .requestMatchers(Endpoints.DATA_DELETION_REQUEST_ROUTES).hasAnyRole("CENTER", "COMPLEX", "PARTNER")
                        .requestMatchers(Endpoints.CENTER_ONLY_ROUTES).hasRole("CENTER")
                        .requestMatchers(Endpoints.MOBILE_DEVICE_ROUTES).hasAnyRole("TEACHER", "PARENT")

                        // ─── Vá lỗ hổng: path trước đây chỉ authenticated() (mọi role) ───
                        // Chat: teacher + parent + staff trường (school-web comms hub).
                        //   PHẢI đứng TRƯỚC MOBILE_APP_ROUTES — requestMatchers xét theo
                        //   thứ tự, "/api/app/**" sẽ nuốt "/api/app/chat/**" nếu để sau.
                        //   Chỉ an toàn mở rộng audience vì ChatController.assertSelf() đã
                        //   ràng mọi userId/senderId vào principal (trước đó là IDOR).
                        //   SYSTEM_ADMIN co trong danh sach vi ho tra loi hang doi ho tro
                        //   `hq_<rootId>` qua chinh cac endpoint room nhom nay. Khong noi
                        //   them quyen doc chat cua truong: ChatMembershipService chi cho
                        //   admin vao room hq_ (class_/dept_/desk_ deu doi ho so
                        //   Staff/Partner/Parent/Teacher ma tai khoan admin khong co).
                        .requestMatchers(Endpoints.CHAT_ROUTES)
                        .hasAnyRole("TEACHER", "PARENT", "CENTER", "COMPLEX", "PARTNER",
                                    "RECEPTION", "SALES", "ACADEMIC", "ACCOUNTANT",
                                    "SYSTEM_ADMIN")
                        // App mobile: /api/app/** còn lại chỉ TEACHER + PARENT.
                        .requestMatchers(Endpoints.MOBILE_APP_ROUTES).hasAnyRole("TEACHER", "PARENT")
                        // Quét cổng read-only (dashboard + lookup): staff group + GATE_SCANNER.
                        //   PHẢI đứng TRƯỚC STAFF_ONLY_ROUTES — "/api/moovpass/**" ở đó sẽ nuốt
                        //   nếu để sau → GATE_SCANNER 403 (dashboard trống).
                        .requestMatchers(Endpoints.SCANNER_READ_ROUTES).hasAnyRole(Endpoints.SCANNER_ROLES)
                        // C8: payment for an approved request does not grant key-management or approval rights.
                        .requestMatchers(HttpMethod.POST,Endpoints.TUITION_CREDIT_TOPUP_PAYMENT_ROUTES)
                        .hasAnyRole("CENTER", "COMPLEX", "PARTNER", "RECEPTION", "SALES", "ACCOUNTANT")
                        .requestMatchers(HttpMethod.GET,Endpoints.TUITION_CREDIT_TOPUP_APPROVED_ROUTES)
                        .hasAnyRole("CENTER", "COMPLEX", "PARTNER", "RECEPTION", "SALES", "ACCOUNTANT")
                        .requestMatchers(HttpMethod.POST,Endpoints.TUITION_CREDIT_CHARGE_PAYMENT_ROUTES)
                        .hasAnyRole("CENTER", "COMPLEX", "PARTNER", "RECEPTION", "SALES", "ACCOUNTANT")
                        .requestMatchers(HttpMethod.GET,Endpoints.TUITION_INSTALLMENT_BALANCE_ROUTES)
                        .hasAnyRole("CENTER", "COMPLEX", "PARTNER", "RECEPTION", "SALES", "ACCOUNTANT")
                        // TC-E-09: createPlan lists RECEPTION and ACCOUNTANT too; the route rule used to cut them off first.
                        .requestMatchers(HttpMethod.POST,Endpoints.TUITION_INSTALLMENT_BALANCE_ROUTES)
                        .hasAnyRole("CENTER", "COMPLEX", "PARTNER", "RECEPTION", "ACCOUNTANT")
                        // Quản trị key/audit tại quầy: owner + RECEPTION. Không mở cho
                        // SALES/ACADEMIC/ACCOUNTANT/HR dù họ thuộc STAFF_ROLES chung.
                        .requestMatchers(Endpoints.MOOVPASS_ADMIN_ROUTES)
                        .hasAnyRole("CENTER", "COMPLEX", "PARTNER", "RECEPTION")
                        // Đợt F2: domain riêng + bản đồ 2D — cấu hình hạ tầng/thương hiệu
                        // cả chuỗi, hẹp hơn STAFF_ONLY_ROUTES bên dưới. PHẢI đứng TRƯỚC
                        // STAFF_ONLY_ROUTES — "/api/partner/tenant-map"/"custom-domain" từng
                        // nằm trong mảng đó, chuyển ra đây thì phải khai TRƯỚC để không lọt
                        // xuống rule rộng hơn.
                        .requestMatchers(Endpoints.TENANT_INFRA_ROUTES).hasAnyRole("CENTER", "COMPLEX")
                        // Ví điểm — quầy (W2): lễ tân / kế toán ghi được; service kiểm node + vai trò.
                        // CENTER: chuỗi trung tâm Hyper (Q1, 2026-10-05) — PointsAccessGuard chặn CENTER gói khác.
                        // CASHIER (V42): chỉ quầy trừ điểm + đọc chương trình / danh mục (POINTS_CASHIER_READ_ROUTES);
                        // nạp điểm vẫn chặn ở controller + service.
                        .requestMatchers(Endpoints.POINTS_POS_ROUTES)
                        .hasAnyRole("COMPLEX", "CENTER", "PARTNER", "RECEPTION", "ACCOUNTANT", "CASHIER")
                        .requestMatchers(HttpMethod.GET, Endpoints.POINTS_CASHIER_READ_ROUTES)
                        .hasAnyRole("COMPLEX", "CENTER", "PARTNER", "RECEPTION", "ACCOUNTANT", "CASHIER")
                        .requestMatchers(Endpoints.POINTS_WALLET_ROUTES)
                        .hasAnyRole("COMPLEX", "CENTER", "PARTNER", "RECEPTION", "ACCOUNTANT")
                        // Yêu cầu huỷ đơn điểm (Đợt E): chủ / kế toán / chủ khu duyệt; service chặn lễ tân + thu ngân.
                        .requestMatchers(Endpoints.POINTS_VOID_REQUEST_ROUTES)
                        .hasAnyRole("COMPLEX", "CENTER", "PARTNER", "RECEPTION", "ACCOUNTANT", "CASHIER")
                        // Ví điểm (W1): đọc cho chủ + lễ tân + kế toán, ghi chỉ tài khoản chủ.
                        .requestMatchers(HttpMethod.GET, Endpoints.POINTS_ROUTES)
                        .hasAnyRole("COMPLEX", "CENTER", "PARTNER", "RECEPTION", "ACCOUNTANT")
                        .requestMatchers(Endpoints.POINTS_ROUTES).hasAnyRole("COMPLEX", "CENTER", "PARTNER")
                        // TC-E-12: CASHIER can open/close a tuition cash drawer.
                        .requestMatchers(Endpoints.CASHIER_SHIFT_ROUTES)
                        .hasAnyRole("CENTER", "COMPLEX", "PARTNER", "RECEPTION", "CASHIER")
                        // Staff-only: chặn token mobile gọi API quản trị tenant.
                        .requestMatchers(Endpoints.STAFF_ONLY_ROUTES).hasAnyRole(Endpoints.STAFF_ROLES)
                        // Danh sách chứng chỉ / báo cáo (P0-5): path chính xác, không /**, để
                        // /api/reports/{id}, /{id}/report.pdf, /api/certificates/{id}/certificate.pdf
                        // vẫn mở cho PARENT (kiểm theo học viên trong controller).
                        .requestMatchers(HttpMethod.GET, Endpoints.CERTIFICATE_LIST_ROUTES).hasAnyRole(Endpoints.STAFF_ROLES)
                        .requestMatchers(HttpMethod.GET, Endpoints.REPORT_LIST_ROUTES)
                        .hasAnyRole("CENTER", "COMPLEX", "PARTNER", "RECEPTION", "SALES", "ACADEMIC",
                                    "ACCOUNTANT", "HR", "TEACHER")
                        .requestMatchers(Endpoints.GROWTH_PROFILE_ROUTES)
                        .hasAnyRole("CENTER", "COMPLEX", "PARTNER", "ACADEMIC", "TEACHER")
                        .requestMatchers(Endpoints.CHURN_RISK_ROUTES)
                        .hasAnyRole("CENTER", "COMPLEX", "PARTNER", "ACADEMIC")
                        .requestMatchers(Endpoints.SATISFACTION_INSIGHT_ROUTES)
                        .hasAnyRole("CENTER", "COMPLEX", "PARTNER", "ACADEMIC")
                        .requestMatchers(Endpoints.EXECUTIVE_SUMMARY_ROUTES)
                        .hasAnyRole("CENTER", "COMPLEX")
                        .requestMatchers(Endpoints.ACADEMIC_CALENDAR_ROUTES)
                        .hasAnyRole("CENTER", "COMPLEX", "PARTNER", "ACADEMIC", "TEACHER")
                        .requestMatchers(Endpoints.ASSESSMENT_FRAMEWORK_ROUTES)
                        .hasAnyRole("CENTER", "COMPLEX", "PARTNER", "ACADEMIC", "TEACHER")
                        .requestMatchers(Endpoints.CUSTOM_FIELD_ROUTES)
                        .hasAnyRole("CENTER", "COMPLEX", "PARTNER", "ACADEMIC", "TEACHER")
                        .requestMatchers(Endpoints.REPORT_LAYOUT_ROUTES)
                        .hasAnyRole("CENTER", "COMPLEX", "PARTNER", "ACADEMIC")
                        .requestMatchers(Endpoints.ACADEMIC_POLICY_ROUTES)
                        .hasAnyRole("CENTER", "COMPLEX", "PARTNER", "ACADEMIC", "ACCOUNTANT")
                        .requestMatchers(Endpoints.ADMISSION_ROUTES)
                        .hasAnyRole("CENTER", "COMPLEX", "PARTNER", "RECEPTION", "SALES", "ACADEMIC", "TEACHER")
                        .requestMatchers(Endpoints.ENROLLMENT_CHANGE_ROUTES)
                        .hasAnyRole("CENTER", "COMPLEX", "PARTNER", "RECEPTION", "ACADEMIC")
                        .requestMatchers(Endpoints.HOLIDAY_ROUTES)
                        .hasAnyRole("CENTER", "COMPLEX", "PARTNER", "RECEPTION", "ACADEMIC")
                        .requestMatchers(Endpoints.STAFF_ATTENDANCE_ROUTES)
                        .hasAnyRole("CENTER", "COMPLEX", "PARTNER", "RECEPTION", "ACADEMIC")
                        .requestMatchers(Endpoints.PERIOD_REPORT_ROUTES)
                        .hasAnyRole("CENTER", "COMPLEX", "PARTNER", "ACADEMIC", "TEACHER")
                        .requestMatchers(Endpoints.COURSE_RENEWAL_ROUTES)
                        .hasAnyRole("CENTER", "COMPLEX", "PARTNER", "ACADEMIC", "SALES")
                        .requestMatchers(Endpoints.TEACHER_COACHING_ROUTES)
                        .hasAnyRole("ACADEMIC", "TEACHER")

                        // ─── Đợt E MỤC 0: 4 nhóm route "mồ côi" khai tường minh (xem Endpoints.java) ───
                        // Đợt F3: KB/settings hẹp hơn — PHẢI đứng TRƯỚC AI_ADMIN_ROUTES
                        // (rule rộng hơn ngay dưới sẽ nuốt nếu để sau).
                        .requestMatchers(Endpoints.AI_CONTENT_ROUTES).hasAnyRole("CENTER", "COMPLEX", "PARTNER", "ACADEMIC")
                        .requestMatchers(Endpoints.AI_ADMIN_ROUTES).hasAnyRole(Endpoints.STAFF_ROLES)
                        .requestMatchers(Endpoints.TENANT_INFO_ROUTES).hasAnyRole("CENTER", "COMPLEX")
                        .requestMatchers(Endpoints.SUPPORT_CHAT_INBOX_ROUTES).hasRole("SYSTEM_ADMIN")
                        .requestMatchers(Endpoints.SUPPORT_CHAT_MY_ROOM_ROUTES)
                        .hasAnyRole("TEACHER", "PARENT", "CENTER", "COMPLEX", "PARTNER", "RECEPTION",
                                    "SALES", "ACADEMIC", "ACCOUNTANT", "HR", "GATE_SCANNER")
                        .requestMatchers(Endpoints.ACADEMY_LEARNER_ROUTES)
                        .hasAnyRole("TEACHER", "PARENT", "CENTER", "COMPLEX", "PARTNER", "RECEPTION",
                                    "SALES", "ACADEMIC", "ACCOUNTANT", "HR", "GATE_SCANNER", "SYSTEM_ADMIN",
                                    "SYSTEM_ACCOUNTANT", "SYSTEM_SALES")

                        // Đợt E MỤC 2: 219 route trước đây CHỈ sống nhờ anyRequest().authenticated()
                        // — khai tường minh (xem javadoc Endpoints.AUTHENTICATED_FALLBACK_ROUTES, gồm
                        // cả WHY danh sách này lấy từ RequestMappingHandlerMapping thật chứ không chép
                        // tay) để đổi mặc định bên dưới sang denyAll() mà không vỡ các route này.
                        // .authenticated() (không hasAnyRole liệt kê cứng) giữ ĐÚNG hành vi hiện tại —
                        // route có @PreAuthorize thì annotation đó tiếp tục thu hẹp vai trò, route
                        // không có thì vẫn mở cho mọi JWT hợp lệ y hệt trước giờ.
                        .requestMatchers(Endpoints.AUTHENTICATED_FALLBACK_ROUTES).authenticated()

                        // Đợt E MỤC 2 (P1-1): mặc định đổi từ authenticated() sang denyAll() — route
                        // nào lọt qua khỏi TẤT CẢ rule tường minh ở trên giờ bị chặn CỨNG, không còn
                        // âm thầm rơi vào "bất kỳ ai đăng nhập đều gọi được" như trước (chính là lớp
                        // lỗi các MỤC 0/0-A đã vá: route mới thêm mà quên khai role sẽ mở toang thay vì
                        // đóng kín). Điều kiện tiên quyết: MỤC 0 đã vá hết route "mồ côi" phát hiện
                        // được + MỤC 2 vừa khai tường minh 219 route fallback hợp lệ ở trên — nếu bỏ
                        // sót route nào, nó sẽ vỡ NGAY (403 cứng, phát hiện được ngay khi test/dùng
                        // thử), không âm thầm mở như hướng lỗi cũ.
                        .anyRequest().denyAll())

                // 6. Authentication provider
                .authenticationProvider(authenticationProvider)

                // 7. JWT filter BEFORE UsernamePasswordAuthenticationFilter
                .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class)
                // 8. Audit log — BỌC NGOÀI TrialReadOnlyFilter để đọc được status code
                //    SAU KHI filter đó (có thể) trả 423 (xem WHY ở AuditLogFilter).
                .addFilterAfter(auditLogFilter, JwtAuthenticationFilter.class)
                // 9. Trial read-only lock — chạy SAU jwtAuthFilter (cần Bearer token hợp lệ
                //    còn nguyên trong request để tự parse partnerId claim).
                .addFilterAfter(trialReadOnlyFilter, AuditLogFilter.class);

        return http.build();
    }

    // ──────────────────── CORS ────────────────────
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();

        // Origins được phép — production & development
        config.setAllowedOriginPatterns(List.of(
                "https://moovpark.com",
                "https://*.moovpark.com", // allow all subdomains
                "https://app.moovpark.com",
                "http://localhost:*", // local development
                "http://*.localhost:*", // local development with subdomains
                "http://127.0.0.1:*"));

        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "PATCH", "OPTIONS"));
        config.setAllowedHeaders(List.of(
                "Authorization",
                "Content-Type",
                "Accept",
                "X-Requested-With",
                "Origin",
                // TC-I-01 cookie sessions: opt-in marker on login/refresh. Origins above are an explicit
                // moovpark.com list (patterns, echoed back) + allowCredentials; never a bare "*".
                "X-Auth-Mode",
                // Quầy thu điểm gửi kèm khoá chống trừ 2 lần (PointCounterController#charge).
                // Thiếu ở đây thì preflight từ admin / staff web bị từ chối → không trừ được điểm.
                "Idempotency-Key"));
        config.setExposedHeaders(List.of("Authorization", "X-Total-Count"));
        config.setAllowCredentials(true);
        config.setMaxAge(3600L); // pre-flight cache 1h

        // CORS RIENG cho endpoint public — phuc vu trang tenant chay tren CUSTOM DOMAIN.
        // WHY tach: custom domain (vd orpheogroup.asia) la DONG, moi tenant 1 domain bat ky
        //   → khong the liet ke vao whitelist tinh ben tren. Cac endpoint /api/public/** la
        //   du lieu cong khai (stats, gallery, faq, schedule...) → cho phep moi origin doc
        //   la dung thiet ke, khong ro ri gi.
        // WHY allowedOriginPatterns("*") thay vi allowedOrigins("*"):
        //   allowedOrigins("*") + allowCredentials(true) bi spec cam. allowedOriginPatterns
        //   khien Spring ECHO lai origin that trong header → hoat dong ca khi request kem
        //   credentials, ma van mo cho domain tuy y.
        CorsConfiguration publicConfig = new CorsConfiguration();
        publicConfig.setAllowedOriginPatterns(List.of("*"));
        publicConfig.setAllowedMethods(List.of("GET", "POST", "OPTIONS"));
        // Authorization cần có: endpoint public nhưng staff đã login (reception) vẫn gửi
        // kèm Bearer token → preflight liệt kê 'authorization' trong Access-Control-Request-Headers.
        // Thiếu nó → Spring reject preflight, không trả ACAO header → lỗi CORS.
        publicConfig.setAllowedHeaders(List.of("Authorization", "Content-Type", "Accept", "Origin", "X-Requested-With", "X-Auth-Mode"));
        publicConfig.setAllowCredentials(true);
        publicConfig.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        // Path cu the dang ky TRUOC — UrlBasedCorsConfigurationSource match theo do uu tien path.
        source.registerCorsConfiguration("/api/public/**", publicConfig);
        source.registerCorsConfiguration("/**", config);
        return source;
    }
}
