package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.InvoiceSubscription;
import com.moovpark.moovparkbackend.models.JobApplication;
import com.moovpark.moovparkbackend.models.JobCategory;
import com.moovpark.moovparkbackend.models.JobPost;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.TalentProfile;
import com.moovpark.moovparkbackend.models.Teacher;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.ApplicationStage;
import com.moovpark.moovparkbackend.models.enums.BillingPeriod;
import com.moovpark.moovparkbackend.models.enums.EmploymentType;
import com.moovpark.moovparkbackend.models.enums.FlexibleAddonCode;
import com.moovpark.moovparkbackend.models.enums.JobCategoryTrack;
import com.moovpark.moovparkbackend.models.enums.JobPostStatus;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.InvoiceSubscriptionRepository;
import com.moovpark.moovparkbackend.repositories.JobApplicationRepository;
import com.moovpark.moovparkbackend.repositories.JobPostRepository;
import com.moovpark.moovparkbackend.repositories.TalentPlacementRepository;
import com.moovpark.moovparkbackend.repositories.TalentProfileRepository;
import com.moovpark.moovparkbackend.services.FlexibleAddonService;
import com.moovpark.moovparkbackend.services.JobApplicationService;
import com.moovpark.moovparkbackend.services.JobPostService;
import com.moovpark.moovparkbackend.services.SubscriptionService;
import com.moovpark.moovparkbackend.services.talentwallet.TalentFeeRateService;
import com.moovpark.moovparkbackend.services.talentwallet.TalentWalletPolicy;
import com.moovpark.moovparkbackend.services.talentwallet.TalentWalletService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * Phase 0 của Talent (docs/TALENT_PLAN.md mục B): đường đi tới HIRED, che liên hệ ứng viên, chặn ví đúng chỗ, phí 0%, tin của
 * trung tâm hết add-on, và kiểm dữ liệu request. Add-on Talent được mock như ở TalentWalletHireIT.
 */
class TalentHiringRulesIT extends RoleAuditTestSupport {

    @MockBean FlexibleAddonService flexibleAddonService;

    @Autowired JobApplicationService hiring;
    @Autowired JobPostService jobPosts;
    @Autowired JobPostRepository jobPostRepository;
    @Autowired JobApplicationRepository applicationRepository;
    @Autowired TalentProfileRepository profileRepository;
    @Autowired TalentPlacementRepository placementRepository;
    @Autowired TalentWalletService wallets;
    @Autowired TalentWalletPolicy policy;
    @Autowired TalentFeeRateService feeRates;
    @Autowired SubscriptionService subscriptions;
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

    private JobCategory teacherCategory() {
        return jobCategoryRepository.save(JobCategory.builder()
                .groupCode("TEACHING").code("TEACH-" + uid()).slug("teach-" + uid()).name("Tutor " + uid())
                .track(JobCategoryTrack.TEACHER).needsSystemAccount(true).isActive(true).build());
    }

    @org.springframework.beans.factory.annotation.Value("${app.gcs.public-base-url}")
    private String publicBaseUrl;

    private JobCategory staffCategory(boolean needsAccount) {
        return jobCategoryRepository.save(JobCategory.builder()
                .groupCode("OPS").code("STAFF-" + uid()).slug("staff-" + uid()).name("Front desk " + uid())
                .track(JobCategoryTrack.STAFF).defaultStaffRole(needsAccount ? StaffRole.RECEPTION : null)
                .needsSystemAccount(needsAccount).isActive(true).build());
    }

    private Partner centerIn(String country) {
        Partner root = rootCenter("HR" + uid());
        root.setCountry(country);
        return partnerRepository.save(root);
    }

    private JobPost postOf(Partner poster, JobCategory category) {
        return jobPostRepository.save(JobPost.builder()
                .partnerId(poster.getId()).jobCategoryId(category.getId()).title("Tutor " + uid()).slug("tutor-" + uid())
                .employmentType(EmploymentType.PART_TIME).country("VN").status(JobPostStatus.PUBLISHED)
                .publishedAt(LocalDateTime.now()).build());
    }

    private TalentProfile profile() {
        return profileRepository.save(TalentProfile.builder()
                .email("tp-" + uid() + "@test.local").fullName("Tutor " + uid()).phone("0901234567")
                .cvUrl("/uploads/cv-" + uid() + ".pdf").build());
    }

    private JobApplication apply(JobPost post, TalentProfile profile) {
        return applicationRepository.save(JobApplication.builder()
                .jobPostId(post.getId()).talentProfileId(profile.getId()).build());
    }

    private void topUp(Partner root, long amount) {
        wallets.creditTopUp(invoiceRepository.save(InvoiceSubscription.builder()
                .partnerId(root.getId()).orderId("TWL-" + uid()).email("o@test.local").fullName("Owner")
                .totalAmount(BigDecimal.valueOf(amount)).currency("VND").planName("TALENT_WALLET_" + amount)
                .billingPeriod(BillingPeriod.MONTHLY).purchaseType("TALENT_WALLET").paymentStatus("PENDING")
                .createdAt(LocalDateTime.now()).build()));
    }

    private static void assertCode(Throwable e, String code) {
        assertThat(e).isInstanceOf(BusinessException.class);
        assertThat(((BusinessException) e).getErrorCode()).isEqualTo(code);
    }

    // ───────────────────────────── B1 ─────────────────────────────

    @Test
    @DisplayName("B1: kéo thẻ hay chuyển hàng loạt sang HIRED bị từ chối (400 USE_HIRE_ENDPOINT); chỉ Hire mới đặt HIRED")
    void stageMovesCannotSetHired() throws Exception {
        Partner root = centerIn("VN");
        JobPost post = postOf(root, teacherCategory());
        JobApplication application = apply(post, profile());

        assertThatThrownBy(() -> hiring.moveStage(post.getId(), application.getId(), root.getId(), ApplicationStage.HIRED, null))
                .satisfies(e -> assertCode(e, "USE_HIRE_ENDPOINT"));
        assertThatThrownBy(() -> hiring.bulkMoveStage(post.getId(), root.getId(), List.of(application.getId()), ApplicationStage.HIRED))
                .satisfies(e -> assertCode(e, "USE_HIRE_ENDPOINT"));

        var response = mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .patch("/api/partner/job-posts/applicants/bulk-stage").header("Authorization", bearer(ownerUserOf(root)))
                .contentType("application/json")
                .content("{\"applicationIds\":[" + application.getId() + "],\"stage\":\"HIRED\"}")).andReturn().getResponse();
        assertThat(response.getStatus()).isEqualTo(400);
        assertThat(response.getContentAsString()).contains("USE_HIRE_ENDPOINT");

        assertThat(applicationRepository.findById(application.getId()).orElseThrow().getStage()).isEqualTo(ApplicationStage.NEW);
    }

    @Test
    @DisplayName("File Excel danh sách ứng viên chỉ mang link CV có chữ ký và hạn, không mang link công khai vĩnh viễn")
    void excelExportCarriesSignedCvLinkOnly() throws Exception {
        Partner root = centerIn("VN");
        JobPost post = postOf(root, teacherCategory());
        TalentProfile profile = profile();
        String object = "talent-cv/" + java.util.UUID.randomUUID() + ".pdf";
        profile.setCvUrl(publicBaseUrl + "/" + object);
        profileRepository.save(profile);
        apply(post, profile);

        byte[] file = hiring.exportApplicationsExcel(post.getId(), root.getId(), null, "en", "Owner");
        StringBuilder text = new StringBuilder();
        try (var workbook = org.apache.poi.ss.usermodel.WorkbookFactory.create(new java.io.ByteArrayInputStream(file))) {
            workbook.getSheetAt(0).forEach(row -> row.forEach(cell -> text.append(cell).append('\n')));
        }
        assertThat(text.toString()).contains(profile.getFullName()).contains("/api/public/talent/files?o=")
                .doesNotContain(publicBaseUrl + "/" + object);
    }

    // ───────────────────────────── B2 ─────────────────────────────

    @Test
    @DisplayName("B2/HOLE-2: SĐT/email ứng viên bị che ở NEW/SCREENING/INTERVIEW, chỉ hiện từ OFFER; CV vẫn hiện")
    void contactIsHiddenUntilOffer() {
        Partner root = centerIn("VN");
        JobPost post = postOf(root, teacherCategory());
        TalentProfile profile = profile();
        JobApplication application = apply(post, profile);

        var atNew = hiring.listApplications(post.getId(), root.getId(), PageRequest.of(0, 10)).getContent().get(0);
        assertThat(atNew.email()).isNull();
        assertThat(atNew.phone()).isNull();
        assertThat(atNew.cvUrl()).isEqualTo(profile.getCvUrl());

        hiring.moveStage(post.getId(), application.getId(), root.getId(), ApplicationStage.SCREENING, null);
        assertThat(hiring.listApplications(post.getId(), root.getId(), PageRequest.of(0, 10)).getContent().get(0).email()).isNull();

        // Phỏng vấn chạy trong phòng video của Talent: trung tâm chưa cần SĐT/email ở vòng này.
        hiring.moveStage(post.getId(), application.getId(), root.getId(), ApplicationStage.INTERVIEW, null);
        var atInterview = hiring.listApplications(post.getId(), root.getId(), PageRequest.of(0, 10)).getContent().get(0);
        assertThat(atInterview.email()).isNull();
        assertThat(atInterview.phone()).isNull();
        assertThat(atInterview.contactHidden()).isTrue();

        hiring.moveStage(post.getId(), application.getId(), root.getId(), ApplicationStage.OFFER, null);
        var atOffer = hiring.listApplications(post.getId(), root.getId(), PageRequest.of(0, 10)).getContent().get(0);
        assertThat(atOffer.email()).isEqualTo(profile.getEmail());
        assertThat(atOffer.phone()).isEqualTo("0901234567");
        assertThat(atOffer.contactHidden()).isFalse();
    }

    // ───────────────────────────── HOLE-1 ─────────────────────────────

    @Test
    @DisplayName("HOLE-1: API tin công khai không trả SĐT trung tâm hay SĐT liên hệ: ứng viên phải đi qua Ứng tuyển")
    void publicJobDetailHasNoPhone() throws Exception {
        Partner root = centerIn("VN");
        root.setPhone("0281234567");
        partnerRepository.save(root);
        JobPost post = postOf(root, teacherCategory());
        post.setContactName("Ms Lan");
        post.setContactPhone("0909999999");
        jobPostRepository.save(post);
        when(flexibleAddonService.hasEntitlement(root.getId(), FlexibleAddonCode.TALENT_NETWORK)).thenReturn(true);
        when(flexibleAddonService.entitledRootIds(FlexibleAddonCode.TALENT_NETWORK)).thenReturn(Set.of(root.getId()));

        String detail = mockMvc.perform(get("/api/public/job-posts/" + post.getSlug())).andReturn().getResponse()
                .getContentAsString();
        assertThat(detail).contains(post.getSlug()).doesNotContain("centerPhone").doesNotContain("contactPhone")
                .doesNotContain("0281234567").doesNotContain("0909999999");
        String list = mockMvc.perform(get("/api/public/job-posts").param("keyword", post.getTitle())).andReturn().getResponse()
                .getContentAsString();
        assertThat(list).contains(post.getSlug()).doesNotContain("0281234567").doesNotContain("0909999999");
    }

    @Test
    @DisplayName("B2: tạo giáo viên trùng email SAU khi ứng viên nộp hồ sơ không biến họ thành người sẵn có, Hire vẫn tính phí")
    void existingMemberIsDecidedAtApplyTime() {
        Partner root = centerIn("VN");
        topUp(root, 500_000);
        JobPost post = postOf(root, teacherCategory());
        TalentProfile profile = profile();
        when(flexibleAddonService.hasEntitlement(post.getPartnerId(), FlexibleAddonCode.TALENT_NETWORK)).thenReturn(true);

        hiring.apply(post.getSlug(), profile.getEmail(), null);
        JobApplication application = applicationRepository.findAll().stream()
                .filter(a -> a.getTalentProfileId().equals(profile.getId())).findFirst().orElseThrow();

        // Trung tâm thấy hồ sơ rồi tự tạo một giáo viên trùng email để được miễn phí Talent.
        User lookalike = user("lookalike", UserRole.TEACHER);
        lookalike.setEmail(profile.getEmail());
        userRepository.save(lookalike);
        teacherRepository.save(Teacher.builder().userId(lookalike.getId()).rootTenantId(root.getId()).fullName("Copy").build());

        var result = hiring.hire(post.getId(), application.getId(), root.getId(), null, true, null, new BigDecimal("200000"));
        assertThat(result.existingMember()).isFalse();
        assertThat(result.placementId()).isNotNull();
    }

    // ───────────────────────────── B4, B6, B7, B8 ─────────────────────────────

    @Test
    @DisplayName("B4: trung tâm SG (ví USD, lương SGD) Hire gia sư có phí bị từ chối ngay với mã rõ, trước khi đòi nạp ví")
    void feeCurrencyMismatchFailsBeforeTheWalletGuard() {
        Partner root = centerIn("SG");
        JobPost post = postOf(root, teacherCategory());
        JobApplication application = apply(post, profile());

        assertThatThrownBy(() -> hiring.hire(post.getId(), application.getId(), root.getId(), null, true, null,
                new BigDecimal("50")))
                .satisfies(e -> assertCode(e, "TALENT_PAY_CURRENCY_MISMATCH"));
    }

    @Test
    @DisplayName("B6: ví trống không chặn tuyển nhân viên (có hoặc không tài khoản)")
    void emptyWalletDoesNotBlockStaffHires() {
        Partner root = centerIn("VN");
        JobPost withAccount = postOf(root, staffCategory(true));
        JobPost withoutAccount = postOf(root, staffCategory(false));

        var staff = hiring.hire(withAccount.getId(), apply(withAccount, profile()).getId(), root.getId(), null, true, null, null);
        assertThat(staff.userId()).isNotNull();
        assertThat(staff.placementId()).isNull();
        var noAccount = hiring.hire(withoutAccount.getId(), apply(withoutAccount, profile()).getId(), root.getId(), null, true,
                null, null);
        assertThat(noAccount.userId()).isNull();
    }

    @Test
    @DisplayName("B7: trung tâm phí 0 Point Hire gia sư được dù ví trống; placement 0 Point lưu được (DB khớp app)")
    void zeroFeeRateHires() {
        Partner root = centerIn("VN");
        feeRates.setForPartner(root.getId(), 0, null);
        JobPost post = postOf(root, teacherCategory());

        var result = hiring.hire(post.getId(), apply(post, profile()).getId(), root.getId(), null, true, null,
                new BigDecimal("200000"));

        assertThat(placementRepository.findById(result.placementId()).orElseThrow().getFeePoints()).isZero();
    }

    @Test
    @DisplayName("B7: thư cấp tài khoản chỉ gửi sau khi Hire commit; Hire rollback thì không có thư mật khẩu")
    void credentialsEmailIsSentOnlyAfterCommit() {
        Partner root = centerIn("VN");
        topUp(root, 500_000);
        JobPost post = postOf(root, teacherCategory());
        TalentProfile rolledBack = profile();
        JobApplication first = apply(post, rolledBack);

        transactionTemplate.executeWithoutResult(status -> {
            hiring.hire(post.getId(), first.getId(), root.getId(), null, true, null, new BigDecimal("200000"));
            status.setRollbackOnly();
        });
        verify(emailService, never()).sendNewAccountEmail(eq(rolledBack.getEmail()), anyString(), anyString(), anyString());

        TalentProfile committed = profile();
        hiring.hire(post.getId(), apply(post, committed).getId(), root.getId(), null, true, null, new BigDecimal("200000"));
        verify(emailService, timeout(5000)).sendNewAccountEmail(eq(committed.getEmail()), eq(committed.getEmail()), anyString(),
                eq("TEACHER"));
    }

    @Test
    @DisplayName("B8: Hire từ tin chi nhánh đăng: Teacher thuộc trung tâm gốc (rootTenantId = id gốc), không phải chi nhánh")
    void branchPostedHireStoresTheRootTenant() {
        Partner root = centerIn("VN");
        topUp(root, 500_000);
        Partner branch = branchOf(root, "br" + uid());
        JobPost post = postOf(branch, teacherCategory());

        var result = hiring.hire(post.getId(), apply(post, profile()).getId(), root.getId(), null, true, null,
                new BigDecimal("200000"));

        assertThat(teacherRepository.findByUserId(result.userId()).orElseThrow().getRootTenantId()).isEqualTo(root.getId());
    }

    // ───────────────────────────── B5 ─────────────────────────────

    @Test
    @DisplayName("B5: Complex gốc nạp được ví Talent; chi nhánh vẫn bị chặn")
    void complexRootCanTopUp() {
        Partner complex = rootCenter("CX" + uid());
        complex.setType(PartnerType.COMPLEX);
        complex.setCountry("VN");
        partnerRepository.save(complex);

        var invoice = subscriptions.prepareTalentWalletCheckout(complex, 500_000, "TWL-" + uid(), null).invoice();
        assertThat(invoice.getPurchaseType()).isEqualTo("TALENT_WALLET");
        assertThat(invoice.getCurrency()).isEqualTo("VND");

        Partner branch = branchOf(centerIn("VN"), "b" + uid());
        assertThatThrownBy(() -> subscriptions.prepareTalentWalletCheckout(branch, 500_000, "TWL-" + uid(), null))
                .isInstanceOf(BusinessException.class);
    }

    // ───────────────────────────── B14 ─────────────────────────────

    @Test
    @DisplayName("B14: trung tâm hết add-on Talent: tin biến khỏi trang công khai; ứng tuyển nhận câu báo cho ứng viên (TALENT_JOB_CLOSED)")
    void jobsOfCentersWithoutTheAddonAreHidden() {
        Partner active = centerIn("VN");
        Partner lapsed = centerIn("VN");
        JobCategory category = teacherCategory();
        String keyword = "B14-" + uid();
        JobPost activePost = jobPostRepository.save(JobPost.builder()
                .partnerId(branchOf(active, "ab" + uid()).getId()).jobCategoryId(category.getId()).title(keyword + " active")
                .slug("a-" + uid()).employmentType(EmploymentType.PART_TIME).country("VN").status(JobPostStatus.PUBLISHED)
                .publishedAt(LocalDateTime.now()).build());
        JobPost lapsedPost = jobPostRepository.save(JobPost.builder()
                .partnerId(lapsed.getId()).jobCategoryId(category.getId()).title(keyword + " lapsed").slug("l-" + uid())
                .employmentType(EmploymentType.PART_TIME).country("VN").status(JobPostStatus.PUBLISHED)
                .publishedAt(LocalDateTime.now()).build());
        when(flexibleAddonService.entitledRootIds(FlexibleAddonCode.TALENT_NETWORK)).thenReturn(Set.of(active.getId()));
        when(flexibleAddonService.hasEntitlement(activePost.getPartnerId(), FlexibleAddonCode.TALENT_NETWORK)).thenReturn(true);

        var found = jobPosts.searchPublicJobs(null, null, null, null, null, keyword, null, null, null, false, PageRequest.of(0, 20));
        assertThat(found.getContent()).extracting(j -> j.slug()).containsExactly(activePost.getSlug());
        assertThat(jobPosts.getPublicJobBySlug(activePost.getSlug())).isNotNull();
        assertThatThrownBy(() -> jobPosts.getPublicJobBySlug(lapsedPost.getSlug())).isInstanceOf(ResourceNotFoundException.class);

        TalentProfile candidate = profile();
        assertThatThrownBy(() -> hiring.apply(lapsedPost.getSlug(), candidate.getEmail(), null))
                .satisfies(e -> assertCode(e, "TALENT_JOB_CLOSED"));
    }

    // ───────────────────────────── B18, B20 ─────────────────────────────

    @Test
    @DisplayName("B18: sửa tin có kiểm dữ liệu: lương min > max, số âm, tiêu đề quá dài đều 400")
    void jobPostUpdateIsValidated() throws Exception {
        Partner root = centerIn("VN");
        JobPost post = postOf(root, teacherCategory());
        String auth = bearer(ownerUserOf(root));
        for (String body : List.of("{\"salaryMin\":500,\"salaryMax\":100}", "{\"headcount\":-1}",
                "{\"title\":\"" + "x".repeat(201) + "\"}")) {
            assertThat(mockMvc.perform(put("/api/partner/job-posts/" + post.getId()).header("Authorization", auth)
                    .contentType("application/json").content(body)).andReturn().getResponse().getStatus())
                    .as(body).isEqualTo(400);
        }
        // Sửa riêng một đầu vẫn so với đầu đang lưu.
        post.setSalaryMax(100);
        jobPostRepository.save(post);
        assertThat(mockMvc.perform(put("/api/partner/job-posts/" + post.getId()).header("Authorization", auth)
                .contentType("application/json").content("{\"salaryMin\":500}")).andReturn().getResponse().getStatus())
                .isEqualTo(400);
        assertThat(mockMvc.perform(put("/api/partner/job-posts/" + post.getId()).header("Authorization", auth)
                .contentType("application/json").content("{\"salaryMin\":50}")).andReturn().getResponse().getStatus())
                .isEqualTo(200);
    }

    @Test
    @DisplayName("B18: link video hồ sơ ứng viên chỉ nhận http/https")
    void profileVideoUrlMustBeHttp() throws Exception {
        TalentProfile profile = profile();
        String auth = "Bearer " + jwtService.generateTokenForSubject(profile.getEmail(),
                java.util.Map.of("role", "TALENT", "profileId", profile.getId()));
        assertThat(mockMvc.perform(put("/api/talent/me").header("Authorization", auth).contentType("application/json")
                .content("{\"videoUrl\":\"javascript:alert(1)\"}")).andReturn().getResponse().getStatus()).isEqualTo(400);
        assertThat(mockMvc.perform(put("/api/talent/me").header("Authorization", auth).contentType("application/json")
                .content("{\"videoUrl\":\"https://youtu.be/abc\"}")).andReturn().getResponse().getStatus()).isEqualTo(200);
    }

    @Test
    @DisplayName("B20 (TC-J-098): ?stage= lạ ở màn Tất cả ứng viên trả 400, ?stage hợp lệ thì lọc")
    void unknownStageFilterIs400() throws Exception {
        Partner root = centerIn("VN");
        JobPost post = postOf(root, teacherCategory());
        apply(post, profile());
        String auth = bearer(ownerUserOf(root));

        assertThat(mockMvc.perform(get("/api/partner/job-posts/applicants").param("stage", "NOPE")
                .header("Authorization", auth)).andReturn().getResponse().getStatus()).isEqualTo(400);
        var ok = mockMvc.perform(get("/api/partner/job-posts/applicants").param("stage", "INTERVIEW")
                .header("Authorization", auth)).andReturn().getResponse();
        assertThat(ok.getStatus()).isEqualTo(200);
        assertThat(ok.getContentAsString()).contains("\"totalElements\":0");
    }
}
