package com.moovpark.moovparkbackend.security;

import com.jayway.jsonpath.JsonPath;
import com.moovpark.moovparkbackend.models.InvoiceSubscription;
import com.moovpark.moovparkbackend.models.JobApplication;
import com.moovpark.moovparkbackend.models.JobCategory;
import com.moovpark.moovparkbackend.models.JobPost;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.TalentEmployerMember;
import com.moovpark.moovparkbackend.models.TalentProfile;
import com.moovpark.moovparkbackend.models.TalentWalletLot;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.BillingPeriod;
import com.moovpark.moovparkbackend.models.enums.EmploymentType;
import com.moovpark.moovparkbackend.models.enums.FlexibleAddonCode;
import com.moovpark.moovparkbackend.models.enums.JobCategoryTrack;
import com.moovpark.moovparkbackend.models.enums.JobPostStatus;
import com.moovpark.moovparkbackend.models.enums.PartnerStatus;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.enums.TalentOrgType;
import com.moovpark.moovparkbackend.models.enums.TalentWalletEntryType;
import com.moovpark.moovparkbackend.models.enums.TenantKind;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.InvoiceSubscriptionRepository;
import com.moovpark.moovparkbackend.repositories.JobApplicationRepository;
import com.moovpark.moovparkbackend.repositories.JobPostRepository;
import com.moovpark.moovparkbackend.repositories.TalentEmployerMemberRepository;
import com.moovpark.moovparkbackend.repositories.TalentProfileRepository;
import com.moovpark.moovparkbackend.repositories.TalentWalletLedgerRepository;
import com.moovpark.moovparkbackend.repositories.TalentWalletLotRepository;
import com.moovpark.moovparkbackend.repositories.TalentWalletRepository;
import com.moovpark.moovparkbackend.services.FlexibleAddonService;
import com.moovpark.moovparkbackend.services.JobApplicationService;
import com.moovpark.moovparkbackend.services.JobPostService;
import com.moovpark.moovparkbackend.services.PartnerService;
import com.moovpark.moovparkbackend.services.PublicWebsitePolicy;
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
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Nâng Talent Lite lên MoovOS giữ nguyên dữ liệu (docs/TALENT_PLAN.md Phase 1): cùng partner id, dữ liệu không đổi, idempotent,
 * từ chối khi email đã là User, luật Talent của Lite còn áp cho tới khi có add-on (tin vẫn công khai, không trừ Credits hai
 * lần), và tổ chức hiện trong danh sách MoovOS như mọi tenant. Add-on Talent mock: mặc định KHÔNG ai có.
 */
class TalentLiteUpgradeIT extends RoleAuditTestSupport {

    @MockBean FlexibleAddonService flexibleAddonService;

    @Autowired TalentWalletService wallets;
    @Autowired TalentWalletPolicy policy;
    @Autowired TalentWalletRepository walletRepository;
    @Autowired TalentWalletLotRepository lotRepository;
    @Autowired TalentWalletLedgerRepository ledgerRepository;
    @Autowired InvoiceSubscriptionRepository invoiceRepository;
    @Autowired JobPostService jobPosts;
    @Autowired JobPostRepository jobPostRepository;
    @Autowired JobApplicationService applications;
    @Autowired JobApplicationRepository applicationRepository;
    @Autowired TalentProfileRepository profileRepository;
    @Autowired TalentEmployerMemberRepository memberRepository;
    @Autowired PartnerService partnerService;
    @Autowired PublicWebsitePolicy websitePolicy;

    @BeforeEach
    void enableWallet() {
        ReflectionTestUtils.setField(policy, "enabled", true);
    }

    @AfterEach
    void disableWallet() {
        ReflectionTestUtils.setField(policy, "enabled", false);
    }

    // ───────────────────────────── fixtures ─────────────────────────────

    private Partner liteOrg() {
        String email = "up-" + uid() + "@test.local";
        Partner org = partnerRepository.save(Partner.builder()
                .name("Lite " + uid()).type(PartnerType.CENTER).tenantKind(TenantKind.TALENT_LITE)
                .orgType(TalentOrgType.CENTER).status(PartnerStatus.ACTIVATE).email(email).slug("up-" + uid())
                .country("VN").verifiedAt(LocalDateTime.now()).build());
        memberRepository.save(TalentEmployerMember.builder().partnerId(org.getId()).email(email)
                .emailHash(IdentityBlindIndex.hashOf(email)).build());
        return org;
    }

    private String employerBearer(Partner org) {
        return "Bearer " + jwtService.generateTokenForSubject(TalentEmployerPrincipal.subjectOf(org.getEmail()),
                Map.of("role", "TALENT_EMPLOYER", "partnerId", org.getId(), "email", org.getEmail()));
    }

    private JobPost draft(Partner org) {
        JobCategory category = jobCategoryRepository.save(JobCategory.builder()
                .groupCode("TEACHING").code("UP-" + uid()).slug("up-" + uid()).name("Tutor " + uid())
                .track(JobCategoryTrack.TEACHER).needsSystemAccount(true).isActive(true).build());
        return jobPostRepository.save(JobPost.builder()
                .partnerId(org.getId()).jobCategoryId(category.getId()).title("Gia sư Toán " + uid())
                .slug("up-job-" + uid()).employmentType(EmploymentType.PART_TIME).country("VN")
                .description("Dạy kèm Toán lớp 9 tại nhà học sinh, ba buổi mỗi tuần, mã lớp " + uid() + " " + uid())
                .status(JobPostStatus.DRAFT).build());
    }

    private JobPost published(Partner org) {
        Integer id = jobPosts.submitJobPost(draft(org).getId(), org.getId()).id();
        return jobPostRepository.findById(id).orElseThrow();
    }

    private void fund(Partner org, long credits) {
        long money = credits * 1_000;
        wallets.creditTopUp(invoiceRepository.save(InvoiceSubscription.builder()
                .partnerId(org.getId()).orderId("TWL-" + uid()).email(org.getEmail()).fullName(org.getName())
                .totalAmount(BigDecimal.valueOf(money)).currency("VND")
                .planName("TALENT_WALLET_" + money).billingPeriod(BillingPeriod.MONTHLY).purchaseType("TALENT_WALLET")
                .paymentStatus("PENDING").createdAt(LocalDateTime.now()).talentRenewalTermsAccepted(true)
                .talentTermsVersion("2026-10-22").build()));
    }

    private MvcResult upgrade(Partner org, String ownerName) throws Exception {
        return mockMvc.perform(post("/api/talent/employer/upgrade").header("Authorization", employerBearer(org))
                .contentType("application/json").content("{\"ownerName\":\"" + ownerName + "\"}")).andReturn();
    }

    private void grantAddon(Partner org) {
        when(flexibleAddonService.hasEntitlement(org.getId(), FlexibleAddonCode.TALENT_NETWORK)).thenReturn(true);
        when(flexibleAddonService.entitledRootIds(FlexibleAddonCode.TALENT_NETWORK)).thenReturn(Set.of(org.getId()));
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

    /** Ảnh chụp dữ liệu Talent của tổ chức: tin, hồ sơ ứng tuyển, số dư, lô, sổ cái. Hai ảnh trước / sau phải bằng nhau. */
    private record Snapshot(List<String> posts, List<String> applications, long balance, List<String> lots, List<String> ledger) {}

    private Snapshot snapshot(Partner org) {
        List<JobPost> posts = jobPostRepository.findAll().stream()
                .filter(p -> org.getId().equals(p.getPartnerId())).sorted(java.util.Comparator.comparing(JobPost::getId)).toList();
        List<String> apps = applicationRepository.findAll().stream()
                .filter(a -> posts.stream().anyMatch(p -> p.getId().equals(a.getJobPostId())))
                .sorted(java.util.Comparator.comparing(JobApplication::getId))
                .map(a -> a.getId() + ":" + a.getJobPostId() + ":" + a.getTalentProfileId() + ":" + a.getStage()).toList();
        var wallet = walletRepository.findByRootPartnerId(org.getId()).orElseThrow();
        List<String> lots = lotRepository.findAll().stream().filter(l -> wallet.getId().equals(l.getWalletId()))
                .sorted(java.util.Comparator.comparing(TalentWalletLot::getId))
                .map(l -> l.getId() + ":" + l.getInitialMinor() + ":" + l.getRemainingMinor() + ":" + l.getExpiresAt()).toList();
        List<String> ledger = ledgerRepository.firstPage(wallet.getId(), PageRequest.of(0, 500)).stream()
                .sorted(java.util.Comparator.comparing(e -> e.getId()))
                .map(e -> e.getId() + ":" + e.getEntryType() + ":" + e.getAmount() + ":" + e.getBalanceAfter()).toList();
        return new Snapshot(posts.stream().map(p -> p.getId() + ":" + p.getSlug() + ":" + p.getStatus() + ":" + p.getPartnerId()).toList(),
                apps, wallet.getBalance(), lots, ledger);
    }

    // ───────────────────────────── nâng cấp ─────────────────────────────

    @Test
    @DisplayName("Nâng cấp: cùng partner id, owner User CENTER gắn partners.user_id, Trial, chi nhánh đầu, member còn, thư tài khoản gửi sau commit; dữ liệu Talent y nguyên")
    void upgradeKeepsPartnerIdAndData() throws Exception {
        Partner org = liteOrg();
        published(org);
        JobPost second = published(org);
        TalentProfile profile = profileRepository.save(TalentProfile.builder()
                .email("cand-" + uid() + "@test.local").fullName("Ứng viên").phone("0912345678").build());
        applicationRepository.save(JobApplication.builder().jobPostId(second.getId()).talentProfileId(profile.getId()).build());
        fund(org, 300);
        Snapshot before = snapshot(org);
        assertThat(before.ledger()).isNotEmpty();
        assertThat(before.lots()).isNotEmpty();

        MvcResult res = upgrade(org, "Nguyễn Văn Chủ");

        assertThat(res.getResponse().getStatus()).isEqualTo(200);
        assertThat((Integer) JsonPath.read(body(res), "$.partnerId")).isEqualTo(org.getId());
        assertThat((Boolean) JsonPath.read(body(res), "$.alreadyUpgraded")).isFalse();
        assertThat((String) JsonPath.read(body(res), "$.ownerEmail")).isEqualTo(org.getEmail());
        assertThat((String) JsonPath.read(body(res), "$.adminLoginUrl")).endsWith("/admin/login");

        Partner after = partnerRepository.findById(org.getId()).orElseThrow();
        assertThat(after.getTenantKind()).isEqualTo(TenantKind.MOOVOS);
        assertThat(after.isTalentLiteRules()).isTrue();
        assertThat(after.getTalentUpgradedAt()).isNotNull();
        assertThat(after.getIsTrial()).isTrue();
        assertThat(after.getPlanName()).isEqualTo("Trial");
        assertThat(after.getSubscriptionExpiry()).isAfter(LocalDateTime.now().plusDays(300));
        User owner = userRepository.findByEmail(org.getEmail()).orElseThrow();
        assertThat(after.getUserId()).isEqualTo(owner.getId());
        assertThat(owner.getRoles()).containsExactly(UserRole.CENTER);
        assertThat(partnerRepository.findByParentId(org.getId())).hasSize(1);
        assertThat(memberRepository.findByEmail(org.getEmail())).isPresent();

        // Dữ liệu Talent không bị chạm: tin, hồ sơ, số dư, lô, sổ cái giống hệt.
        assertThat(snapshot(org)).isEqualTo(before);

        // Thư tài khoản (mật khẩu tạm) đi ra đúng một lần, role CENTER, sau khi commit.
        verify(emailService, timeout(2000).times(1)).sendNewAccountEmail(eq(org.getEmail()), eq(org.getEmail()), anyString(), eq("CENTER"));
    }

    @Test
    @DisplayName("Gọi lại sau khi nâng cấp: cùng kết quả, không tạo User / chi nhánh / thư thêm, ví không đổi")
    void upgradeIsIdempotent() throws Exception {
        Partner org = liteOrg();
        published(org);
        fund(org, 100);
        MvcResult first = upgrade(org, "Chủ A");
        Snapshot afterFirst = snapshot(org);
        long users = userRepository.count();
        long partners = partnerRepository.count();

        MvcResult second = upgrade(org, "Tên khác không được dùng");

        assertThat(second.getResponse().getStatus()).isEqualTo(200);
        assertThat((Boolean) JsonPath.read(body(second), "$.alreadyUpgraded")).isTrue();
        assertThat((Integer) JsonPath.read(body(second), "$.partnerId")).isEqualTo((Integer) JsonPath.read(body(first), "$.partnerId"));
        assertThat((String) JsonPath.read(body(second), "$.adminLoginUrl")).isEqualTo(JsonPath.read(body(first), "$.adminLoginUrl"));
        assertThat(userRepository.count()).isEqualTo(users);
        assertThat(partnerRepository.count()).isEqualTo(partners);
        assertThat(partnerRepository.findByParentId(org.getId())).hasSize(1);
        assertThat(snapshot(org)).isEqualTo(afterFirst);
        assertThat(userRepository.findByEmail(org.getEmail()).orElseThrow().getFullName()).isEqualTo("Chủ A");
        verify(emailService, timeout(2000).times(1)).sendNewAccountEmail(eq(org.getEmail()), eq(org.getEmail()), anyString(), eq("CENTER"));
    }

    @Test
    @DisplayName("Email đã là User MoovOS: 400 TALENT_UPGRADE_EMAIL_IN_USE, không đổi gì, không gộp tài khoản")
    void upgradeRejectsEmailOfExistingUser() throws Exception {
        Partner org = liteOrg();
        userRepository.save(User.builder().username(org.getEmail()).email(org.getEmail()).fullName("Có sẵn")
                .password("x").isActive(true).roles(Set.of(UserRole.CENTER)).build());
        long users = userRepository.count();

        MvcResult res = upgrade(org, "Chủ B");

        assertThat(res.getResponse().getStatus()).isEqualTo(400);
        assertThat((String) JsonPath.read(body(res), "$.errorCode")).isEqualTo("TALENT_UPGRADE_EMAIL_IN_USE");
        Partner same = partnerRepository.findById(org.getId()).orElseThrow();
        assertThat(same.getTenantKind()).isEqualTo(TenantKind.TALENT_LITE);
        assertThat(same.getUserId()).isNull();
        assertThat(same.getTalentUpgradedAt()).isNull();
        assertThat(partnerRepository.findByParentId(org.getId())).isEmpty();
        assertThat(userRepository.count()).isEqualTo(users);
        verify(emailService, never()).sendNewAccountEmail(eq(org.getEmail()), anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("Thiếu ownerName: 400, chưa nâng cấp")
    void upgradeNeedsOwnerName() throws Exception {
        Partner org = liteOrg();
        MvcResult res = mockMvc.perform(post("/api/talent/employer/upgrade").header("Authorization", employerBearer(org))
                .contentType("application/json").content("{\"ownerName\":\"  \"}")).andReturn();
        assertThat(res.getResponse().getStatus()).isEqualTo(400);
        assertThat(partnerRepository.findById(org.getId()).orElseThrow().isTalentLite()).isTrue();
    }

    @Test
    @DisplayName("Sau nâng cấp: vẫn đăng nhập /employer (GET /me báo upgraded + liteRules + link admin), banner dùng được")
    void employerAreaStillWorksAfterUpgrade() throws Exception {
        Partner org = liteOrg();
        published(org);
        upgrade(org, "Chủ C");

        MvcResult me = mockMvc.perform(get("/api/talent/employer/me").header("Authorization", employerBearer(org))).andReturn();

        assertThat(me.getResponse().getStatus()).isEqualTo(200);
        assertThat((Boolean) JsonPath.read(body(me), "$.upgraded")).isTrue();
        assertThat((Boolean) JsonPath.read(body(me), "$.liteRules")).isTrue();
        assertThat((String) JsonPath.read(body(me), "$.adminLoginUrl")).endsWith("/admin/login");
        assertThat((Integer) JsonPath.read(body(me), "$.quota.activeCount")).isEqualTo(1);
    }

    // ───────────────────────────── luật Talent sau nâng cấp ─────────────────────────────

    @Test
    @DisplayName("Chưa có add-on: tin vẫn công khai, vẫn duyệt (Lite), tin thứ 4 trả 50 Credits một lần, liên hệ người đã ứng tuyển hiện từ NEW, hire chỉ đánh dấu")
    void liteRulesKeepApplyingWithoutAddon() throws Exception {
        Partner org = liteOrg();
        JobPost p1 = published(org);
        published(org);
        published(org);
        upgrade(org, "Chủ D");
        fund(org, 200);

        // Tin vẫn công khai.
        assertThat(jobPosts.getPublicJobBySlug(p1.getSlug()).title()).isEqualTo(p1.getTitle());

        // Tin thứ 4: luật Lite (cần xác nhận, trừ 50 Credits), kể cả khi gửi qua service MoovOS publish.
        JobPost fourth = draft(org);
        // publish của MoovOS đi qua đường gửi duyệt khi còn luật Lite: chưa xác nhận trả Credits thì bị chặn, không đăng thẳng.
        assertThrows(com.moovpark.moovparkbackend.exceptions.BusinessException.class,
                () -> jobPosts.publishJobPost(fourth.getId(), org.getId()));
        assertThat(jobPostRepository.findById(fourth.getId()).orElseThrow().getStatus()).isEqualTo(JobPostStatus.DRAFT);
        MvcResult confirm = mockMvc.perform(post("/api/talent/employer/job-posts/" + fourth.getId() + "/submit")
                .header("Authorization", employerBearer(org)).contentType("application/json").content("{\"confirmCharge\":true}")).andReturn();
        assertThat(confirm.getResponse().getStatus()).isEqualTo(200);
        assertThat(entries(org, TalentWalletEntryType.EXTRA_POST)).isEqualTo(1);
        assertThat(balanceMinor(org)).isEqualTo(150_000);

        // Liên hệ ứng viên đã ứng tuyển hiện từ NEW (luật Lite), không chờ vòng Đề nghị.
        TalentProfile profile = profileRepository.save(TalentProfile.builder()
                .email("cand-" + uid() + "@test.local").fullName("Ứng viên").phone("0912345678").build());
        applicationRepository.save(JobApplication.builder().jobPostId(p1.getId()).talentProfileId(profile.getId()).build());
        var row = applications.listApplications(p1.getId(), org.getId(), PageRequest.of(0, 10)).getContent().get(0);
        assertThat(row.email()).isEqualTo(profile.getEmail());

        // Hire kiểu MoovOS vẫn bị chặn (không có add-on): chỉ đánh dấu.
        assertThat(entries(org, TalentWalletEntryType.FEE)).isZero();
    }

    @Test
    @DisplayName("Có add-on: luật MoovOS tự thay (đăng thẳng, không trừ Credits, liên hệ che tới OFFER), tin cũ vẫn công khai; không trừ hai lần; cờ được dọn")
    void rulesSwitchWhenAddonGranted() throws Exception {
        Partner org = liteOrg();
        JobPost p1 = published(org);
        published(org);
        published(org);
        upgrade(org, "Chủ E");
        fund(org, 200);

        // Tin thứ 4 trả 50 Credits dưới luật Lite.
        JobPost fourth = draft(org);
        mockMvc.perform(post("/api/talent/employer/job-posts/" + fourth.getId() + "/submit")
                .header("Authorization", employerBearer(org)).contentType("application/json").content("{\"confirmCharge\":true}")).andReturn();
        assertThat(entries(org, TalentWalletEntryType.EXTRA_POST)).isEqualTo(1);
        long balanceAfterCharge = balanceMinor(org);

        // Mua add-on: luật MoovOS.
        grantAddon(org);

        // Tin cũ vẫn công khai (nay qua tập entitled).
        assertThat(jobPosts.getPublicJobBySlug(p1.getSlug()).title()).isEqualTo(p1.getTitle());

        // Đăng tin thứ 5 theo MoovOS: đăng thẳng, KHÔNG trừ Credits, không qua hàng duyệt.
        JobPost fifth = draft(org);
        jobPosts.publishJobPost(fifth.getId(), org.getId());
        assertThat(jobPostRepository.findById(fifth.getId()).orElseThrow().getStatus()).isEqualTo(JobPostStatus.PUBLISHED);
        assertThat(entries(org, TalentWalletEntryType.EXTRA_POST)).isEqualTo(1);
        assertThat(balanceMinor(org)).isEqualTo(balanceAfterCharge);

        // Gửi lại tin thứ 4 đã trả: kênh Lite không còn (chỉ còn MoovOS), và không có khoản trừ mới.
        MvcResult employerSubmit = mockMvc.perform(post("/api/talent/employer/job-posts/" + fourth.getId() + "/submit")
                .header("Authorization", employerBearer(org))).andReturn();
        assertThat(employerSubmit.getResponse().getStatus()).isEqualTo(400);
        assertThat(entries(org, TalentWalletEntryType.EXTRA_POST)).isEqualTo(1);

        // Liên hệ: luật MoovOS che ở vòng NEW.
        TalentProfile profile = profileRepository.save(TalentProfile.builder()
                .email("cand-" + uid() + "@test.local").fullName("Ứng viên").phone("0912345678").build());
        applicationRepository.save(JobApplication.builder().jobPostId(p1.getId()).talentProfileId(profile.getId()).build());
        var row = applications.listApplications(p1.getId(), org.getId(), PageRequest.of(0, 10)).getContent().get(0);
        assertThat(row.email()).isNull();

        // Lần ghi vừa rồi đã dọn cờ talent_lite_rules (dọn lười ở cổng ghi); trạng thái "đã từng là Lite" còn nguyên.
        Partner after = partnerRepository.findById(org.getId()).orElseThrow();
        assertThat(after.isTalentLiteRules()).isFalse();
        assertThat(after.getTalentUpgradedAt()).isNotNull();
        assertThat(memberRepository.findByEmail(org.getEmail())).isPresent();
    }

    @Test
    @DisplayName("Không trừ hai lần: nâng cấp không đụng ví; gửi lại tin thứ 4 đã trả vẫn không trừ")
    void noDoubleCharging() throws Exception {
        Partner org = liteOrg();
        published(org);
        published(org);
        published(org);
        fund(org, 200);
        // Tin thứ 4 trả 50 Credits TRƯỚC khi nâng cấp.
        JobPost fourth = draft(org);
        mockMvc.perform(post("/api/talent/employer/job-posts/" + fourth.getId() + "/submit")
                .header("Authorization", employerBearer(org)).contentType("application/json").content("{\"confirmCharge\":true}")).andReturn();
        assertThat(entries(org, TalentWalletEntryType.EXTRA_POST)).isEqualTo(1);
        long balance = balanceMinor(org);

        upgrade(org, "Chủ F");
        upgrade(org, "Chủ F");
        assertThat(balanceMinor(org)).isEqualTo(balance);

        // Đóng tin 4 rồi gửi lại sau nâng cấp: khóa idempotency extra-post:<id> còn nguyên, không trừ và không hỏi lại.
        mockMvc.perform(post("/api/talent/employer/job-posts/" + fourth.getId() + "/close")
                .header("Authorization", employerBearer(org))).andReturn();
        MvcResult again = mockMvc.perform(post("/api/talent/employer/job-posts/" + fourth.getId() + "/submit")
                .header("Authorization", employerBearer(org))).andReturn();
        assertThat(again.getResponse().getStatus()).isEqualTo(200);
        assertThat(entries(org, TalentWalletEntryType.EXTRA_POST)).isEqualTo(1);
        assertThat(balanceMinor(org)).isEqualTo(balance);
    }

    // ───────────────────────────── MoovOS thấy tenant như mọi tenant ─────────────────────────────

    @Test
    @DisplayName("Sau nâng cấp: hiện trong danh sách trung tâm của System Admin và resolve slug như tenant thường; Lite chưa nâng cấp thì không")
    void upgradedTenantIsListedLikeAnyTenant() throws Exception {
        Partner lite = liteOrg();
        Partner upgraded = liteOrg();
        upgrade(upgraded, "Chủ G");

        var centers = partnerService.getSystemCenters();

        assertThat(centers).extracting(c -> c.id()).contains(upgraded.getId()).doesNotContain(lite.getId());
        assertThat(websitePolicy.requireTenantRoot(upgraded.getSlug()).getId()).isEqualTo(upgraded.getId());
        assertThrows(com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException.class,
                () -> websitePolicy.requireTenantRoot(lite.getSlug()));
        verify(emailService, times(0)).sendNewAccountEmail(eq(lite.getEmail()), anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("Lite đã nâng cấp giữ MST / SĐT: không đăng ký Lite mới bằng cùng MST để lấy thêm 3 tin miễn phí")
    void upgradedOrgKeepsTaxCodeReserved() throws Exception {
        Partner org = liteOrg();
        org.setTaxCode("0312345" + (100 + (int) (Math.random() * 800)));
        partnerRepository.save(org);
        upgrade(org, "Chủ H");

        assertThat(partnerRepository.existsTalentLiteByTaxCode(org.getTaxCode())).isTrue();
    }
}
