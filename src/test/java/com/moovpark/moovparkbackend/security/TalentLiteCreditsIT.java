package com.moovpark.moovparkbackend.security;

import com.jayway.jsonpath.JsonPath;
import com.moovpark.moovparkbackend.models.InvoiceSubscription;
import com.moovpark.moovparkbackend.models.JobCategory;
import com.moovpark.moovparkbackend.models.JobPost;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.TalentEmployerMember;
import com.moovpark.moovparkbackend.models.TalentProfile;
import com.moovpark.moovparkbackend.models.TalentWalletLot;
import com.moovpark.moovparkbackend.models.enums.BillingPeriod;
import com.moovpark.moovparkbackend.models.enums.EmploymentType;
import com.moovpark.moovparkbackend.models.enums.JobCategoryTrack;
import com.moovpark.moovparkbackend.models.enums.JobPostStatus;
import com.moovpark.moovparkbackend.models.enums.PartnerStatus;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.enums.TalentOrgType;
import com.moovpark.moovparkbackend.models.enums.TalentWalletEntryType;
import com.moovpark.moovparkbackend.models.enums.TenantKind;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.InvoiceSubscriptionRepository;
import com.moovpark.moovparkbackend.repositories.JobPostRepository;
import com.moovpark.moovparkbackend.repositories.TalentEmployerMemberRepository;
import com.moovpark.moovparkbackend.repositories.TalentProfileRepository;
import com.moovpark.moovparkbackend.repositories.TalentWalletLotRepository;
import com.moovpark.moovparkbackend.repositories.TalentWalletRepository;
import com.moovpark.moovparkbackend.services.FlexibleAddonService;
import com.moovpark.moovparkbackend.services.JobPostService;
import com.moovpark.moovparkbackend.services.SubscriptionService;
import com.moovpark.moovparkbackend.services.payment.PaymentGateway;
import com.moovpark.moovparkbackend.services.payment.PaymentGatewayResolver;
import com.moovpark.moovparkbackend.services.payment.PaymentProvider;
import com.moovpark.moovparkbackend.services.payment.dto.PaymentInitRequest;
import com.moovpark.moovparkbackend.services.payment.dto.PaymentInitResult;
import com.moovpark.moovparkbackend.services.talentwallet.TalentWalletLowBalanceJob;
import com.moovpark.moovparkbackend.services.talentwallet.TalentWalletPolicy;
import com.moovpark.moovparkbackend.services.talentwallet.TalentWalletService;
import com.moovpark.moovparkbackend.utils.IdentityBlindIndex;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * Talent Lite với Moov Credits (docs/TALENT_PLAN.md slice 1e): tin thứ 4 trả 50 Credits (xác nhận, thiếu tiền, cờ tắt, idempotent),
 * đẩy tin 100 Credits + xếp hạng công khai, nạp Credits qua checkout nạp ví chung (khoảng 200–10.000, URL quay về talent, lô sau
 * khi thanh toán), API ví của nhà tuyển dụng và phân quyền token.
 */
class TalentLiteCreditsIT extends RoleAuditTestSupport {

    @MockBean FlexibleAddonService flexibleAddonService;
    @MockBean PaymentGatewayResolver gatewayResolver;

    @Autowired TalentWalletService wallets;
    @Autowired TalentWalletPolicy policy;
    @Autowired TalentWalletRepository walletRepository;
    @Autowired TalentWalletLotRepository lotRepository;
    @Autowired com.moovpark.moovparkbackend.repositories.TalentWalletLedgerRepository ledgerRepository;
    @Autowired TalentWalletLowBalanceJob lowBalanceJob;
    @Autowired JobPostService jobPosts;
    @Autowired JobPostRepository jobPostRepository;
    @Autowired TalentEmployerMemberRepository memberRepository;
    @Autowired TalentProfileRepository profileRepository;
    @Autowired InvoiceSubscriptionRepository invoiceRepository;
    @Autowired SubscriptionService subscriptions;

    private PaymentGateway vnpay;
    private PaymentGateway paypal;

    @BeforeEach
    void enable() {
        ReflectionTestUtils.setField(policy, "enabled", true);
        vnpay = mock(PaymentGateway.class);
        when(vnpay.provider()).thenReturn(PaymentProvider.VNPAY);
        when(vnpay.acceptsCurrency(any())).thenAnswer(i -> "VND".equals(i.getArgument(0)));
        when(vnpay.createCheckout(any())).thenReturn(PaymentInitResult.of(PaymentProvider.VNPAY, "https://vnpay.test/pay"));
        paypal = mock(PaymentGateway.class);
        when(paypal.provider()).thenReturn(PaymentProvider.PAYPAL);
        when(paypal.acceptsCurrency(any())).thenAnswer(i -> "USD".equals(i.getArgument(0)));
        when(paypal.createCheckout(any())).thenReturn(PaymentInitResult.of(PaymentProvider.PAYPAL, "https://paypal.test/pay"));
        when(gatewayResolver.resolveFor(any(Partner.class)))
                .thenAnswer(i -> "VN".equals(((Partner) i.getArgument(0)).getCountry()) ? vnpay : paypal);
    }

    @AfterEach
    void disable() {
        ReflectionTestUtils.setField(policy, "enabled", false);
    }

    // ───────────────────────────── fixtures ─────────────────────────────

    private Partner liteOrg(boolean verified, String country) {
        String email = "lite-" + uid() + "@test.local";
        Partner org = partnerRepository.save(Partner.builder()
                .name("Lite " + uid()).type(PartnerType.CENTER).tenantKind(TenantKind.TALENT_LITE)
                .orgType(TalentOrgType.CENTER).status(PartnerStatus.ACTIVATE).email(email).slug("lite-" + uid())
                .country(country).verifiedAt(verified ? LocalDateTime.now() : null).build());
        memberRepository.save(TalentEmployerMember.builder().partnerId(org.getId()).email(email)
                .emailHash(IdentityBlindIndex.hashOf(email)).build());
        return org;
    }

    private String employerBearer(Partner org) {
        return "Bearer " + jwtService.generateTokenForSubject(TalentEmployerPrincipal.subjectOf(org.getEmail()),
                Map.of("role", "TALENT_EMPLOYER", "partnerId", org.getId(), "email", org.getEmail()));
    }

    private JobCategory category() {
        return jobCategoryRepository.save(JobCategory.builder()
                .groupCode("TEACHING").code("LC-" + uid()).slug("lc-" + uid()).name("Tutor " + uid())
                .track(JobCategoryTrack.TEACHER).needsSystemAccount(true).isActive(true).build());
    }

    private JobPost draft(Partner org, String title) {
        return jobPostRepository.save(JobPost.builder()
                .partnerId(org.getId()).jobCategoryId(category().getId()).title(title).slug("lc-job-" + uid())
                .employmentType(EmploymentType.PART_TIME).country("VN")
                .description("Dạy kèm Toán lớp 9 tại nhà học sinh, ba buổi mỗi tuần, mã lớp " + uid() + " " + uid())
                .status(JobPostStatus.DRAFT).build());
    }

    private JobPost draft(Partner org) {
        return draft(org, "Gia sư Toán " + uid());
    }

    /** Tổ chức đã xác minh với đúng 3 tin PUBLISHED (đủ suất miễn phí). */
    private Partner orgWithThreePublished() {
        Partner org = liteOrg(true, "VN");
        for (int i = 0; i < 3; i++) jobPosts.submitJobPost(draft(org).getId(), org.getId());
        return org;
    }

    private void fund(Partner org, long credits) {
        long money = credits * (org.getCountry().equals("VN") ? 1_000 : 5);
        wallets.creditTopUp(invoiceRepository.save(InvoiceSubscription.builder()
                .partnerId(org.getId()).orderId("TWL-" + uid()).email(org.getEmail()).fullName(org.getName())
                .totalAmount(BigDecimal.valueOf(money)).currency(org.getCountry().equals("VN") ? "VND" : "USD")
                .planName("TALENT_WALLET_" + money).billingPeriod(BillingPeriod.MONTHLY).purchaseType("TALENT_WALLET")
                .paymentStatus("PENDING").createdAt(LocalDateTime.now()).talentRenewalTermsAccepted(true)
                .talentTermsVersion("2026-10-22").build()));
    }

    private long balanceMinor(Partner org) {
        return walletRepository.findByRootPartnerId(org.getId()).map(w -> w.getBalance()).orElse(0L);
    }

    private long entries(Partner org, TalentWalletEntryType type) {
        var wallet = walletRepository.findByRootPartnerId(org.getId());
        if (wallet.isEmpty()) return 0;
        return ledgerRepository.firstPage(wallet.get().getId(), PageRequest.of(0, 500)).stream()
                .filter(e -> e.getEntryType() == type).count();
    }

    private MvcResult submit(Partner org, JobPost post, String jsonBody) throws Exception {
        var req = post("/api/talent/employer/job-posts/" + post.getId() + "/submit").header("Authorization", employerBearer(org));
        if (jsonBody != null) req = req.contentType("application/json").content(jsonBody);
        return mockMvc.perform(req).andReturn();
    }

    // ───────────────────────────── tin thứ 4 ─────────────────────────────

    @Test
    @DisplayName("Cờ ví tắt: tin thứ 4 vẫn bị chặn bằng TALENT_LITE_FREE_QUOTA_REACHED, kể cả khi gửi confirmCharge")
    void extraPostWithWalletOffKeepsFreeQuotaError() throws Exception {
        Partner org = orgWithThreePublished();
        fund(org, 500);
        ReflectionTestUtils.setField(policy, "enabled", false);

        MvcResult res = submit(org, draft(org), "{\"confirmCharge\":true}");

        assertThat(res.getResponse().getStatus()).isEqualTo(400);
        assertThat((String) JsonPath.read(body(res), "$.errorCode")).isEqualTo("TALENT_LITE_FREE_QUOTA_REACHED");
        assertThat(entries(org, TalentWalletEntryType.EXTRA_POST)).isZero();
    }

    @Test
    @DisplayName("Không confirmCharge: 400 TALENT_LITE_EXTRA_POST_CONFIRM kèm credits=50, chưa trừ gì")
    void extraPostNeedsConfirmation() throws Exception {
        Partner org = orgWithThreePublished();
        fund(org, 500);

        for (String payload : new String[]{null, "{}", "{\"confirmCharge\":false}"}) {
            MvcResult res = submit(org, draft(org), payload);
            assertThat(res.getResponse().getStatus()).isEqualTo(400);
            assertThat((String) JsonPath.read(body(res), "$.errorCode")).isEqualTo("TALENT_LITE_EXTRA_POST_CONFIRM");
            assertThat((Integer) JsonPath.read(body(res), "$.credits")).isEqualTo(50);
        }
        assertThat(balanceMinor(org)).isEqualTo(500_000);
    }

    @Test
    @DisplayName("Thiếu Credits: 400 TALENT_WALLET_INSUFFICIENT kèm credits (giá) và balanceCredits, tin không được gửi")
    void extraPostWithTooFewCredits() throws Exception {
        Partner org = orgWithThreePublished();
        fund(org, 30);
        JobPost fourth = draft(org);

        MvcResult res = submit(org, fourth, "{\"confirmCharge\":true}");

        assertThat(res.getResponse().getStatus()).isEqualTo(400);
        assertThat((String) JsonPath.read(body(res), "$.errorCode")).isEqualTo("TALENT_WALLET_INSUFFICIENT");
        assertThat((Integer) JsonPath.read(body(res), "$.credits")).isEqualTo(50);
        assertThat((Integer) JsonPath.read(body(res), "$.balanceCredits")).isEqualTo(30);
        assertThat(jobPostRepository.findById(fourth.getId()).orElseThrow().getStatus()).isEqualTo(JobPostStatus.DRAFT);
        assertThat(balanceMinor(org)).isEqualTo(30_000);
    }

    @Test
    @DisplayName("confirmCharge + đủ Credits: trừ 50 một lần, tin vào hàng; gửi lại / sửa / đóng rồi gửi lại không trừ nữa, đóng không hoàn")
    void extraPostIsChargedOncePerPost() throws Exception {
        Partner org = orgWithThreePublished();
        fund(org, 200);
        JobPost fourth = draft(org);

        MvcResult res = submit(org, fourth, "{\"confirmCharge\":true}");

        assertThat(res.getResponse().getStatus()).isEqualTo(200);
        assertThat(body(res)).contains("\"status\":\"PUBLISHED\"");
        assertThat(balanceMinor(org)).isEqualTo(150_000);
        assertThat(entries(org, TalentWalletEntryType.EXTRA_POST)).isEqualTo(1);
        assertThat(ledgerRepository.findByIdempotencyKey("extra-post:" + fourth.getId())).isPresent();

        // Bấm gửi lại khi tin đang chạy, và sửa nội dung tin đang chạy: không trừ.
        assertThat(submit(org, fourth, "{\"confirmCharge\":true}").getResponse().getStatus()).isEqualTo(200);
        mockMvc.perform(put("/api/talent/employer/job-posts/" + fourth.getId()).header("Authorization", employerBearer(org))
                        .contentType("application/json").content("{\"description\":\"Mô tả mới " + uid() + " cho tin thứ tư.\"}"))
                .andReturn();
        assertThat(balanceMinor(org)).isEqualTo(150_000);

        // Đóng tin: không hoàn. Gửi lại (lại là tin thứ 4) KHÔNG cần xác nhận và không trừ lần hai.
        mockMvc.perform(post("/api/talent/employer/job-posts/" + fourth.getId() + "/close")
                .header("Authorization", employerBearer(org))).andReturn();
        assertThat(balanceMinor(org)).isEqualTo(150_000);
        MvcResult again = submit(org, fourth, null);
        assertThat(again.getResponse().getStatus()).isEqualTo(200);
        assertThat(balanceMinor(org)).isEqualTo(150_000);
        assertThat(entries(org, TalentWalletEntryType.EXTRA_POST)).isEqualTo(1);
    }

    // ───────────────────────────── đẩy tin ─────────────────────────────

    @Test
    @DisplayName("Đẩy tin: trừ 100 Credits, featuredUntil = bây giờ + 7 ngày; bấm lại cùng ngày không trừ thêm")
    void boostChargesAndSetsFeaturedUntil() throws Exception {
        Partner org = liteOrg(true, "VN");
        JobPost post = draft(org);
        jobPosts.submitJobPost(post.getId(), org.getId());
        fund(org, 250);

        MvcResult res = mockMvc.perform(post("/api/talent/employer/job-posts/" + post.getId() + "/boost")
                .header("Authorization", employerBearer(org))).andReturn();

        assertThat(res.getResponse().getStatus()).isEqualTo(200);
        String until = JsonPath.read(body(res), "$.featuredUntil");
        LocalDateTime featured = LocalDateTime.parse(until);
        assertThat(featured).isBetween(LocalDateTime.now().plusDays(7).minusMinutes(1), LocalDateTime.now().plusDays(7).plusMinutes(1));
        assertThat(balanceMinor(org)).isEqualTo(150_000);
        assertThat(entries(org, TalentWalletEntryType.BOOST)).isEqualTo(1);

        mockMvc.perform(post("/api/talent/employer/job-posts/" + post.getId() + "/boost")
                .header("Authorization", employerBearer(org))).andReturn();
        assertThat(balanceMinor(org)).isEqualTo(150_000);
        assertThat(jobPostRepository.findById(post.getId()).orElseThrow().getFeaturedUntil())
                .isCloseTo(featured, within(1, java.time.temporal.ChronoUnit.MILLIS));
    }

    @Test
    @DisplayName("Đẩy tin: chỉ tin PUBLISHED, thiếu Credits và cờ tắt đều bị từ chối, không trừ gì")
    void boostRules() throws Exception {
        Partner org = liteOrg(true, "VN");
        JobPost draftPost = draft(org);
        fund(org, 150);

        MvcResult notPublished = mockMvc.perform(post("/api/talent/employer/job-posts/" + draftPost.getId() + "/boost")
                .header("Authorization", employerBearer(org))).andReturn();
        assertThat((String) JsonPath.read(body(notPublished), "$.errorCode")).isEqualTo("TALENT_BOOST_NOT_PUBLISHED");

        jobPosts.submitJobPost(draftPost.getId(), org.getId());
        ReflectionTestUtils.setField(policy, "enabled", false);
        MvcResult off = mockMvc.perform(post("/api/talent/employer/job-posts/" + draftPost.getId() + "/boost")
                .header("Authorization", employerBearer(org))).andReturn();
        assertThat((String) JsonPath.read(body(off), "$.errorCode")).isEqualTo("TALENT_WALLET_LEGAL_HOLD");
        ReflectionTestUtils.setField(policy, "enabled", true);

        // Ví chỉ còn 50 Credits sau khi tiêu bớt: không đủ 100.
        wallets.charge(org.getId(), TalentWalletEntryType.UNLOCK_CONTACT, 100, "unlock:t:" + uid());
        MvcResult poor = mockMvc.perform(post("/api/talent/employer/job-posts/" + draftPost.getId() + "/boost")
                .header("Authorization", employerBearer(org))).andReturn();
        assertThat((String) JsonPath.read(body(poor), "$.errorCode")).isEqualTo("TALENT_WALLET_INSUFFICIENT");
        assertThat((Integer) JsonPath.read(body(poor), "$.credits")).isEqualTo(100);
        assertThat(entries(org, TalentWalletEntryType.BOOST)).isZero();
        assertThat(jobPostRepository.findById(draftPost.getId()).orElseThrow().getFeaturedUntil()).isNull();
    }

    @Test
    @DisplayName("Đẩy dở thì cộng nối 7 ngày vào hạn cũ; hết hạn thì tính lại từ bây giờ")
    void boostExtendsAnActiveBoost() {
        JobPost post = JobPost.builder().build();
        LocalDateTime now = LocalDateTime.now();
        post.setFeaturedUntil(now.plusDays(3));
        post.boostFor(7, now);
        assertThat(post.getFeaturedUntil()).isEqualTo(now.plusDays(10));

        post.setFeaturedUntil(now.minusDays(1));
        assertThat(post.isBoostedAt(now)).isFalse();
        post.boostFor(7, now);
        assertThat(post.getFeaturedUntil()).isEqualTo(now.plusDays(7));
        assertThat(post.isBoostedAt(now)).isTrue();
    }

    @Test
    @DisplayName("Danh sách công khai xếp tin đang đẩy lên đầu, rồi theo thứ tự cũ (mới đăng trước); hết hạn đẩy thì về chỗ cũ")
    void publicListingRanksBoostedPostsFirst() throws Exception {
        Partner org = liteOrg(true, "VN");
        String token = "rk" + uid();
        JobPost older = jobPostRepository.findById(jobPosts.submitJobPost(draft(org, "Gia sư " + token + " cũ").getId(), org.getId()).id()).orElseThrow();
        JobPost newer = jobPostRepository.findById(jobPosts.submitJobPost(draft(org, "Gia sư " + token + " mới").getId(), org.getId()).id()).orElseThrow();
        older.setPublishedAt(LocalDateTime.now().minusDays(2));
        jobPostRepository.save(older);

        assertThat(publicSlugs(token)).containsExactly(newer.getSlug(), older.getSlug());

        fund(org, 200);
        jobPosts.boostJobPost(older.getId(), org.getId());
        assertThat(publicSlugs(token)).containsExactly(older.getSlug(), newer.getSlug());

        older.setFeaturedUntil(LocalDateTime.now().minusMinutes(1));
        jobPostRepository.save(older);
        assertThat(publicSlugs(token)).containsExactly(newer.getSlug(), older.getSlug());
    }

    private List<String> publicSlugs(String keyword) throws Exception {
        MvcResult res = mockMvc.perform(get("/api/public/job-posts").param("country", "VN").param("keyword", keyword)).andReturn();
        assertThat(res.getResponse().getStatus()).isEqualTo(200);
        return JsonPath.read(body(res), "$.content[*].slug");
    }

    // ───────────────────────────── nạp Credits ─────────────────────────────

    @Test
    @DisplayName("Nạp ngoài khoảng 200–10.000 Credits bị từ chối kèm minCredits/maxCredits; không tạo đơn")
    void topUpRangeIsValidated() throws Exception {
        Partner org = liteOrg(false, "VN");
        for (int credits : new int[]{199, 10_001, 0, -5}) {
            MvcResult res = mockMvc.perform(post("/api/talent/employer/wallet/top-up").header("Authorization", employerBearer(org))
                    .contentType("application/json").content("{\"credits\":" + credits + "}")).andReturn();
            assertThat(res.getResponse().getStatus()).isEqualTo(400);
            assertThat((String) JsonPath.read(body(res), "$.errorCode")).isEqualTo("TALENT_WALLET_AMOUNT_OUT_OF_RANGE");
            assertThat((Integer) JsonPath.read(body(res), "$.minCredits")).isEqualTo(200);
            assertThat((Integer) JsonPath.read(body(res), "$.maxCredits")).isEqualTo(10_000);
        }
        MvcResult missing = mockMvc.perform(post("/api/talent/employer/wallet/top-up").header("Authorization", employerBearer(org))
                .contentType("application/json").content("{}")).andReturn();
        assertThat(missing.getResponse().getStatus()).isEqualTo(400);
        verify(vnpay, never()).createCheckout(any());
    }

    @Test
    @DisplayName("Cờ ví tắt: không nhận tiền nạp (TALENT_WALLET_LEGAL_HOLD)")
    void topUpIsRefusedWhenWalletFlagIsOff() throws Exception {
        Partner org = liteOrg(false, "VN");
        ReflectionTestUtils.setField(policy, "enabled", false);

        MvcResult res = mockMvc.perform(post("/api/talent/employer/wallet/top-up").header("Authorization", employerBearer(org))
                .contentType("application/json").content("{\"credits\":200}")).andReturn();

        assertThat((String) JsonPath.read(body(res), "$.errorCode")).isEqualTo("TALENT_WALLET_LEGAL_HOLD");
    }

    @Test
    @DisplayName("VN: nạp 200 Credits = 200.000đ qua VNPAY, quay về talent.moovpark.com/employer/wallet; sau thanh toán có lô 12 tháng")
    void vietnamTopUpCreatesALotAfterPayment() throws Exception {
        Partner org = liteOrg(false, "VN");

        MvcResult res = mockMvc.perform(post("/api/talent/employer/wallet/top-up").header("Authorization", employerBearer(org))
                .contentType("application/json").content("{\"credits\":200}")).andReturn();

        assertThat(res.getResponse().getStatus()).isEqualTo(200);
        assertThat((String) JsonPath.read(body(res), "$.checkoutUrl")).isEqualTo("https://vnpay.test/pay");
        ArgumentCaptor<PaymentInitRequest> init = ArgumentCaptor.forClass(PaymentInitRequest.class);
        verify(vnpay).createCheckout(init.capture());
        assertThat(init.getValue().amount()).isEqualTo(200_000);
        assertThat(init.getValue().currency()).isEqualTo("VND");
        assertThat(init.getValue().returnUrl()).isEqualTo("https://talent.moovpark.com/employer/wallet?topup=success");
        assertThat(init.getValue().cancelUrl()).isEqualTo("https://talent.moovpark.com/employer/wallet?topup=failed");
        assertThat(balanceMinor(org)).isZero(); // tiền chưa về thì Credits chưa vào

        String orderId = JsonPath.read(body(res), "$.orderId");
        subscriptions.applyPaidInvoice(orderId, "TX-" + uid());
        subscriptions.applyPaidInvoice(orderId, "TX-" + uid()); // webhook về hai lần

        assertThat(balanceMinor(org)).isEqualTo(200_000);
        List<TalentWalletLot> lots = lotRepository.findAll().stream()
                .filter(l -> l.getWalletId().equals(walletRepository.findByRootPartnerId(org.getId()).orElseThrow().getId())).toList();
        assertThat(lots).hasSize(1);
        assertThat(lots.get(0).getRemainingMinor()).isEqualTo(200_000);
        LocalDateTime now = LocalDateTime.now();
        assertThat(lots.get(0).getExpiresAt()).isBetween(now.plusMonths(12).minusMinutes(1), now.plusMonths(12).plusMinutes(1));

        MvcResult view = mockMvc.perform(get("/api/talent/employer/wallet").header("Authorization", employerBearer(org))).andReturn();
        assertThat((Integer) JsonPath.read(body(view), "$.creditsBalance")).isEqualTo(200);
    }

    @Test
    @DisplayName("Quốc tế: 200 Credits = 1.000 cent (10 USD) qua PayPal, ví USD")
    void internationalTopUpUsesPayPalAndUsd() throws Exception {
        Partner org = liteOrg(false, "US");

        MvcResult res = mockMvc.perform(post("/api/talent/employer/wallet/top-up").header("Authorization", employerBearer(org))
                .contentType("application/json").content("{\"credits\":200}")).andReturn();

        assertThat(res.getResponse().getStatus()).isEqualTo(200);
        assertThat((String) JsonPath.read(body(res), "$.provider")).isEqualToIgnoringCase("paypal");
        ArgumentCaptor<PaymentInitRequest> init = ArgumentCaptor.forClass(PaymentInitRequest.class);
        verify(paypal).createCheckout(init.capture());
        assertThat(init.getValue().amount()).isEqualTo(1_000);
        assertThat(init.getValue().currency()).isEqualTo("USD");
        assertThat(init.getValue().returnUrl()).startsWith("https://talent.moovpark.com/employer/wallet");

        subscriptions.applyPaidInvoice(JsonPath.read(body(res), "$.orderId"), "PP-" + uid());
        assertThat(balanceMinor(org)).isEqualTo(1_000);
        assertThat(wallets.snapshot(org.getId()).creditsBalance()).isEqualTo(new BigDecimal("200"));
    }

    // ───────────────────────────── API ví ─────────────────────────────

    @Test
    @DisplayName("GET /wallet: số dư Credits, sắp hết hạn, bảng giá, khoảng nạp; ledger có dấu, type/reason và hạn của dòng nạp")
    void walletAndLedgerEndpoints() throws Exception {
        Partner org = liteOrg(true, "VN");
        JobPost post = draft(org);
        jobPosts.submitJobPost(post.getId(), org.getId());
        fund(org, 300);
        var wallet = walletRepository.findByRootPartnerId(org.getId()).orElseThrow();
        // Lô sắp hết hạn trong 10 ngày.
        TalentWalletLot lot = lotRepository.findAll().stream().filter(l -> l.getWalletId().equals(wallet.getId())).findFirst().orElseThrow();
        lot.setExpiresAt(LocalDateTime.now().plusDays(10));
        lotRepository.save(lot);
        jobPosts.boostJobPost(post.getId(), org.getId());

        MvcResult view = mockMvc.perform(get("/api/talent/employer/wallet").header("Authorization", employerBearer(org))).andReturn();
        assertThat(view.getResponse().getStatus()).isEqualTo(200);
        String json = body(view);
        assertThat((Boolean) JsonPath.read(json, "$.enabled")).isTrue();
        assertThat((Integer) JsonPath.read(json, "$.creditsBalance")).isEqualTo(200);
        assertThat((Integer) JsonPath.read(json, "$.expiringSoon.credits")).isEqualTo(200);
        assertThat((String) JsonPath.read(json, "$.expiringSoon.expiresAt")).isNotBlank();
        assertThat((Integer) JsonPath.read(json, "$.prices.extraPost")).isEqualTo(50);
        assertThat((Integer) JsonPath.read(json, "$.prices.boost7d")).isEqualTo(100);
        assertThat((Integer) JsonPath.read(json, "$.prices.unlockContact")).isEqualTo(20);
        assertThat((Integer) JsonPath.read(json, "$.topUp.minCredits")).isEqualTo(200);
        assertThat((Integer) JsonPath.read(json, "$.topUp.maxCredits")).isEqualTo(10_000);

        MvcResult ledger = mockMvc.perform(get("/api/talent/employer/wallet/ledger?page=0&size=10")
                .header("Authorization", employerBearer(org))).andReturn();
        assertThat(ledger.getResponse().getStatus()).isEqualTo(200);
        String rows = body(ledger);
        assertThat((List<?>) JsonPath.read(rows, "$.content")).hasSize(2);
        assertThat((String) JsonPath.read(rows, "$.content[0].type")).isEqualTo("CHARGE");
        assertThat((String) JsonPath.read(rows, "$.content[0].reason")).isEqualTo("BOOST");
        assertThat((Integer) JsonPath.read(rows, "$.content[0].credits")).isEqualTo(-100);
        assertThat((Object) JsonPath.read(rows, "$.content[0].expiresAt")).isNull();
        assertThat((String) JsonPath.read(rows, "$.content[1].type")).isEqualTo("TOPUP");
        assertThat((String) JsonPath.read(rows, "$.content[1].reason")).isEqualTo("TOPUP");
        assertThat((Integer) JsonPath.read(rows, "$.content[1].credits")).isEqualTo(300);
        assertThat((String) JsonPath.read(rows, "$.content[1].expiresAt")).isNotBlank();
    }

    @Test
    @DisplayName("Ví mới chưa nạp: số dư 0, không có Credits sắp hết hạn, sổ rỗng")
    void emptyWallet() throws Exception {
        Partner org = liteOrg(false, "VN");
        MvcResult view = mockMvc.perform(get("/api/talent/employer/wallet").header("Authorization", employerBearer(org))).andReturn();
        assertThat((Integer) JsonPath.read(body(view), "$.creditsBalance")).isZero();
        assertThat((Object) JsonPath.read(body(view), "$.expiringSoon")).isNull();
        MvcResult ledger = mockMvc.perform(get("/api/talent/employer/wallet/ledger").header("Authorization", employerBearer(org))).andReturn();
        assertThat((List<?>) JsonPath.read(body(ledger), "$.content")).isEmpty();
    }

    @Test
    @DisplayName("Token ứng viên TALENT, token MoovOS (chủ trung tâm) và không token đều bị 401 ở /wallet*")
    void walletRoutesRejectOtherTokens() throws Exception {
        Partner org = liteOrg(false, "VN");
        TalentProfile profile = profileRepository.save(TalentProfile.builder()
                .email("cand-" + uid() + "@test.local").fullName("Ứng viên " + uid()).phone("0912345678").build());
        String talent = "Bearer " + jwtService.generateTokenForSubject(profile.getEmail(),
                Map.of("role", "TALENT", "userType", "TALENT", "profileId", profile.getId(), "email", profile.getEmail()));
        String moovos = bearer(ownerUserOf(rootCenter("MC" + uid())));

        for (String path : new String[]{"/api/talent/employer/wallet", "/api/talent/employer/wallet/ledger"}) {
            assertThat(mockMvc.perform(get(path).header("Authorization", talent)).andReturn().getResponse().getStatus()).isEqualTo(401);
            assertThat(mockMvc.perform(get(path).header("Authorization", moovos)).andReturn().getResponse().getStatus()).isEqualTo(401);
            assertThat(mockMvc.perform(get(path)).andReturn().getResponse().getStatus()).isEqualTo(401);
            assertThat(mockMvc.perform(get(path).header("Authorization", employerBearer(org))).andReturn().getResponse().getStatus()).isEqualTo(200);
        }
        for (String token : new String[]{talent, moovos}) {
            assertThat(mockMvc.perform(post("/api/talent/employer/wallet/top-up").header("Authorization", token)
                    .contentType("application/json").content("{\"credits\":200}")).andReturn().getResponse().getStatus()).isEqualTo(401);
            assertThat(mockMvc.perform(post("/api/talent/employer/job-posts/1/boost").header("Authorization", token))
                    .andReturn().getResponse().getStatus()).isEqualTo(401);
        }
        // Token Lite không dùng được ví MoovOS của trung tâm.
        assertThat(mockMvc.perform(get("/api/partner/talent-wallet").header("Authorization", employerBearer(org)))
                .andReturn().getResponse().getStatus()).isEqualTo(401);
    }

    // ───────────────────────────── email nhắc nạp ─────────────────────────────

    @Test
    @DisplayName("Email nhắc số dư thấp của Lite nói Credits (vi), gửi tới email của tổ chức")
    void lowBalanceEmailSpeaksCreditsForLite() {
        Partner org = liteOrg(false, "VN");
        wallets.getOrCreate(org.getId());

        lowBalanceJob.remind();

        verify(emailService, timeout(2000)).sendEmail(eq(org.getEmail()), contains("Moov Credits"), contains("Moov Credits"));
        assertThat(walletRepository.findByRootPartnerId(org.getId()).orElseThrow().getLowBalanceNotifiedAt()).isNotNull();
    }
}
