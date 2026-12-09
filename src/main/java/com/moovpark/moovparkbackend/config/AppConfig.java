package com.moovpark.moovparkbackend.config;

import com.moovpark.moovparkbackend.models.AffiliateAccount;
import com.moovpark.moovparkbackend.repositories.AffiliateAccountRepository;
import com.moovpark.moovparkbackend.repositories.InvestmentRepository;
import com.moovpark.moovparkbackend.repositories.TalentProfileRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.TaskExecutor;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestTemplate;

/**
 * AppConfig — misc infrastructure beans.
 *
 * WHY RestTemplate @Bean:
 *   NotificationController cần RestTemplate để gọi OneSignal.
 *   Khai báo @Bean để Spring quản lý lifecycle và dễ mock trong test.
 *
 * WHY JdkClientHttpRequestFactory (khong dung default):
 *   Factory mac dinh (SimpleClientHttpRequestFactory → HttpURLConnection) KHONG
 *   ho tro HTTP PATCH → nem "Invalid HTTP method: PATCH". Vercel Edge Config API
 *   bat buoc PATCH → moi lan ghi map domain→slug fail. java.net.http.HttpClient
 *   (Java 11+) ho tro PATCH + HTTP/2, co san trong JDK 21, khong them dependency.
 *   Ap dung cho moi caller RestTemplate (OneSignal/Azure/Vercel...) — chi tot hon.
 */
@Configuration
@EnableAsync
@RequiredArgsConstructor
public class AppConfig {

    private final UserRepository userRepository;

    @Bean
    public RestTemplate restTemplate() {
        // JDK HttpClient factory → ho tro PATCH (Vercel Edge Config) + HTTP/2.
        return new RestTemplate(new JdkClientHttpRequestFactory());
    }

    /**
     * Thread pool danh rieng cho revalidation webhook FE.
     *
     * WHY tach pool rieng?
     *   → Pool default cua Spring (SimpleAsyncTaskExecutor) tao thread moi cho moi task,
     *     khong reuse → leak resource. Pool nay nho (2-4 thread) vi webhook fire-and-forget,
     *     latency Vercel ~50-200ms, du cho hang chuc admin update song song.
     *
     * WHY queue 50?
     *   → Burst protection: neu Vercel tam thoi cham, queue giu task thay vi reject.
     *     50 du cho moi peak admin → tac vu khac khong bi anh huong.
     */
    @Bean(name = "revalidateExecutor")
    public TaskExecutor revalidateExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(4);
        executor.setQueueCapacity(50);
        executor.setThreadNamePrefix("revalidate-");
        executor.initialize();
        return executor;
    }

    /**
     * Bounded executor for durable migration jobs. A migration is CPU/DB heavy and
     * must not use Spring's unbounded SimpleAsyncTaskExecutor or compete with
     * translation/revalidation work.
     */
    @Bean(name = "migrationExecutor")
    public TaskExecutor migrationExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(1);
        executor.setMaxPoolSize(2);
        executor.setQueueCapacity(20);
        executor.setThreadNamePrefix("migration-");
        executor.initialize();
        return executor;
    }

    /**
     * Thread pool danh rieng cho pipeline dich: listener dong bo ban goc (ngan, < 100ms) va job dich AI theo yeu cau
     * ({@code TranslationJobRunner}, chay vai phut moi job).
     *
     * WHY tach pool rieng?
     *   → SimpleAsyncTaskExecutor default cua Spring tao thread moi cho moi task,
     *     leak resource khi traffic burst. Pool nay co bound → chi co toi da
     *     8 task chay song song du admin spam save 100 lan.
     *   → Tach voi revalidate pool de job dich dai khong an het slot cua webhook revalidate (50-200ms).
     *
     * WHY core=4, max=8, queue=1000?
     *   → Moi job dich chiem 1 thread suot thoi gian chay, nhung toi da 1 job/tenant (index unique
     *     ux_translation_jobs_active) nen 8 thread du cho 8 tenant bam dich cung luc. Phan con lai la event dong bo
     *     ban goc moi lan luu; queue 1000 hap thu burst khi import hang loat.
     */
    @Bean(name = "translationExecutor")
    public TaskExecutor translationExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(4);
        executor.setMaxPoolSize(8);
        executor.setQueueCapacity(1000);
        executor.setThreadNamePrefix("translate-");
        executor.initialize();
        return executor;
    }

    /**
     * Thread pool riêng cho ghi audit log (AuditLogFilter).
     *
     * WHY async?
     * -> Ghi audit log KHÔNG được làm chậm response thật của request — filter
     *    submit task rồi trả response ngay, INSERT chạy nền.
     *
     * WHY queue lớn (5000) + core/max thấp (3/6)?
     * -> Audit log là fire-and-forget, mất vài record lúc traffic đỉnh chấp
     *    nhận được (khác payment — không dùng cho reconciliation tài chính).
     *    Queue lớn hấp thụ burst thay vì tạo thread mới liên tục; core/max thấp
     *    vì mỗi task chỉ là 1 INSERT đơn, không cần nhiều luồng song song. Từ
     *    P1-10 (docs/security/ROLE-FIX-LOG.md), AuditLogFilter ghi thêm cả GET
     *    — lưu lượng qua pool này tăng đáng kể so với lúc chỉ ghi WRITE, nên
     *    nâng cả queue (2000 → 5000) lẫn core/max (2/4 → 3/6) so với trước.
     *
     * WHY setRejectedExecutionHandler riêng thay vì để mặc định (AbortPolicy)?
     * -> Xem javadoc {@link AuditLogTaskRejectionHandler} — mặc định sẽ ném
     *    exception ngay trên luồng request thật khi queue đầy, đúng lúc traffic
     *    cao nhất là lúc không nên xảy ra chuyện đó.
     */
    @Bean(name = "auditLogExecutor")
    public TaskExecutor auditLogExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(3);
        executor.setMaxPoolSize(6);
        executor.setQueueCapacity(5000);
        executor.setThreadNamePrefix("audit-log-");
        executor.setRejectedExecutionHandler(new AuditLogTaskRejectionHandler());
        executor.initialize();
        return executor;
    }

    /**
     * Thread pool riêng cho ExecutiveDashboardServiceImpl chạy song song các
     * BranchMetricProvider (Revenue/Receivable/Enrollment...) — xem
     * docs/EXECUTIVE_DASHBOARD_PLAN.md §3.4.
     *
     * WHY tách pool riêng thay vì dùng chung ForkJoinPool.commonPool()?
     * -> commonPool() còn phục vụ parallel stream ở khắp app — nhiều CEO mở
     *    dashboard cùng lúc có thể làm đói pool chung, ảnh hưởng cả những chỗ
     *    không liên quan. Pool riêng cô lập rủi ro đó.
     *
     * WHY core/max nhỏ (4/8)?
     * -> Mỗi request chỉ fan-out tối đa số provider đã đăng ký (3 ở Đợt A, tối đa
     *    8 khi đủ Đợt B) — 1 CEO mở dashboard tốn tối đa 8 task ngắn (~100-200ms
     *    mỗi query). Queue nhỏ (20) vì task không nên xếp hàng lâu — request đang
     *    chờ đồng bộ (join()), xếp hàng dài chỉ kéo dài latency vô ích thay vì bảo
     *    vệ gì cả.
     */
    @Bean(name = "executiveExecutor")
    public TaskExecutor executiveExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(4);
        executor.setMaxPoolSize(8);
        executor.setQueueCapacity(20);
        executor.setThreadNamePrefix("executive-");
        executor.initialize();
        return executor;
    }

    /**
     * MAIN app UserDetailsService — CHỈ resolve User (bảng users) theo username.
     *
     * WHY tách investor ra: trước đây bean này lookup users TRƯỚC, nếu miss mới
     *   tới investments.findByEmail. Khi một User có username == email của
     *   investor (rất phổ biến vì account đăng ký bằng chính email), login portal
     *   resolve NHẦM sang User đó — hash password khác + role ≠ INVESTOR — nên
     *   đăng nhập fail (BadCredentials) hoặc token sai role, không vào được
     *   dashboard. Portal giờ dùng {@link #investorUserDetailsService} riêng qua
     *   portalAuthenticationManager + portal JWT filter, tách hẳn 2 namespace.
     */
    @Bean
    public UserDetailsService userDetailsService() {
        return username -> userRepository.findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException("User not found: " + username));
    }

    /** Portal investor resolver — CHỈ bảng investments, không đụng users. */
    @Bean
    public UserDetailsService investorUserDetailsService(InvestmentRepository investmentRepository) {
        return email -> investmentRepository.findByEmail(email)
                .map(investor -> org.springframework.security.core.userdetails.User.builder()
                        .username(investor.getEmail())
                        .password(investor.getPassword())
                        .roles("INVESTOR")
                        .build())
                .orElseThrow(() -> new UsernameNotFoundException("Investor not found: " + email));
    }

    /**
     * Affiliate (KOL) resolver — CHỈ bảng affiliate_accounts, không đụng users.
     *
     * WHY chặn mọi status ≠ ACTIVE ngay tại tầng UserDetails?
     * -> Hồ sơ PENDING (chờ duyệt) / REJECTED / SUSPENDED không được cấp token.
     *    Chặn ở đây thay vì trong controller đảm bảo KHÔNG có đường vòng nào
     *    (refresh token, endpoint khác) lọt qua — mọi request đều đi qua bean này.
     *
     * WHY password null → ném UsernameNotFound thay vì để BCrypt so sánh?
     * -> Affiliate loại PARTNER/INVESTMENT không có password (đăng nhập bằng
     *    tài khoản tenant/portal). Để null lọt xuống DaoAuthenticationProvider
     *    sẽ ném NPE/IllegalArgument thay vì BadCredentials sạch.
     */
    @Bean
    public UserDetailsService affiliateUserDetailsService(AffiliateAccountRepository affiliateAccountRepository) {
        return email -> affiliateAccountRepository.findByEmailIgnoreCase(email)
                .filter(a -> a.getPassword() != null && !a.getPassword().isBlank())
                .filter(AffiliateAccount::isActive)
                .map(a -> org.springframework.security.core.userdetails.User.builder()
                        .username(a.getEmail())
                        .password(a.getPassword())
                        .roles("AFFILIATE")
                        .build())
                .orElseThrow(() -> new UsernameNotFoundException("Affiliate not found or not active: " + email));
    }

    /**
     * Ứng viên (talent.moovpark.com) resolver — CHỈ bảng talent_profiles.
     *
     * WHY không có AuthenticationManager riêng như affiliate/investor:
     * -> Đăng nhập bằng OTP (TalentAuthServiceImpl), không qua
     *    DaoAuthenticationProvider so password. Bean này chỉ phục vụ
     *    JwtAuthenticationFilter resolve lại principal cho các request SAU
     *    khi đã có access token (xem JwtAuthenticationFilter#loadUserByUsername).
     *
     * WHY password "N/A": UserDetails.builder() bắt buộc non-null password dù
     *   không dùng tới — không có DaoAuthenticationProvider nào so sánh nó.
     */
    @Bean
    public UserDetailsService talentUserDetailsService(TalentProfileRepository talentProfileRepository) {
        return email -> talentProfileRepository.findByEmail(email)
                .map(profile -> org.springframework.security.core.userdetails.User.builder()
                        .username(profile.getEmail())
                        .password(profile.getId().toString())
                        .roles("TALENT")
                        .build())
                .orElseThrow(() -> new UsernameNotFoundException("Talent profile not found: " + email));
    }

    /**
     * Resolve JWT nhà tuyển dụng Talent Lite (chain /api/talent/employer/**). Subject phải mang tiền tố
     * {@link com.moovpark.moovparkbackend.security.TalentEmployerPrincipal#SUBJECT_PREFIX}; email trần (token ứng viên)
     * không bao giờ khớp. Partner phải là Lite hoặc đã nâng cấp từ Lite (talentUpgradedAt).
     */
    @Bean
    public UserDetailsService talentEmployerUserDetailsService(
            com.moovpark.moovparkbackend.repositories.TalentEmployerMemberRepository memberRepository,
            com.moovpark.moovparkbackend.repositories.PartnerRepository partnerRepository) {
        String prefix = com.moovpark.moovparkbackend.security.TalentEmployerPrincipal.SUBJECT_PREFIX;
        return subject -> {
            if (subject == null || !subject.startsWith(prefix)) {
                throw new UsernameNotFoundException("Not a Talent employer token.");
            }
            String email = subject.substring(prefix.length());
            var member = memberRepository.findByEmail(email)
                    .orElseThrow(() -> new UsernameNotFoundException("Talent employer not found."));
            var partner = partnerRepository.findById(member.getPartnerId())
                    .filter(com.moovpark.moovparkbackend.models.Partner::isTalentEmployerOrg)
                    .orElseThrow(() -> new UsernameNotFoundException("Talent employer not found."));
            return new com.moovpark.moovparkbackend.security.TalentEmployerPrincipal(subject, partner.getId(), email,
                    partner.getStatus() == com.moovpark.moovparkbackend.models.enums.PartnerStatus.ACTIVATE);
        };
    }

    /**
     * AuthenticationManager RIÊNG cho affiliate — cùng lý do tách như
     * portalAuthenticationManager: tránh lẫn vào AuthenticationManager mặc định
     * của app chính (bảng users).
     */
    @Bean
    public AuthenticationManager affiliateAuthenticationManager(
            UserDetailsService affiliateUserDetailsService) {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider();
        provider.setUserDetailsService(affiliateUserDetailsService);
        provider.setPasswordEncoder(passwordEncoder());
        return new ProviderManager(provider);
    }

    @Bean
    public AuthenticationProvider authenticationProvider(UserDetailsService userDetailsService) {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider();
        provider.setUserDetailsService(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder());
        return provider;
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config)
            throws Exception {
        return config.getAuthenticationManager();
    }

    /**
     * AuthenticationManager RIÊNG cho portal — chỉ chạy investorUserDetailsService.
     *
     * WHY không đăng ký như AuthenticationProvider @Bean global: tránh lẫn vào
     *   AuthenticationManager mặc định mà TokenController (login app chính) dùng.
     *   Portal login (PortalAuthController) inject bean này theo tên.
     */
    @Bean
    public AuthenticationManager portalAuthenticationManager(
            UserDetailsService investorUserDetailsService) {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider();
        provider.setUserDetailsService(investorUserDetailsService);
        provider.setPasswordEncoder(passwordEncoder());
        return new ProviderManager(provider);
    }

    /**
     * BCrypt strength = 12 (default 10).
     * WHY 12: Cân bằng security vs performance.
     *   Strength 10 ≈ 100ms, strength 12 ≈ 400ms — chấp nhận được cho login flow.
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }
}
