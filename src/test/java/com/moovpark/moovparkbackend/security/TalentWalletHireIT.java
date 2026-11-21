package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.InvoiceSubscription;
import com.moovpark.moovparkbackend.models.JobApplication;
import com.moovpark.moovparkbackend.models.JobCategory;
import com.moovpark.moovparkbackend.models.JobPost;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.TalentProfile;
import com.moovpark.moovparkbackend.models.Teacher;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.BillingPeriod;
import com.moovpark.moovparkbackend.models.enums.EmploymentType;
import com.moovpark.moovparkbackend.models.enums.JobCategoryTrack;
import com.moovpark.moovparkbackend.models.enums.JobPostStatus;
import com.moovpark.moovparkbackend.repositories.JobApplicationRepository;
import com.moovpark.moovparkbackend.repositories.JobPostRepository;
import com.moovpark.moovparkbackend.repositories.TalentPlacementRepository;
import com.moovpark.moovparkbackend.repositories.TalentProfileRepository;
import com.moovpark.moovparkbackend.services.FlexibleAddonService;
import com.moovpark.moovparkbackend.services.JobApplicationService;
import com.moovpark.moovparkbackend.services.JobPostService;
import com.moovpark.moovparkbackend.services.talentwallet.TalentWalletGuard;
import com.moovpark.moovparkbackend.services.talentwallet.TalentWalletPolicy;
import com.moovpark.moovparkbackend.services.talentwallet.TalentWalletService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Ví phí Talent ở đường tuyển dụng: hết số dư thì chặn Hired (đăng tin vẫn miễn phí), Hired kèm lớp mở placement, và sửa lỗ hổng Hired
 * đè Teacher của trung tâm khác. Add-on Talent được mock (entitlement không phải trọng tâm).
 */
class TalentWalletHireIT extends RoleAuditTestSupport {

    @MockBean FlexibleAddonService flexibleAddonService;

    @Autowired JobApplicationService hiring;
    @Autowired JobPostService jobPosts;
    @Autowired JobPostRepository jobPostRepository;
    @Autowired JobApplicationRepository applicationRepository;
    @Autowired TalentProfileRepository profileRepository;
    @Autowired TalentPlacementRepository placementRepository;
    @Autowired TalentWalletService wallets;
    @Autowired TalentWalletPolicy policy;
    @Autowired com.moovpark.moovparkbackend.services.SubscriptionService subscriptions;
    @Autowired com.moovpark.moovparkbackend.repositories.StaffCompensationRepository compensations;
    @Autowired com.moovpark.moovparkbackend.services.PayrollService payroll;
    @Autowired com.moovpark.moovparkbackend.services.talentwallet.TalentFeeSweepJob sweep;
    @Autowired com.moovpark.moovparkbackend.services.talentwallet.TalentFeeReportService feeReport;
    @Autowired com.moovpark.moovparkbackend.services.talentwallet.TalentPlacementService placements;
    @Autowired com.moovpark.moovparkbackend.repositories.TalentWalletLedgerRepository ledgerRepository;

    @BeforeEach
    void enable() {
        ReflectionTestUtils.setField(policy, "enabled", true);
    }

    @AfterEach
    void disable() {
        ReflectionTestUtils.setField(policy, "enabled", false);
    }

    private JobCategory teacherCategory() {
        return jobCategoryRepository.save(JobCategory.builder()
                .groupCode("TEACHING").code("TEACH-" + uid()).slug("teach-" + uid()).name("Tutor " + uid())
                .track(JobCategoryTrack.TEACHER).needsSystemAccount(true).isActive(true).build());
    }

    private Partner vnCenter() {
        Partner root = rootCenter("HW" + uid());
        root.setCountry("VN");
        return partnerRepository.save(root);
    }

    private JobPost postOf(Partner root, JobCategory category, JobPostStatus status) {
        return jobPostRepository.save(JobPost.builder()
                .partnerId(root.getId()).jobCategoryId(category.getId()).title("Tutor " + uid()).slug("tutor-" + uid())
                .employmentType(EmploymentType.PART_TIME).country("VN").status(status).build());
    }

    private TalentProfile profile() {
        return profileRepository.save(TalentProfile.builder()
                .email("tp-" + uid() + "@test.local").fullName("Tutor " + uid()).build());
    }

    private JobApplication apply(JobPost post, TalentProfile profile) {
        return applicationRepository.save(JobApplication.builder()
                .jobPostId(post.getId()).talentProfileId(profile.getId()).build());
    }

    private void topUp(Partner root, long amount) {
        wallets.creditTopUp(invoiceFor(root, amount));
    }

    @Autowired com.moovpark.moovparkbackend.repositories.InvoiceSubscriptionRepository invoiceRepository;

    private InvoiceSubscription invoiceFor(Partner root, long amount) {
        return invoiceRepository.save(InvoiceSubscription.builder()
                .partnerId(root.getId()).orderId("TWL-" + uid()).email("o@test.local").fullName("Owner")
                .totalAmount(BigDecimal.valueOf(amount)).currency("VND").planName("TALENT_WALLET_" + amount)
                .billingPeriod(BillingPeriod.MONTHLY).purchaseType("TALENT_WALLET").paymentStatus("PENDING")
                .createdAt(LocalDateTime.now()).build());
    }

    @Test
    @DisplayName("Ví hết số dư: vẫn đăng tin được (miễn phí) nhưng không Hired được; nạp tiền xong thì Hired được")
    void emptyWalletBlocksHireButNotPublishing() {
        Partner root = vnCenter();
        JobCategory category = teacherCategory();
        JobPost draft = postOf(root, category, JobPostStatus.DRAFT);
        JobPost open = postOf(root, category, JobPostStatus.PUBLISHED);
        JobApplication application = apply(open, profile());

        // Đăng tin không cần số dư: phí chỉ phát sinh khi buổi dạy của gia sư đã tuyển diễn ra.
        jobPosts.publishJobPost(draft.getId(), root.getId());
        assertThat(jobPostRepository.findById(draft.getId()).orElseThrow().getStatus()).isEqualTo(JobPostStatus.PUBLISHED);

        assertThatThrownBy(() -> hiring.hire(open.getId(), application.getId(), root.getId(), null, true, null, null))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(TalentWalletGuard.ERROR_EMPTY));

        topUp(root, 500_000);

        assertThat(hiring.hire(open.getId(), application.getId(), root.getId(), null, true, null, new BigDecimal("200000")).userId())
                .isNotNull();
    }

    @Test
    @DisplayName("Cờ pháp lý tắt: Hired không bị chặn dù ví trống")
    void guardIsInertWhileTheWalletIsOff() {
        ReflectionTestUtils.setField(policy, "enabled", false);
        Partner root = vnCenter();
        JobPost open = postOf(root, teacherCategory(), JobPostStatus.PUBLISHED);
        JobApplication application = apply(open, profile());

        assertThat(hiring.hire(open.getId(), application.getId(), root.getId(), null, true, null, null).userId()).isNotNull();
    }

    @Test
    @DisplayName("Hired kèm lớp: tạo giáo viên, gán vào lớp, mở placement tính 5% trên lương gia sư mỗi buổi")
    void hireWithAClassOpensAPlacement() {
        Partner root = vnCenter();
        topUp(root, 500_000);
        ClassEntity clazz = classOf(root);
        JobPost post = postOf(root, teacherCategory(), JobPostStatus.PUBLISHED);
        JobApplication application = apply(post, profile());

        var result = hiring.hire(post.getId(), application.getId(), root.getId(), null, true, clazz.getId(), new BigDecimal("200000"));

        assertThat(result.placementId()).isNotNull();
        var placement = placementRepository.findById(result.placementId()).orElseThrow();
        assertThat(placement.getClassId()).isEqualTo(clazz.getId());
        assertThat(placement.getSessionFee()).isEqualTo(200_000);
        assertThat(placement.feePerSession()).isEqualTo(10_000);
        Teacher teacher = teacherRepository.findByUserId(result.userId()).orElseThrow();
        assertThat(placement.getTeacherId()).isEqualTo(teacher.getId());
        assertThat(classRepository.findById(clazz.getId()).orElseThrow().getTeacherId()).isEqualTo(teacher.getId());
    }

    @Test
    @DisplayName("Hired kèm lớp mà không nhập lương gia sư bị từ chối và không tạo giáo viên")
    void hireWithAClassNeedsASessionPrice() {
        Partner root = vnCenter();
        topUp(root, 500_000);
        ClassEntity clazz = classOf(root);
        JobPost post = postOf(root, teacherCategory(), JobPostStatus.PUBLISHED);
        TalentProfile profile = profile();
        JobApplication application = apply(post, profile);

        assertThatThrownBy(() -> hiring.hire(post.getId(), application.getId(), root.getId(), null, true, clazz.getId(), null))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo("TALENT_PAY_REQUIRED"));
        assertThat(profileRepository.findById(profile.getId()).orElseThrow().getConvertedUserId()).isNull();
    }

    @Test
    @DisplayName("Giáo viên sẵn có của trung tâm ứng tuyển: không tính phí Talent, không cần số dư, không giao lớp qua Talent")
    void anExistingTeacherOfTheCenterIsNotChargedATalentFee() {
        Partner root = vnCenter();
        ClassEntity clazz = classOf(root);
        JobPost post = postOf(root, teacherCategory(), JobPostStatus.PUBLISHED);
        User own = teacherOf(root);
        TalentProfile profile = profileRepository.save(TalentProfile.builder()
                .email(own.getEmail()).fullName("Own " + uid()).build());
        JobApplication application = apply(post, profile);

        assertThat(hiring.listApplications(post.getId(), root.getId(), org.springframework.data.domain.PageRequest.of(0, 10))
                .getContent()).singleElement().satisfies(a -> assertThat(a.existingMember()).isTrue());
        assertThatThrownBy(() -> hiring.hire(post.getId(), application.getId(), root.getId(), null, true, clazz.getId(),
                new BigDecimal("200000")))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo("TALENT_EXISTING_TEACHER"));

        // Ví đang trống mà vẫn Hired được: người này không do Talent mang tới.
        var result = hiring.hire(post.getId(), application.getId(), root.getId(), null, true, null, null);
        assertThat(result.existingMember()).isTrue();
        assertThat(result.userId()).isEqualTo(own.getId());
        assertThat(result.placementId()).isNull();
        assertThat(profileRepository.findById(profile.getId()).orElseThrow().getConvertedUserId()).isNull();
    }

    @Test
    @DisplayName("HR không giao lớp qua Talent được vì phí tính trên lương, mà lương chỉ chủ trung tâm đặt")
    void onlyTheOwnerCanAssignAClassWithPay() {
        Partner root = vnCenter();
        topUp(root, 500_000);
        ClassEntity clazz = classOf(root);
        JobPost post = postOf(root, teacherCategory(), JobPostStatus.PUBLISHED);
        JobApplication application = apply(post, profile());

        assertThatThrownBy(() -> hiring.hire(post.getId(), application.getId(), root.getId(), null, false, clazz.getId(),
                new BigDecimal("200000"))).isInstanceOf(com.moovpark.moovparkbackend.exceptions.ForbiddenException.class);
        assertThat(placementRepository.findAll()).noneMatch(p -> clazz.getId().equals(p.getClassId()));
    }

    @Test
    @DisplayName("Hồ sơ đã được tuyển ở trung tâm khác: trung tâm này không dùng lại tài khoản và không đè Teacher của họ")
    void hireDoesNotHijackATeacherOfAnotherCenter() {
        Partner centerA = vnCenter();
        Partner centerB = vnCenter();
        topUp(centerB, 500_000);
        JobCategory category = teacherCategory();

        TalentProfile profile = profile();
        User teacherUser = teacherOf(centerA);
        Integer teacherAId = teacherIdOf(teacherUser);
        profile.setConvertedUserId(teacherUser.getId());
        profileRepository.save(profile);
        Integer categoryBefore = teacherRepository.findById(teacherAId).orElseThrow().getJobCategoryId();

        JobPost postB = postOf(centerB, category, JobPostStatus.PUBLISHED);
        JobApplication application = apply(postB, profile);

        assertThatThrownBy(() -> hiring.hire(postB.getId(), application.getId(), centerB.getId(), null, true, null,
                new BigDecimal("200000"))).isInstanceOf(BusinessException.class);

        Teacher untouched = teacherRepository.findById(teacherAId).orElseThrow();
        assertThat(untouched.getRootTenantId()).isEqualTo(centerA.getId());
        assertThat(untouched.getJobCategoryId()).isEqualTo(categoryBefore);
    }

    @Test
    @DisplayName("Hired kèm lương theo buổi: chủ trung tâm mở được hợp đồng PER_SESSION, HR thì bị từ chối, không ghi đè hợp đồng đang mở")
    void hireCanOpenAPerSessionContractForTheOwnerOnly() {
        Partner root = vnCenter();
        topUp(root, 500_000);
        JobPost post = postOf(root, teacherCategory(), JobPostStatus.PUBLISHED);
        JobApplication hr = apply(post, profile());
        JobApplication owner = apply(post, profile());

        assertThatThrownBy(() -> hiring.hire(post.getId(), hr.getId(), root.getId(), null, false, null,
                new BigDecimal("150000"))).isInstanceOf(com.moovpark.moovparkbackend.exceptions.ForbiddenException.class);
        assertThat(applicationRepository.findById(hr.getId()).orElseThrow().getStage())
                .isNotEqualTo(com.moovpark.moovparkbackend.models.enums.ApplicationStage.HIRED);

        var result = hiring.hire(post.getId(), owner.getId(), root.getId(), null, true, null, new BigDecimal("150000"));
        Teacher teacher = teacherRepository.findByUserId(result.userId()).orElseThrow();
        var contracts = compensations.findBySubjectTypeAndStaffIdAndPartnerIdInAndEffectiveToIsNull(
                com.moovpark.moovparkbackend.models.enums.PayrollSubjectType.TEACHER, teacher.getId(), java.util.List.of(root.getId()));
        assertThat(contracts).hasSize(1);
        assertThat(contracts.get(0).getPayType()).isEqualTo(com.moovpark.moovparkbackend.models.enums.PayrollPayType.PER_SESSION);
        assertThat(contracts.get(0).getBaseAmount()).isEqualByComparingTo("150000");

        // Đã có hợp đồng mở thì không ghi đè.
        assertThat(payroll.openTeacherContract(root.getId(), teacher.getId(), new BigDecimal("999999"), root.getId())).isFalse();
        assertThat(compensations.findBySubjectTypeAndStaffIdAndPartnerIdInAndEffectiveToIsNull(
                com.moovpark.moovparkbackend.models.enums.PayrollSubjectType.TEACHER, teacher.getId(), java.util.List.of(root.getId())))
                .extracting(c -> c.getBaseAmount().intValue()).containsExactly(150000);
    }

    @Test
    @DisplayName("Hired gia sư Talent không chọn lớp: vẫn mở placement, buổi gia sư dạy ở lớp trung tâm tự xếp vẫn bị tính phí")
    void hireWithoutAClassStillChargesSessionsTheCenterAssignsLater() {
        Partner root = vnCenter();
        topUp(root, 500_000);
        JobPost post = postOf(root, teacherCategory(), JobPostStatus.PUBLISHED);
        var result = hiring.hire(post.getId(), apply(post, profile()).getId(), root.getId(), null, true, null,
                new BigDecimal("200000"));

        var placement = placementRepository.findById(result.placementId()).orElseThrow();
        assertThat(placement.getClassId()).isNull();
        Integer teacherId = teacherRepository.findByUserId(result.userId()).orElseThrow().getId();
        var session = taughtSession(classOf(branchOf(root, "b" + uid())), teacherId, root);

        sweep.sweep();

        assertThat(ledgerRepository.findByIdempotencyKey("fee-" + session.getId()))
                .hasValueSatisfying(l -> assertThat(l.getAmount()).isEqualTo(-10_000));
    }

    @Test
    @DisplayName("Kết thúc hợp tác chỉ gỡ khỏi lớp đã giao; gia sư còn dạy lớp khác ở trung tâm thì vẫn bị tính phí")
    void endingAPlacementDoesNotStopFeesOnOtherClasses() {
        Partner root = vnCenter();
        topUp(root, 500_000);
        ClassEntity assigned = classOf(root);
        JobPost post = postOf(root, teacherCategory(), JobPostStatus.PUBLISHED);
        var result = hiring.hire(post.getId(), apply(post, profile()).getId(), root.getId(), null, true, assigned.getId(),
                new BigDecimal("200000"));
        placements.end(root.getId(), result.placementId());

        Integer teacherId = teacherRepository.findByUserId(result.userId()).orElseThrow().getId();
        var other = taughtSession(classOf(root), teacherId, root);
        sweep.sweep();

        assertThat(ledgerRepository.findByIdempotencyKey("fee-" + other.getId())).isPresent();
    }

    @Test
    @DisplayName("Ví đang bật: HR không Hired gia sư Talent được, chủ trung tâm Hired mà thiếu lương bị từ chối")
    void talentTutorHireNeedsTheOwnerAndAPay() {
        Partner root = vnCenter();
        topUp(root, 500_000);
        JobPost post = postOf(root, teacherCategory(), JobPostStatus.PUBLISHED);
        JobApplication application = apply(post, profile());

        assertThatThrownBy(() -> hiring.hire(post.getId(), application.getId(), root.getId(), null, false, null, null))
                .isInstanceOf(com.moovpark.moovparkbackend.exceptions.ForbiddenException.class);
        assertThatThrownBy(() -> hiring.hire(post.getId(), application.getId(), root.getId(), null, true, null, null))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo("TALENT_PAY_REQUIRED"));
    }

    @Autowired com.moovpark.moovparkbackend.services.talentwallet.TalentFeeRateService feeRates;
    @Autowired com.moovpark.moovparkbackend.repositories.TalentFeeRateRepository feeRateRepository;

    @Test
    @DisplayName("Admin MoovPark đặt mức phí riêng cho trung tâm: gia sư giao sau đó tính theo mức mới; chỉ SYSTEM_ADMIN sửa được")
    void adminSetsAPerCenterFeeRate() throws Exception {
        Partner root = vnCenter();
        topUp(root, 500_000);
        var admin = user("sysadmin", com.moovpark.moovparkbackend.models.enums.UserRole.SYSTEM_ADMIN);
        String body = "{\"feeRateBps\":300}";

        assertThat(mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .put("/api/admin/talent/fee-rates/partners/" + root.getId()).header("Authorization", bearer(ownerUserOf(root)))
                .contentType("application/json").content(body)).andReturn().getResponse().getStatus()).isEqualTo(403);
        assertThat(mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .put("/api/admin/talent/fee-rates/partners/" + root.getId()).header("Authorization", bearer(admin))
                .contentType("application/json").content(body)).andReturn().getResponse().getStatus()).isEqualTo(200);
        assertThat(wallets.snapshot(root.getId()).feeRateBps()).isEqualTo(300);

        JobPost post = postOf(root, teacherCategory(), JobPostStatus.PUBLISHED);
        var result = hiring.hire(post.getId(), apply(post, profile()).getId(), root.getId(), null, true, null,
                new BigDecimal("200000"));
        assertThat(placementRepository.findById(result.placementId()).orElseThrow().getFeeRateBps()).isEqualTo(300);
        var session = taughtSession(classOf(root), teacherRepository.findByUserId(result.userId()).orElseThrow().getId(), root);
        sweep.sweep();
        assertThat(ledgerRepository.findByIdempotencyKey("fee-" + session.getId()))
                .hasValueSatisfying(l -> assertThat(l.getAmount()).isEqualTo(-6_000));

        // Ngoài khoảng 0-50% bị từ chối; chi nhánh không có mức riêng.
        assertThatThrownBy(() -> feeRates.setForPartner(root.getId(), 6000, null)).isInstanceOf(BusinessException.class);
        Partner branch = branchOf(root, "fr" + uid());
        assertThatThrownBy(() -> feeRates.setForPartner(branch.getId(), 300, null)).isInstanceOf(BusinessException.class);

        feeRates.clearForPartner(root.getId(), null);
        assertThat(feeRates.rateFor(root.getId())).isEqualTo(feeRates.defaultRate());
    }

    @Test
    @DisplayName("Mức mặc định do admin đặt thay cho cấu hình; trang công khai đọc được mức này")
    void adminSetsTheDefaultFeeRate() throws Exception {
        try {
            feeRates.setDefault(400, null);
            assertThat(feeRates.rateFor(vnCenter().getId())).isEqualTo(400);
            String json = mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                    .get("/api/public/talent/fee-rate")).andReturn().getResponse().getContentAsString();
            assertThat(json).contains("\"defaultFeeRateBps\":400");
            assertThat(json).contains("\"freeActivePosts\":3").contains("\"extraPostCredits\":50")
                    .contains("\"boost7dCredits\":100").contains("\"unlockContactCredits\":20");
        } finally {
            feeRateRepository.findByPartnerIdIsNull().ifPresent(feeRateRepository::delete);
        }
        assertThat(feeRates.defaultRate()).isEqualTo(policy.defaultFeeRateBps());
    }

    @Test
    @DisplayName("Màn Tất cả ứng viên đọc bộ lọc từ query string (nhiều trạng thái, số, enum sắp xếp)")
    void applicantSearchBindsQueryFilters() throws Exception {
        Partner root = vnCenter();
        JobPost post = postOf(root, teacherCategory(), JobPostStatus.PUBLISHED);
        apply(post, profile());
        var response = mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .get("/api/partner/job-posts/applicants?stages=NEW&stages=SCREENING&minYearsExp=0&sort=MATCH&appliedFrom=2020-01-01&page=0&size=10")
                .header("Authorization", bearer(ownerUserOf(root)))).andReturn().getResponse();
        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.getContentAsString()).contains("\"totalElements\":1");
    }

    @Test
    @DisplayName("Báo cáo phí Talent cho MoovPark: nạp, phí 5%, số dư theo trung tâm; chỉ SYSTEM_ADMIN xem được")
    void systemAdminSeesTheTalentFeeReport() throws Exception {
        Partner root = vnCenter();
        topUp(root, 500_000);
        JobPost post = postOf(root, teacherCategory(), JobPostStatus.PUBLISHED);
        var result = hiring.hire(post.getId(), apply(post, profile()).getId(), root.getId(), null, true, null,
                new BigDecimal("200000"));
        taughtSession(classOf(root), teacherRepository.findByUserId(result.userId()).orElseThrow().getId(), root);
        sweep.sweep();

        var row = feeReport.report(null).centers().stream()
                .filter(c -> c.rootPartnerId().equals(root.getId())).findFirst().orElseThrow();
        assertThat(row.topUps()).isEqualTo(500_000);
        assertThat(row.fees()).isEqualTo(10_000);
        assertThat(row.netFees()).isEqualTo(10_000);
        assertThat(row.sessionsCharged()).isEqualTo(1);
        assertThat(row.balance()).isEqualTo(490_000);
        assertThat(row.tutorsInFeePeriod()).isEqualTo(1);

        var admin = user("sysadmin", com.moovpark.moovparkbackend.models.enums.UserRole.SYSTEM_ADMIN);
        assertThat(mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .get("/api/admin/talent/fees").header("Authorization", bearer(admin))).andReturn().getResponse().getStatus())
                .isEqualTo(200);
        assertThat(mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .get("/api/admin/talent/fees").header("Authorization", bearer(ownerUserOf(root)))).andReturn().getResponse().getStatus())
                .isEqualTo(403);
    }

    @Test
    @DisplayName("Nạp ví kèm thông tin hoá đơn: đơn vào hàng chờ xuất hoá đơn ngay lúc tạo; không kèm thì không yêu cầu; ngoài hạn mức bị từ chối")
    void topUpCheckoutCanRequestAnInvoiceUpFront() {
        Partner root = vnCenter();
        var info = new com.moovpark.moovparkbackend.dto.request.SubscriptionRequests.InvoiceInfo(
                "Sao Mai Co", "0312345678", "1 Nguyen Hue", "ketoan@saomai.vn");

        var withInvoice = subscriptions.prepareTalentWalletCheckout(root, 500_000, "TWL-" + uid(), info).invoice();
        assertThat(withInvoice.getInvoiceRequested()).isTrue();
        assertThat(withInvoice.getEinvoiceStatus()).isEqualTo("PENDING");
        assertThat(withInvoice.getTaxCode()).isEqualTo("0312345678");
        assertThat(withInvoice.getPurchaseType()).isEqualTo("TALENT_WALLET");

        var without = subscriptions.prepareTalentWalletCheckout(root, 500_000, "TWL-" + uid(), null).invoice();
        assertThat(without.getInvoiceRequested()).isNotEqualTo(true);
        assertThat(without.getEinvoiceStatus()).isNotEqualTo("PENDING");

        assertThatThrownBy(() -> subscriptions.prepareTalentWalletCheckout(root, 1_000, "TWL-" + uid(), null))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo("TALENT_WALLET_AMOUNT_OUT_OF_RANGE"));
        assertThatThrownBy(() -> subscriptions.prepareTalentWalletCheckout(root, 999_000_000, "TWL-" + uid(), null))
                .isInstanceOf(BusinessException.class);
    }
}
