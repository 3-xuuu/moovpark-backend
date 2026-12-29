package com.moovpark.moovparkbackend.security;

import com.jayway.jsonpath.JsonPath;
import com.moovpark.moovparkbackend.models.InvoiceSubscription;
import com.moovpark.moovparkbackend.models.JobCategory;
import com.moovpark.moovparkbackend.models.JobPost;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.TalentEmployerMember;
import com.moovpark.moovparkbackend.models.enums.BillingPeriod;
import com.moovpark.moovparkbackend.models.enums.EmploymentType;
import com.moovpark.moovparkbackend.models.enums.JobCategoryTrack;
import com.moovpark.moovparkbackend.models.enums.JobPostStatus;
import com.moovpark.moovparkbackend.models.enums.PartnerStatus;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.enums.TalentOrgType;
import com.moovpark.moovparkbackend.models.enums.TenantKind;
import com.moovpark.moovparkbackend.repositories.InvoiceSubscriptionRepository;
import com.moovpark.moovparkbackend.repositories.JobPostRepository;
import com.moovpark.moovparkbackend.repositories.TalentEmployerMemberRepository;
import com.moovpark.moovparkbackend.services.EmailService;
import com.moovpark.moovparkbackend.services.FlexibleAddonService;
import com.moovpark.moovparkbackend.services.GoogleIndexingService;
import com.moovpark.moovparkbackend.services.JobPostExpiryJob;
import com.moovpark.moovparkbackend.services.JobPostService;
import com.moovpark.moovparkbackend.services.talent.TalentHomeSlotJob;
import com.moovpark.moovparkbackend.services.talent.TalentHomeSlotService;
import com.moovpark.moovparkbackend.repositories.TalentHomeSlotRepository;
import com.moovpark.moovparkbackend.services.talentwallet.TalentWalletPolicy;
import com.moovpark.moovparkbackend.services.talentwallet.TalentWalletService;
import com.moovpark.moovparkbackend.utils.IdentityBlindIndex;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * Vòng đời tin Talent (docs/TALENT_HOT_JOBS_REVIEW.md P0): hạn mặc định 30 ngày và trần 60 ngày, job nhắc + tự đóng, Đẩy top không
 * bán cho tin sắp hết hạn và không xếp hạng tin đã hết hạn, Lite chỉ có 1 tin Gấp miễn phí.
 */
class TalentJobLifecycleIT extends RoleAuditTestSupport {

    @MockBean FlexibleAddonService flexibleAddonService;
    @MockBean GoogleIndexingService indexing;

    @Autowired TalentWalletService wallets;
    @Autowired TalentWalletPolicy policy;
    @Autowired JobPostService jobPosts;
    @Autowired JobPostRepository jobPostRepository;
    @Autowired JobPostExpiryJob expiryJob;
    @Autowired TalentHomeSlotService homeSlots;
    @Autowired TalentHomeSlotJob homeSlotJob;
    @Autowired TalentHomeSlotRepository homeSlotRepository;
    @Autowired TalentEmployerMemberRepository memberRepository;
    @Autowired InvoiceSubscriptionRepository invoiceRepository;

    @BeforeEach
    void enable() {
        ReflectionTestUtils.setField(policy, "enabled", true);
    }

    @AfterEach
    void disable() {
        ReflectionTestUtils.setField(policy, "enabled", false);
    }

    // ───────────────────────────── fixtures ─────────────────────────────

    private Partner liteOrg() {
        String email = "life-" + uid() + "@test.local";
        Partner org = partnerRepository.save(Partner.builder()
                .name("Lite " + uid()).type(PartnerType.CENTER).tenantKind(TenantKind.TALENT_LITE)
                .orgType(TalentOrgType.CENTER).status(PartnerStatus.ACTIVATE).email(email).slug("life-" + uid())
                .country("VN").verifiedAt(LocalDateTime.now()).build());
        memberRepository.save(TalentEmployerMember.builder().partnerId(org.getId()).email(email)
                .emailHash(IdentityBlindIndex.hashOf(email)).build());
        return org;
    }

    private String bearer(Partner org) {
        return "Bearer " + jwtService.generateTokenForSubject(TalentEmployerPrincipal.subjectOf(org.getEmail()),
                Map.of("role", "TALENT_EMPLOYER", "partnerId", org.getId(), "email", org.getEmail()));
    }

    private JobPost draft(Partner org, String title) {
        JobCategory cat = jobCategoryRepository.save(JobCategory.builder()
                .groupCode("TEACHING").code("LC-" + uid()).slug("lc-" + uid()).name("Tutor " + uid())
                .track(JobCategoryTrack.TEACHER).needsSystemAccount(true).isActive(true).build());
        return jobPostRepository.save(JobPost.builder()
                .partnerId(org.getId()).jobCategoryId(cat.getId()).title(title).slug("life-job-" + uid())
                .employmentType(EmploymentType.PART_TIME).country("VN")
                .description("Dạy kèm Toán lớp 9 tại nhà học sinh, ba buổi mỗi tuần, mã lớp " + uid() + " " + uid())
                .status(JobPostStatus.DRAFT).build());
    }

    private JobPost published(Partner org, String title) {
        return jobPostRepository.findById(jobPosts.submitJobPost(draft(org, title).getId(), org.getId()).id()).orElseThrow();
    }

    private void fund(Partner org, long credits) {
        wallets.creditTopUp(invoiceRepository.save(InvoiceSubscription.builder()
                .partnerId(org.getId()).orderId("TWL-" + uid()).email(org.getEmail()).fullName(org.getName())
                .totalAmount(BigDecimal.valueOf(credits * 1_000)).currency("VND")
                .planName("TALENT_WALLET_" + credits * 1_000).billingPeriod(BillingPeriod.MONTHLY).purchaseType("TALENT_WALLET")
                .paymentStatus("PENDING").createdAt(LocalDateTime.now()).talentRenewalTermsAccepted(true)
                .talentTermsVersion("2026-10-22").build()));
    }

    private void setExpiry(JobPost post, LocalDateTime expiresAt) {
        post.setExpiresAt(expiresAt);
        jobPostRepository.save(post);
    }

    private MvcResult update(Partner org, JobPost post, String json) throws Exception {
        return mockMvc.perform(put("/api/talent/employer/job-posts/" + post.getId())
                .header("Authorization", bearer(org)).contentType("application/json").content(json)).andReturn();
    }

    private List<String> publicSlugs(String keyword, boolean activeOnly) throws Exception {
        MvcResult res = mockMvc.perform(get("/api/public/job-posts").param("country", "VN").param("keyword", keyword)
                .param("activeOnly", String.valueOf(activeOnly))).andReturn();
        assertThat(res.getResponse().getStatus()).isEqualTo(200);
        return JsonPath.read(body(res), "$.content[*].slug");
    }

    // ───────────────────────────── hạn tin ─────────────────────────────

    @Test
    @DisplayName("Đăng tin để trống hạn: hạn mặc định = 30 ngày kể từ lúc đăng, hết ngày")
    void defaultExpiryIs30Days() {
        JobPost post = published(liteOrg(), "Gia sư " + uid());
        assertThat(post.getExpiresAt()).isEqualTo(LocalDate.now().plusDays(30).atTime(23, 59, 59));
    }

    @Test
    @DisplayName("Đặt hoặc gia hạn quá 60 ngày bị từ chối; đúng 60 ngày thì được và xoá dấu đã nhắc")
    void expiryCappedAt60Days() throws Exception {
        Partner org = liteOrg();
        JobPost post = published(org, "Gia sư " + uid());
        post.setExpiryRemindedAt(LocalDateTime.now());
        jobPostRepository.save(post);

        MvcResult tooFar = update(org, post, "{\"expiresOn\":\"" + LocalDate.now().plusDays(61) + "\"}");
        assertThat(tooFar.getResponse().getStatus()).isEqualTo(400);
        assertThat((String) JsonPath.read(body(tooFar), "$.errorCode")).isEqualTo("TALENT_EXPIRY_TOO_FAR");

        MvcResult ok = update(org, post, "{\"expiresOn\":\"" + LocalDate.now().plusDays(60) + "\"}");
        assertThat(ok.getResponse().getStatus()).isEqualTo(200);
        JobPost saved = jobPostRepository.findById(post.getId()).orElseThrow();
        assertThat(saved.getExpiresAt()).isEqualTo(LocalDate.now().plusDays(60).atTime(23, 59, 59));
        assertThat(saved.getExpiryRemindedAt()).isNull();
    }

    @Test
    @DisplayName("Job hạn tin: nhắc tin sắp hết hạn một lần, đóng tin quá hạn và báo Google, bỏ qua tin còn xa")
    void expiryJobRemindsAndCloses() {
        Partner org = liteOrg();
        JobPost soon = published(org, "Gia sư " + uid());
        JobPost overdue = published(org, "Gia sư " + uid());
        JobPost far = published(org, "Gia sư " + uid());
        setExpiry(soon, LocalDateTime.now().plusDays(2));
        setExpiry(overdue, LocalDateTime.now().minusHours(1));

        expiryJob.run();

        assertThat(jobPostRepository.findById(overdue.getId()).orElseThrow().getStatus()).isEqualTo(JobPostStatus.CLOSED);
        assertThat(jobPostRepository.findById(soon.getId()).orElseThrow().getStatus()).isEqualTo(JobPostStatus.PUBLISHED);
        assertThat(jobPostRepository.findById(soon.getId()).orElseThrow().getExpiryRemindedAt()).isNotNull();
        assertThat(jobPostRepository.findById(far.getId()).orElseThrow().getExpiryRemindedAt()).isNull();
        verify(emailService).sendEmail(eq(org.getEmail()), contains("expire"), contains(soon.getTitle()));
        verify(indexing).notifyUrlDeleted(contains(overdue.getSlug()));

        // Chạy lại: không nhắc lần hai.
        expiryJob.run();
        verify(emailService, times(1)).sendEmail(eq(org.getEmail()), any(), any());
    }

    @Test
    @DisplayName("Đăng lại tin đã hết hạn (bị tự đóng) nhận hạn mới, không bị đóng lại ngay")
    void republishingAnExpiredPostGetsFreshExpiry() {
        JobPost post = published(liteOrg(), "Gia sư " + uid());
        setExpiry(post, LocalDateTime.now().minusHours(1));
        post.close();
        jobPostRepository.save(post);

        post.publish();

        assertThat(post.getExpiresAt()).isEqualTo(LocalDate.now().plusDays(30).atTime(23, 59, 59));
        assertThat(post.isExpiredAt(LocalDateTime.now())).isFalse();
    }

    // ───────────────────────────── Đẩy top ─────────────────────────────

    @Test
    @DisplayName("Không bán Đẩy top cho tin còn dưới 24 giờ: không trừ Credits")
    void boostRefusedForExpiringPost() throws Exception {
        Partner org = liteOrg();
        JobPost post = published(org, "Gia sư " + uid());
        setExpiry(post, LocalDateTime.now().plusHours(5));
        fund(org, 200);

        MvcResult res = mockMvc.perform(post("/api/talent/employer/job-posts/" + post.getId() + "/boost")
                .header("Authorization", bearer(org))).andReturn();

        assertThat(res.getResponse().getStatus()).isEqualTo(400);
        assertThat((String) JsonPath.read(body(res), "$.errorCode")).isEqualTo("TALENT_BOOST_EXPIRING");
        assertThat(jobPostRepository.findById(post.getId()).orElseThrow().getFeaturedUntil()).isNull();
    }

    @Test
    @DisplayName("Đẩy tin sắp hết hạn trong vòng 7 ngày: kéo hạn tới hết kỳ đẩy")
    void boostExtendsExpiryToCoverTheBoostPeriod() {
        Partner org = liteOrg();
        JobPost post = published(org, "Gia sư " + uid());
        setExpiry(post, LocalDateTime.now().plusDays(3));
        fund(org, 200);

        jobPosts.boostJobPost(post.getId(), org.getId());

        JobPost saved = jobPostRepository.findById(post.getId()).orElseThrow();
        assertThat(saved.getExpiresAt()).isAfterOrEqualTo(saved.getFeaturedUntil());
    }

    @Test
    @DisplayName("Tin đã đẩy nhưng hết hạn không còn đứng đầu, và activeOnly bỏ hẳn tin hết hạn")
    void expiredBoostedPostLosesRankAndActiveOnlyHidesIt() throws Exception {
        Partner org = liteOrg();
        String token = "ex" + uid();
        JobPost boosted = published(org, "Gia sư " + token + " đẩy");
        JobPost newer = published(org, "Gia sư " + token + " mới");
        boosted.setPublishedAt(LocalDateTime.now().minusDays(2));
        jobPostRepository.save(boosted);
        fund(org, 200);
        jobPosts.boostJobPost(boosted.getId(), org.getId());
        assertThat(publicSlugs(token, false)).containsExactly(boosted.getSlug(), newer.getSlug());

        setExpiry(jobPostRepository.findById(boosted.getId()).orElseThrow(), LocalDateTime.now().minusMinutes(1));

        assertThat(publicSlugs(token, false)).containsExactly(newer.getSlug(), boosted.getSlug());
        assertThat(publicSlugs(token, true)).containsExactly(newer.getSlug());
    }

    // ───────────────────────────── Gấp cho Lite ─────────────────────────────

    @Test
    @DisplayName("Lite: 1 tin Gấp miễn phí. Bật Gấp trên tin thứ hai, hoặc gửi tin Gấp thứ hai, đều bị chặn; tắt tin kia thì được")
    void liteHasOneFreeUrgentPost() throws Exception {
        Partner org = liteOrg();
        JobPost first = published(org, "Gia sư " + uid());
        JobPost second = published(org, "Gia sư " + uid());

        assertThat(update(org, first, "{\"urgent\":true}").getResponse().getStatus()).isEqualTo(200);
        MvcResult blocked = update(org, second, "{\"urgent\":true}");
        assertThat(blocked.getResponse().getStatus()).isEqualTo(400);
        assertThat((String) JsonPath.read(body(blocked), "$.errorCode")).isEqualTo("TALENT_LITE_URGENT_LIMIT");

        JobPost urgentDraft = draft(org, "Gia sư " + uid());
        urgentDraft.setUrgent(true);
        jobPostRepository.save(urgentDraft);
        MvcResult submit = mockMvc.perform(post("/api/talent/employer/job-posts/" + urgentDraft.getId() + "/submit")
                .header("Authorization", bearer(org))).andReturn();
        assertThat((String) JsonPath.read(body(submit), "$.errorCode")).isEqualTo("TALENT_LITE_URGENT_LIMIT");

        assertThat(update(org, first, "{\"urgent\":false}").getResponse().getStatus()).isEqualTo(200);
        assertThat(update(org, second, "{\"urgent\":true}").getResponse().getStatus()).isEqualTo(200);
        verify(emailService, never()).sendEmail(any(), any(), any());
    }

    // ───────────────────────────── trang chủ ─────────────────────────────

    @Test
    @DisplayName("Trang chủ: khối nổi bật chỉ có tin đang chiếm suất, khối mới có tin còn lại; tin hết hạn không xuất hiện")
    void homeSplitsFeaturedAndLatest() throws Exception {
        Partner org = liteOrg();
        String token = "hm" + uid();
        JobPost boosted = published(org, "Gia sư " + token + " đẩy");
        JobPost plain = published(org, "Gia sư " + token + " thường");
        JobPost expired = published(org, "Gia sư " + token + " hết hạn");
        fund(org, 400);
        homeSlots.buy(boosted.getId(), org.getId());
        setExpiry(expired, LocalDateTime.now().minusMinutes(1));

        MvcResult res = mockMvc.perform(get("/api/public/job-posts/home-jobs").param("featured", "24").param("latest", "24")).andReturn();

        assertThat(res.getResponse().getStatus()).isEqualTo(200);
        List<String> featured = JsonPath.read(body(res), "$.featured[*].slug");
        List<String> latest = JsonPath.read(body(res), "$.latest[*].slug");
        assertThat(featured).contains(boosted.getSlug()).doesNotContain(plain.getSlug(), expired.getSlug());
        assertThat(latest).contains(plain.getSlug()).doesNotContain(boosted.getSlug(), expired.getSlug());
    }

    // ───────────────────────────── /jobs trộn tin đẩy ─────────────────────────────

    @Test
    @DisplayName("/jobs: mỗi trang tối đa 30% tin đẩy, phân trang không trùng không sót, tin tự nhiên vẫn ở trang 1")
    void jobsListingMixesBoostedPostsPerPage() throws Exception {
        Partner org = liteOrg();
        String token = "mx" + uid();
        // 12 tin tự nhiên + 5 tin đẩy (org Lite chỉ cần ví đủ tiền; tin thứ 4 trở đi cần xác nhận phí nên tạo thẳng PUBLISHED).
        java.util.Set<String> boostedSlugs = new java.util.HashSet<>();
        java.util.Set<String> all = new java.util.HashSet<>();
        for (int i = 0; i < 17; i++) {
            JobPost post = draft(org, "Gia sư " + token + " " + i);
            post.publish();
            post.setPublishedAt(LocalDateTime.now().minusMinutes(i));
            if (i < 5) {
                post.setFeaturedUntil(LocalDateTime.now().plusDays(3));
                boostedSlugs.add(post.getSlug());
            }
            jobPostRepository.save(post);
            all.add(post.getSlug());
        }

        java.util.List<String> seen = new java.util.ArrayList<>();
        for (int page = 0; page < 2; page++) {
            MvcResult res = mockMvc.perform(get("/api/public/job-posts").param("country", "VN").param("keyword", token)
                    .param("size", "10").param("page", String.valueOf(page))).andReturn();
            assertThat(res.getResponse().getStatus()).isEqualTo(200);
            java.util.List<String> slugs = JsonPath.read(body(res), "$.content[*].slug");
            assertThat(slugs.stream().filter(boostedSlugs::contains).count()).isLessThanOrEqualTo(3);
            if (page == 0) {
                assertThat(slugs).hasSize(10);
                assertThat(slugs.stream().filter(boostedSlugs::contains).count()).isEqualTo(3);
                assertThat((Integer) JsonPath.read(body(res), "$.totalElements")).isEqualTo(17);
            }
            seen.addAll(slugs);
        }
        assertThat(seen).hasSize(17).doesNotHaveDuplicates();
        assertThat(seen).containsExactlyInAnyOrderElementsOf(all);
    }

    // ───────────────────────────── Lên trang chủ ─────────────────────────────

    private long balance(Partner org) {
        return wallets.snapshot(org.getId()).creditsBalance().longValue();
    }

    @Test
    @DisplayName("Mua suất trang chủ: trừ 300 Credits, chạy ngay 7 ngày, đã gồm Đẩy top")
    void buyingAHomeSlotActivatesAndBoosts() {
        Partner org = liteOrg();
        JobPost post = published(org, "Gia sư " + uid());
        fund(org, 500);

        var view = homeSlots.buy(post.getId(), org.getId());

        assertThat(view.status()).isEqualTo("ACTIVE");
        assertThat(view.endsAt()).isAfter(LocalDateTime.now().plusDays(6));
        assertThat(balance(org)).isEqualTo(200);
        assertThat(jobPostRepository.findById(post.getId()).orElseThrow().isBoostedAt(LocalDateTime.now())).isTrue();
        assertThat(homeSlots.activeJobPostIds()).contains(post.getId());
        assertThrows(com.moovpark.moovparkbackend.exceptions.BusinessException.class,
                () -> homeSlots.buy(post.getId(), org.getId()));
    }

    @Test
    @DisplayName("Hết suất thì xếp hàng không trừ tiền; có suất trống thì job cấp theo thứ tự và trừ Credits lúc đó")
    void queueWhenFullAndPromoteWhenFreed() {
        ReflectionTestUtils.setField(homeSlots, "capacity", (int) homeSlotRepository.countByStatusAndEndsAtAfter(
                com.moovpark.moovparkbackend.models.enums.TalentHomeSlotStatus.ACTIVE, LocalDateTime.now()) + 1);
        try {
            Partner first = liteOrg();
            Partner second = liteOrg();
            JobPost p1 = published(first, "Gia sư " + uid());
            JobPost p2 = published(second, "Gia sư " + uid());
            fund(first, 300);
            fund(second, 300);

            assertThat(homeSlots.buy(p1.getId(), first.getId()).status()).isEqualTo("ACTIVE");
            var waiting = homeSlots.buy(p2.getId(), second.getId());
            assertThat(waiting.status()).isEqualTo("WAITING");
            assertThat(waiting.queuePosition()).isEqualTo(1);
            assertThat(balance(second)).isEqualTo(300);

            // Chưa có suất trống: job không cấp.
            homeSlotJob.promoteWaiting();
            assertThat(homeSlots.overview(second.getId()).mine().get(0).status()).isEqualTo("WAITING");

            // Suất đầu hết hạn: job cấp cho người chờ và trừ tiền lúc này.
            var slot1 = homeSlotRepository.findFirstByJobPostIdAndStatusIn(p1.getId(),
                    java.util.Set.of(com.moovpark.moovparkbackend.models.enums.TalentHomeSlotStatus.ACTIVE)).orElseThrow();
            slot1.setEndsAt(LocalDateTime.now().minusMinutes(1));
            homeSlotRepository.save(slot1);
            homeSlotJob.run();

            assertThat(homeSlots.overview(second.getId()).mine().get(0).status()).isEqualTo("ACTIVE");
            assertThat(balance(second)).isZero();
            assertThat(homeSlots.activeJobPostIds()).contains(p2.getId()).doesNotContain(p1.getId());
            // Người xếp hàng được báo bằng email khi tới lượt (listener AFTER_COMMIT + @Async nên chờ tối đa vài giây).
            verify(emailService, org.mockito.Mockito.timeout(5000)).sendEmail(eq(second.getEmail()), contains("homepage"), any());
        } finally {
            ReflectionTestUtils.setField(homeSlots, "capacity", 24);
        }
    }

    @Test
    @DisplayName("Xếp hàng khi thiếu Credits bị từ chối; tới lượt mà hết tiền thì bị bỏ khỏi hàng; huỷ suất chờ được")
    void queueRulesAboutMoney() {
        ReflectionTestUtils.setField(homeSlots, "capacity", (int) homeSlotRepository.countByStatusAndEndsAtAfter(
                com.moovpark.moovparkbackend.models.enums.TalentHomeSlotStatus.ACTIVE, LocalDateTime.now()));
        try {
            Partner poor = liteOrg();
            JobPost post = published(poor, "Gia sư " + uid());
            var ex = assertThrows(com.moovpark.moovparkbackend.exceptions.BusinessException.class,
                    () -> homeSlots.buy(post.getId(), poor.getId()));
            assertThat(ex.getErrorCode()).isEqualTo("TALENT_WALLET_INSUFFICIENT");

            fund(poor, 300);
            assertThat(homeSlots.buy(post.getId(), poor.getId()).status()).isEqualTo("WAITING");
            homeSlots.cancelWaiting(post.getId(), poor.getId());
            assertThat(homeSlots.overview(poor.getId()).mine()).isEmpty();
            assertThat(balance(poor)).isEqualTo(300);
        } finally {
            ReflectionTestUtils.setField(homeSlots, "capacity", 24);
        }
    }

    @Test
    @DisplayName("Mỗi đơn vị tối đa 2 suất cùng lúc")
    void perEmployerLimit() {
        Partner org = liteOrg();
        fund(org, 900);
        homeSlots.buy(published(org, "Gia sư " + uid()).getId(), org.getId());
        homeSlots.buy(published(org, "Gia sư " + uid()).getId(), org.getId());
        JobPost third = published(org, "Gia sư " + uid());
        var ex = assertThrows(com.moovpark.moovparkbackend.exceptions.BusinessException.class,
                () -> homeSlots.buy(third.getId(), org.getId()));
        assertThat(ex.getErrorCode()).isEqualTo("TALENT_HOME_SLOT_LIMIT");
    }

    @Test
    @DisplayName("Đóng tin trả suất trang chủ về kho; tin có suất mà không lọt khối nổi bật vẫn hiện ở khối mới; không bán Đẩy top cho tin đã có suất")
    void closingReleasesSlotAndLatestKeepsUnpicked() throws Exception {
        Partner org = liteOrg();
        JobPost post = published(org, "Gia sư " + uid());
        fund(org, 700);
        homeSlots.buy(post.getId(), org.getId());
        var ex = assertThrows(com.moovpark.moovparkbackend.exceptions.BusinessException.class,
                () -> jobPosts.boostJobPost(post.getId(), org.getId()));
        assertThat(ex.getErrorCode()).isEqualTo("TALENT_BOOST_HAS_HOME_SLOT");

        // featured=0: tin có suất không bị mất khỏi trang chủ, nằm ở khối mới.
        MvcResult none = mockMvc.perform(get("/api/public/job-posts/home-jobs").param("featured", "0").param("latest", "24")).andReturn();
        assertThat((List<String>) JsonPath.read(body(none), "$.latest[*].slug")).contains(post.getSlug());

        jobPosts.closeJobPost(post.getId(), org.getId());
        homeSlotJob.run();
        assertThat(homeSlots.activeJobPostIds()).doesNotContain(post.getId());
        assertThat(homeSlots.overview(org.getId()).mine()).isEmpty();
    }

    @Test
    @DisplayName("Tin đang chờ suất bị đóng: bỏ khỏi hàng, không trừ tiền, và có email báo")
    void closingAWaitingPostEmailsTheEmployer() {
        ReflectionTestUtils.setField(homeSlots, "capacity", (int) homeSlotRepository.countByStatusAndEndsAtAfter(
                com.moovpark.moovparkbackend.models.enums.TalentHomeSlotStatus.ACTIVE, LocalDateTime.now()));
        try {
            Partner org = liteOrg();
            JobPost post = published(org, "Gia sư " + uid());
            fund(org, 300);
            assertThat(homeSlots.buy(post.getId(), org.getId()).status()).isEqualTo("WAITING");

            jobPosts.closeJobPost(post.getId(), org.getId());
            homeSlotJob.run();

            assertThat(homeSlots.overview(org.getId()).mine()).isEmpty();
            assertThat(balance(org)).isEqualTo(300);
            verify(emailService, timeout(5000)).sendEmail(eq(org.getEmail()), contains("no longer live"), any());
        } finally {
            ReflectionTestUtils.setField(homeSlots, "capacity", 24);
        }
    }

    @Test
    @DisplayName("Trang chi tiết có cờ featured để web vẽ nhãn HOT, như danh sách")
    void publicDetailCarriesTheHotFlag() throws Exception {
        Partner org = liteOrg();
        JobPost post = published(org, "Gia sư " + uid());
        String url = "/api/public/job-posts/" + post.getSlug();
        assertThat((Boolean) JsonPath.read(body(mockMvc.perform(get(url)).andReturn()), "$.featured")).isFalse();

        fund(org, 100);
        jobPosts.boostJobPost(post.getId(), org.getId());

        assertThat((Boolean) JsonPath.read(body(mockMvc.perform(get(url)).andReturn()), "$.featured")).isTrue();
    }

    // ───────────────────────────── Làm mới tin ─────────────────────────────

    @Test
    @DisplayName("Làm mới tin: trừ 20 Credits, kéo tin cũ lên đầu danh sách tự nhiên; lần hai cùng ngày bị từ chối, không trừ thêm")
    void bumpMovesPostToTopOncePerDay() throws Exception {
        Partner org = liteOrg();
        String token = "bp" + uid();
        JobPost older = published(org, "Gia sư " + token + " cũ");
        JobPost newer = published(org, "Gia sư " + token + " mới");
        older.setPublishedAt(LocalDateTime.now().minusDays(3));
        older.setBumpedAt(LocalDateTime.now().minusDays(3));
        jobPostRepository.save(older);
        fund(org, 100);
        assertThat(publicSlugs(token, false)).containsExactly(newer.getSlug(), older.getSlug());

        jobPosts.bumpJobPost(older.getId(), org.getId());

        assertThat(publicSlugs(token, false)).containsExactly(older.getSlug(), newer.getSlug());
        assertThat(balance(org)).isEqualTo(80);
        var ex = assertThrows(com.moovpark.moovparkbackend.exceptions.BusinessException.class,
                () -> jobPosts.bumpJobPost(older.getId(), org.getId()));
        assertThat(ex.getErrorCode()).isEqualTo("TALENT_BUMP_ALREADY_TODAY");
        assertThat(balance(org)).isEqualTo(80);
    }

    @Test
    @DisplayName("Không bán Làm mới cho tin đang đẩy (thứ hạng không đổi), và republish không tự làm mới")
    void bumpRefusedForBoostedPostAndRepublishKeepsBumpMark() {
        Partner org = liteOrg();
        JobPost post = published(org, "Gia sư " + uid());
        fund(org, 300);
        jobPosts.boostJobPost(post.getId(), org.getId());
        var ex = assertThrows(com.moovpark.moovparkbackend.exceptions.BusinessException.class,
                () -> jobPosts.bumpJobPost(post.getId(), org.getId()));
        assertThat(ex.getErrorCode()).isEqualTo("TALENT_BUMP_NOT_NEEDED");

        JobPost p = jobPostRepository.findById(post.getId()).orElseThrow();
        LocalDateTime mark = LocalDateTime.now().minusDays(5);
        p.setBumpedAt(mark);
        p.publish();
        assertThat(p.getBumpedAt()).isEqualTo(mark);
    }

    // ───────────────────────────── số liệu ─────────────────────────────

    @Test
    @DisplayName("Beacon: cộng lượt hiển thị và bấm theo ngày, bỏ tin lạ / không công khai, chủ tin xem được số liệu của mình")
    void metricsCountImpressionsAndClicks() throws Exception {
        Partner org = liteOrg();
        JobPost live = published(org, "Gia sư " + uid());
        JobPost draft = draft(org, "Gia sư " + uid());
        String json = "{\"events\":[{\"slug\":\"" + live.getSlug() + "\",\"type\":\"IMPRESSION\"},"
                + "{\"slug\":\"" + live.getSlug() + "\",\"type\":\"IMPRESSION\"},"
                + "{\"slug\":\"" + live.getSlug() + "\",\"type\":\"CLICK\"},"
                + "{\"slug\":\"" + draft.getSlug() + "\",\"type\":\"IMPRESSION\"},"
                + "{\"slug\":\"khong-ton-tai\",\"type\":\"CLICK\"}]}";

        MvcResult res = mockMvc.perform(post("/api/public/job-posts/metrics").contentType("application/json").content(json)).andReturn();
        assertThat(res.getResponse().getStatus()).isEqualTo(204);

        MvcResult mine = mockMvc.perform(get("/api/talent/employer/job-posts/metrics").header("Authorization", bearer(org))).andReturn();
        assertThat(mine.getResponse().getStatus()).isEqualTo(200);
        assertThat(JsonPath.<List<Integer>>read(body(mine), "$[?(@.jobPostId==" + live.getId() + ")].impressions")).containsExactly(1);
        assertThat(JsonPath.<List<Integer>>read(body(mine), "$[?(@.jobPostId==" + live.getId() + ")].clicks")).containsExactly(1);
        assertThat((List<Object>) JsonPath.read(body(mine), "$[?(@.jobPostId==" + draft.getId() + ")]")).isEmpty();

        // Payload lạ không làm hỏng: phần tử null, loại sự kiện không biết, slug dài quá đều trả 204 và bị bỏ qua.
        for (String bad : new String[]{"{\"events\":[null]}", "{\"events\":[{\"slug\":\"" + live.getSlug() + "\",\"type\":\"VIEW\"}]}",
                "{}", "{\"events\":[{\"slug\":\"" + "x".repeat(500) + "\",\"type\":\"CLICK\"}]}"}) {
            assertThat(mockMvc.perform(post("/api/public/job-posts/metrics").contentType("application/json").content(bad))
                    .andReturn().getResponse().getStatus()).isEqualTo(204);
        }
        // Lặp một (tin, loại) trong cùng batch chỉ tính một lần.
        mockMvc.perform(post("/api/public/job-posts/metrics").contentType("application/json")
                .content("{\"events\":[{\"slug\":\"" + live.getSlug() + "\",\"type\":\"CLICK\"},{\"slug\":\"" + live.getSlug() + "\",\"type\":\"CLICK\"}]}")).andReturn();
        MvcResult after = mockMvc.perform(get("/api/talent/employer/job-posts/metrics").header("Authorization", bearer(org))).andReturn();
        assertThat(JsonPath.<List<Integer>>read(body(after), "$[?(@.jobPostId==" + live.getId() + ")].clicks")).containsExactly(2);

        // Tổ chức khác không thấy số liệu của tin này.
        Partner other = liteOrg();
        MvcResult theirs = mockMvc.perform(get("/api/talent/employer/job-posts/metrics").header("Authorization", bearer(other))).andReturn();
        assertThat((List<Object>) JsonPath.read(body(theirs), "$[?(@.jobPostId==" + live.getId() + ")]")).isEmpty();
    }

    // ───────────────────────────── Nhà tuyển dụng nổi bật ─────────────────────────────

    @Test
    @DisplayName("Nhà tuyển dụng nổi bật: đơn vị đã xác minh xếp trước chưa xác minh, mỗi đơn vị một lần, tôn trọng limit")
    void featuredEmployersPreferVerifiedAndRespectLimit() throws Exception {
        Partner verified = liteOrg();
        published(verified, "Gia sư " + uid());
        Partner unverified = liteOrg();
        unverified.setVerifiedAt(null);
        unverified.setName("Chua xac minh " + uid());
        partnerRepository.save(unverified);
        // Đơn vị chưa xác minh bị đưa vào hàng duyệt khi gửi, nên đăng thẳng cho test.
        for (int i = 0; i < 2; i++) {
            JobPost post = draft(unverified, "Gia sư " + uid());
            post.publish();
            jobPostRepository.save(post);
        }

        // Gọi thẳng service với limit lớn: controller chặn ở 20 và DB test dùng chung có thể đã có nhiều đơn vị khác.
        var all = jobPosts.getFeaturedEmployers(1000);
        List<String> names = all.stream().map(e -> e.name()).toList();
        List<Boolean> flags = all.stream().map(e -> e.verified()).toList();
        assertThat(names).doesNotHaveDuplicates();
        assertThat(names).contains(verified.getName(), unverified.getName());
        // Mọi đơn vị đã xác minh đứng trước mọi đơn vị chưa xác minh.
        assertThat(flags.indexOf(Boolean.FALSE)).isGreaterThan(flags.lastIndexOf(Boolean.TRUE));
        // limit <= 0 không làm hỏng: coi như 1.
        assertThat(jobPosts.getFeaturedEmployers(0)).hasSize(1);

        assertThat(jobPosts.getFeaturedEmployers(2)).hasSizeLessThanOrEqualTo(2);
    }
}
