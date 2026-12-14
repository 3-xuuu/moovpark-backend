package com.moovpark.moovparkbackend.security;

import com.jayway.jsonpath.JsonPath;
import com.moovpark.moovparkbackend.models.InvoiceSubscription;
import com.moovpark.moovparkbackend.models.JobApplication;
import com.moovpark.moovparkbackend.models.JobCategory;
import com.moovpark.moovparkbackend.models.JobPost;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.TalentCertificate;
import com.moovpark.moovparkbackend.models.TalentEmployerMember;
import com.moovpark.moovparkbackend.models.TalentInvite;
import com.moovpark.moovparkbackend.models.TalentProfile;
import com.moovpark.moovparkbackend.models.enums.BillingPeriod;
import com.moovpark.moovparkbackend.models.enums.EmploymentType;
import com.moovpark.moovparkbackend.models.enums.JobCategoryTrack;
import com.moovpark.moovparkbackend.models.enums.JobPostStatus;
import com.moovpark.moovparkbackend.models.enums.PartnerStatus;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.enums.TalentOrgType;
import com.moovpark.moovparkbackend.models.enums.TalentWalletEntryType;
import com.moovpark.moovparkbackend.models.enums.TenantKind;
import com.moovpark.moovparkbackend.repositories.InvoiceSubscriptionRepository;
import com.moovpark.moovparkbackend.repositories.JobApplicationRepository;
import com.moovpark.moovparkbackend.repositories.JobPostRepository;
import com.moovpark.moovparkbackend.repositories.TalentCertificateRepository;
import com.moovpark.moovparkbackend.repositories.TalentContactUnlockRepository;
import com.moovpark.moovparkbackend.repositories.TalentEmployerMemberRepository;
import com.moovpark.moovparkbackend.repositories.TalentInviteRepository;
import com.moovpark.moovparkbackend.repositories.TalentProfileRepository;
import com.moovpark.moovparkbackend.repositories.TalentWalletLedgerRepository;
import com.moovpark.moovparkbackend.repositories.TalentWalletRepository;
import com.moovpark.moovparkbackend.services.FlexibleAddonService;
import com.moovpark.moovparkbackend.services.LeadIntakeRateLimiter;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * Hồ sơ gia sư công khai /tutors (docs/TALENT_PLAN.md Phase 2a): luật hiển thị (opt-in, không lộ liên hệ, chỉ chứng chỉ đã duyệt),
 * lọc / phân trang, tự bật qua PUT /me, mở liên hệ (20 Credits một lần, thiếu tiền, ví tắt, ứng viên đã ứng tuyển miễn phí),
 * mời ứng tuyển (giới hạn ngày, email), xoá hồ sơ, và phân quyền token.
 */
class TalentPublicTutorsIT extends RoleAuditTestSupport {

    @MockBean FlexibleAddonService flexibleAddonService;

    @Autowired TalentWalletService wallets;
    @Autowired TalentWalletPolicy policy;
    @Autowired TalentWalletRepository walletRepository;
    @Autowired TalentWalletLedgerRepository ledgerRepository;
    @Autowired JobPostRepository jobPostRepository;
    @Autowired JobApplicationRepository applicationRepository;
    @Autowired TalentEmployerMemberRepository memberRepository;
    @Autowired TalentProfileRepository profileRepository;
    @Autowired TalentCertificateRepository certificateRepository;
    @Autowired TalentContactUnlockRepository unlockRepository;
    @Autowired TalentInviteRepository inviteRepository;
    @Autowired InvoiceSubscriptionRepository invoiceRepository;
    @Autowired LeadIntakeRateLimiter limiter;
    @Autowired org.springframework.jdbc.core.JdbcTemplate jdbc;
    @MockBean com.moovpark.moovparkbackend.services.FileService fileService;

    private static final String PHONE = "0987654321";

    @BeforeEach
    void enable() {
        ReflectionTestUtils.setField(policy, "enabled", true);
    }

    @AfterEach
    void disable() {
        ReflectionTestUtils.setField(policy, "enabled", false);
    }

    // ───────────────────────────── fixtures ─────────────────────────────

    private TalentProfile tutor(String name, boolean publicProfile, boolean openToWork) {
        String id = uid();
        return profileRepository.save(TalentProfile.builder()
                .email("tutor-" + id + "@test.local").fullName(name).phone(PHONE)
                .headline("Gia sư " + id).bio("Dạy kèm có kinh nghiệm").yearsExp(4).cvUrl("talent-cv/secret-" + id + ".pdf")
                .country("VN").province("Hồ Chí Minh").subjects("MATH,PHYSICS").gradeLevels("LOWER_SECONDARY").teachOnline(true)
                .availability("MON_MORNING").teachLatitude(10.77).teachLongitude(106.69).teachRadiusKm(10)
                .openToWork(openToWork).publicProfile(publicProfile).publicSlug(publicProfile ? "t-" + id : null).build());
    }

    private TalentProfile publicTutor() {
        return tutor("Nguyễn Văn An", true, true);
    }

    private Partner org(TenantKind kind) {
        String email = "lite-" + uid() + "@test.local";
        Partner org = partnerRepository.save(Partner.builder()
                .name("Lite " + uid()).type(PartnerType.CENTER).tenantKind(kind)
                .orgType(TalentOrgType.CENTER).status(PartnerStatus.ACTIVATE).email(email).slug("lite-" + uid())
                .country("VN").build());
        memberRepository.save(TalentEmployerMember.builder().partnerId(org.getId()).email(email)
                .emailHash(IdentityBlindIndex.hashOf(email)).build());
        return org;
    }

    private Partner lite() {
        return org(TenantKind.TALENT_LITE);
    }

    /** Lite đã nâng cấp lên MoovOS và có add-on Talent: token nhà tuyển dụng còn dùng được nhưng KHÔNG còn theo luật Lite. */
    private Partner moovosWithAddon() {
        Partner p = org(TenantKind.MOOVOS);
        p.setTalentLiteRules(true);
        p.setTalentUpgradedAt(LocalDateTime.now());
        partnerRepository.save(p);
        org.mockito.Mockito.when(flexibleAddonService.hasEntitlement(eq(p.getId()),
                eq(com.moovpark.moovparkbackend.models.enums.FlexibleAddonCode.TALENT_NETWORK))).thenReturn(true);
        return p;
    }

    private String employerBearer(Partner org) {
        return "Bearer " + jwtService.generateTokenForSubject(TalentEmployerPrincipal.subjectOf(org.getEmail()),
                Map.of("role", "TALENT_EMPLOYER", "partnerId", org.getId(), "email", org.getEmail()));
    }

    private String candidateBearer(TalentProfile p) {
        return "Bearer " + jwtService.generateTokenForSubject(p.getEmail(), Map.of("role", "TALENT", "profileId", p.getId()));
    }

    private JobPost job(Partner org, JobPostStatus status) {
        JobCategory category = jobCategoryRepository.save(JobCategory.builder()
                .groupCode("TEACHING").code("PT-" + uid()).slug("pt-" + uid()).name("Tutor " + uid())
                .track(JobCategoryTrack.TEACHER).needsSystemAccount(true).isActive(true).build());
        return jobPostRepository.save(JobPost.builder()
                .partnerId(org.getId()).jobCategoryId(category.getId()).title("Gia sư Toán " + uid()).slug("pt-job-" + uid())
                .employmentType(EmploymentType.PART_TIME).country("VN").description("Dạy Toán lớp 9 " + uid()).status(status).build());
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

    private long balanceMinor(Partner org) {
        return walletRepository.findByRootPartnerId(org.getId()).map(w -> w.getBalance()).orElse(0L);
    }

    private long unlockEntries(Partner org) {
        var wallet = walletRepository.findByRootPartnerId(org.getId());
        if (wallet.isEmpty()) return 0;
        return ledgerRepository.firstPage(wallet.get().getId(), PageRequest.of(0, 500)).stream()
                .filter(e -> e.getEntryType() == TalentWalletEntryType.UNLOCK_CONTACT).count();
    }

    private MvcResult unlock(Partner org, TalentProfile tutor, String json) throws Exception {
        var req = post("/api/talent/employer/tutors/" + tutor.getPublicSlug() + "/unlock").header("Authorization", employerBearer(org));
        if (json != null) req = req.contentType("application/json").content(json);
        return mockMvc.perform(req).andReturn();
    }

    private MvcResult invite(Partner org, TalentProfile tutor, Integer jobId) throws Exception {
        return mockMvc.perform(post("/api/talent/employer/tutors/" + tutor.getPublicSlug() + "/invite")
                .header("Authorization", employerBearer(org)).contentType("application/json")
                .content("{\"jobPostId\":" + jobId + "}")).andReturn();
    }

    private static String code(String body) {
        return JsonPath.read(body, "$.errorCode");
    }

    // ───────────────────────────── hiển thị công khai ─────────────────────────────

    @Test
    @DisplayName("Ảnh đại diện: gia sư tải lên và xoá được; hiện ở thẻ và trang công khai khi hồ sơ công khai; xoá file cũ")
    void tutorAvatar() throws Exception {
        TalentProfile tutor = publicTutor();
        org.mockito.Mockito.when(fileService.saveImageFile(org.mockito.ArgumentMatchers.any(), eq("talent-avatars"),
                org.mockito.ArgumentMatchers.anyLong())).thenReturn("https://cdn.test/talent-avatars/first.png", "https://cdn.test/talent-avatars/second.png");
        var file = new org.springframework.mock.web.MockMultipartFile("file", "a.png", "image/png", new byte[]{1, 2, 3});

        assertThat(mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart("/api/talent/me/avatar").file(file))
                .andReturn().getResponse().getStatus()).isEqualTo(401);
        String mine = body(mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart("/api/talent/me/avatar")
                .file(file).header("Authorization", candidateBearer(tutor))).andReturn());
        assertThat((String) JsonPath.read(mine, "$.avatarUrl")).endsWith("first.png");
        assertThat(body(mockMvc.perform(get("/api/public/talent/tutors/" + tutor.getPublicSlug())).andReturn())).contains("first.png");
        assertThat(body(mockMvc.perform(get("/api/public/talent/tutors?size=24")).andReturn())).contains("first.png");

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart("/api/talent/me/avatar")
                .file(file).header("Authorization", candidateBearer(tutor))).andReturn();
        verify(fileService).deleteFile("https://cdn.test/talent-avatars/first.png");

        String cleared = body(mockMvc.perform(delete("/api/talent/me/avatar").header("Authorization", candidateBearer(tutor))).andReturn());
        assertThat((Object) JsonPath.read(cleared, "$.avatarUrl")).isNull();
        verify(fileService).deleteFile("https://cdn.test/talent-avatars/second.png");
        assertThat(body(mockMvc.perform(get("/api/public/talent/tutors/" + tutor.getPublicSlug())).andReturn())).doesNotContain("second.png");
    }

    @Test
    @DisplayName("Danh sách lời mời đã gửi: chỉ của tổ chức mình, đã ứng tuyển chưa, gia sư tắt công khai thì không có slug, không lộ liên hệ")
    void sentInvitesList() throws Exception {
        Partner org = lite();
        Partner stranger = lite();
        JobPost post = job(org, JobPostStatus.PUBLISHED);
        TalentProfile pub = publicTutor();
        TalentProfile applied = publicTutor();
        TalentProfile gone = publicTutor();
        for (TalentProfile t : List.of(pub, applied, gone))
            inviteRepository.save(TalentInvite.builder().partnerId(org.getId()).talentProfileId(t.getId()).jobPostId(post.getId()).build());
        inviteRepository.save(TalentInvite.builder().partnerId(stranger.getId()).talentProfileId(pub.getId()).jobPostId(post.getId()).build());
        applicationRepository.save(JobApplication.builder().jobPostId(post.getId()).talentProfileId(applied.getId())
                .stage(com.moovpark.moovparkbackend.models.enums.ApplicationStage.NEW).build());
        gone.setPublicProfile(false);
        profileRepository.save(gone);

        String json = body(mockMvc.perform(get("/api/talent/employer/tutors/invites").header("Authorization", employerBearer(org))).andReturn());
        assertThat((Integer) JsonPath.read(json, "$.totalElements")).isEqualTo(3);
        assertThat(json).contains(pub.getPublicSlug()).contains(applied.getPublicSlug()).doesNotContain(gone.getPublicSlug())
                .contains(post.getTitle()).doesNotContain(PHONE).doesNotContain(pub.getEmail());
        assertThat(JsonPath.<List<Boolean>>read(json, "$.content[?(@.tutorSlug=='" + applied.getPublicSlug() + "')].applied")).containsExactly(true);
        assertThat(JsonPath.<List<Boolean>>read(json, "$.content[?(@.tutorSlug=='" + pub.getPublicSlug() + "')].applied")).containsExactly(false);
        assertThat(mockMvc.perform(get("/api/talent/employer/tutors/invites")).andReturn().getResponse().getStatus()).isEqualTo(401);
    }

    @Test
    @DisplayName("Chỉ hồ sơ tự bật công khai VÀ openToWork mới được liệt kê; còn lại 404 ở trang chi tiết")
    void onlyOptedInProfilesAreListed() throws Exception {
        TalentProfile shown = publicTutor();
        TalentProfile hiddenNotPublic = tutor("Trần Thị Bình", false, true);
        TalentProfile hiddenNotOpen = tutor("Lê Văn Cường", true, false);
        hiddenNotPublic.setPublicSlug("t-hidden-" + uid());
        profileRepository.save(hiddenNotPublic);

        String list = body(mockMvc.perform(get("/api/public/talent/tutors?size=24&sort=NEWEST")).andReturn());
        assertThat(list).contains(shown.getPublicSlug());
        assertThat(list).doesNotContain(hiddenNotOpen.getPublicSlug()).doesNotContain(hiddenNotPublic.getPublicSlug());

        assertThat(mockMvc.perform(get("/api/public/talent/tutors/" + shown.getPublicSlug())).andReturn().getResponse().getStatus()).isEqualTo(200);
        assertThat(mockMvc.perform(get("/api/public/talent/tutors/" + hiddenNotOpen.getPublicSlug())).andReturn().getResponse().getStatus()).isEqualTo(404);
        assertThat(mockMvc.perform(get("/api/public/talent/tutors/" + hiddenNotPublic.getPublicSlug())).andReturn().getResponse().getStatus()).isEqualTo(404);
        // Id tuần tự và email không phải khoá tra cứu.
        assertThat(mockMvc.perform(get("/api/public/talent/tutors/" + shown.getId())).andReturn().getResponse().getStatus()).isEqualTo(404);
        assertThat(mockMvc.perform(get("/api/public/talent/tutors/" + shown.getEmail())).andReturn().getResponse().getStatus()).isEqualTo(404);
    }

    @Test
    @DisplayName("DTO công khai không bao giờ có SĐT, email, CV, toạ độ; tên rút gọn; chỉ chứng chỉ đã duyệt (chỉ tên, không file)")
    void publicDtoLeaksNothingPrivate() throws Exception {
        TalentProfile t = publicTutor();
        t.setIdentityVerifiedAt(LocalDateTime.now());
        profileRepository.save(t);
        certificateRepository.save(TalentCertificate.builder().talentProfileId(t.getId()).name("IELTS 8.0")
                .fileUrl("talent-certificates/ielts-secret.pdf").verifiedAt(LocalDateTime.now()).build());
        certificateRepository.save(TalentCertificate.builder().talentProfileId(t.getId()).name("Chứng chỉ tự khai")
                .fileUrl("talent-certificates/unverified-secret.pdf").build());

        String detail = body(mockMvc.perform(get("/api/public/talent/tutors/" + t.getPublicSlug())).andReturn());
        String list = body(mockMvc.perform(get("/api/public/talent/tutors?size=24&sort=NEWEST")).andReturn());

        for (String json : new String[]{detail, list}) {
            assertThat(json).doesNotContain(PHONE).doesNotContain(t.getEmail()).doesNotContain("secret")
                    .doesNotContain("cvUrl").doesNotContain("10.77").doesNotContain("106.69")
                    .doesNotContainIgnoringCase("latitude").doesNotContainIgnoringCase("phone").doesNotContainIgnoringCase("email");
        }
        assertThat((String) JsonPath.read(detail, "$.displayName")).isEqualTo("Nguyễn A.");
        assertThat(detail).doesNotContain("Văn An").doesNotContain("Chứng chỉ tự khai");
        assertThat((List<?>) JsonPath.read(detail, "$.certificates")).hasSize(1);
        assertThat((String) JsonPath.read(detail, "$.certificates[0].name")).isEqualTo("IELTS 8.0");
        assertThat((Boolean) JsonPath.read(detail, "$.identityVerified")).isTrue();
        assertThat((List<Object>) JsonPath.read(detail, "$.availability")).containsExactly("MON_MORNING");
    }

    @Test
    @DisplayName("Lọc theo môn, lớp, tỉnh, online, khung giờ; phân trang; mã lạ 400; ẩn danh vào được, token ứng viên không 401")
    void filtersPaginationAndAccess() throws Exception {
        TalentProfile math = publicTutor();
        TalentProfile english = tutor("Phạm Thị Dung", true, true);
        english.setSubjects("ENGLISH");
        english.setGradeLevels("UPPER_SECONDARY");
        english.setProvince("Hà Nội");
        english.setTeachOnline(false);
        english.setAvailability("SAT_EVENING");
        profileRepository.save(english);

        String bySubject = body(mockMvc.perform(get("/api/public/talent/tutors?size=24&subject=english")).andReturn());
        assertThat(bySubject).contains(english.getPublicSlug()).doesNotContain(math.getPublicSlug());
        String byGrade = body(mockMvc.perform(get("/api/public/talent/tutors?size=24&grade=LOWER_SECONDARY")).andReturn());
        assertThat(byGrade).contains(math.getPublicSlug()).doesNotContain(english.getPublicSlug());
        String byProvince = body(mockMvc.perform(get("/api/public/talent/tutors?size=24&province=hà nội")).andReturn());
        assertThat(byProvince).contains(english.getPublicSlug()).doesNotContain(math.getPublicSlug());
        String online = body(mockMvc.perform(get("/api/public/talent/tutors?size=24&online=true")).andReturn());
        assertThat(online).contains(math.getPublicSlug()).doesNotContain(english.getPublicSlug());
        String bySlot = body(mockMvc.perform(get("/api/public/talent/tutors?size=24&slot=SAT_EVENING")).andReturn());
        assertThat(bySlot).contains(english.getPublicSlug()).doesNotContain(math.getPublicSlug());

        String firstPage = body(mockMvc.perform(get("/api/public/talent/tutors?size=1&page=0&sort=NEWEST")).andReturn());
        assertThat((List<?>) JsonPath.read(firstPage, "$.items")).hasSize(1);
        assertThat(((Number) JsonPath.read(firstPage, "$.totalElements")).longValue()).isGreaterThanOrEqualTo(2);

        assertThat(mockMvc.perform(get("/api/public/talent/tutors?subject=NOT_A_SUBJECT")).andReturn().getResponse().getStatus()).isEqualTo(400);
        assertThat(mockMvc.perform(get("/api/public/talent/tutors?subject=OTHER:100%25")).andReturn().getResponse().getStatus()).isEqualTo(400);
        assertThat(mockMvc.perform(get("/api/public/talent/tutors?size=500")).andReturn().getResponse().getStatus()).isEqualTo(400);

        // Token ứng viên TALENT trên /api/public/** không bị 401 (JwtAuthenticationFilter coi như ẩn danh).
        assertThat(mockMvc.perform(get("/api/public/talent/tutors").header("Authorization", candidateBearer(math))).andReturn()
                .getResponse().getStatus()).isEqualTo(200);
        assertThat(mockMvc.perform(get("/api/public/talent/tutors/" + math.getPublicSlug()).header("Authorization", candidateBearer(math)))
                .andReturn().getResponse().getStatus()).isEqualTo(200);
    }

    @Test
    @DisplayName("Giới hạn duyệt theo IP: vượt hạn mức thì bị chặn")
    void browseRateLimit() {
        String ip = "203.0.113." + (int) (Math.random() * 200);
        String key = ip + "-" + uid();
        for (int i = 0; i < 120; i++) assertThat(limiter.tryAcquireTutorBrowse(key)).isTrue();
        assertThat(limiter.tryAcquireTutorBrowse(key)).isFalse();
    }

    // ───────────────────────────── gia sư tự bật ─────────────────────────────

    private MvcResult selfUpdate(TalentProfile p, String json) throws Exception {
        return mockMvc.perform(put("/api/talent/me").header("Authorization", candidateBearer(p))
                .contentType("application/json").content(json)).andReturn();
    }

    @Test
    @DisplayName("Mặc định không công khai; bật khi đủ tên + môn + openToWork thì có slug ngẫu nhiên; tắt thì biến mất; slug giữ nguyên")
    void tutorTogglesPublicProfile() throws Exception {
        TalentProfile p = tutor("Nguyễn Văn An", false, true);
        assertThat(p.isPublicProfile()).isFalse();
        assertThat(p.getPublicSlug()).isNull();

        MvcResult on = selfUpdate(p, "{\"publicProfile\":true}");
        assertThat(on.getResponse().getStatus()).isEqualTo(200);
        String slug = JsonPath.read(body(on), "$.publicSlug");
        assertThat(slug).startsWith("nguyen-a-").doesNotContain(p.getEmail()).doesNotContain(String.valueOf(p.getId()) + "-");
        assertThat((Boolean) JsonPath.read(body(on), "$.publicProfile")).isTrue();
        assertThat(mockMvc.perform(get("/api/public/talent/tutors/" + slug)).andReturn().getResponse().getStatus()).isEqualTo(200);

        selfUpdate(p, "{\"publicProfile\":false}");
        assertThat(mockMvc.perform(get("/api/public/talent/tutors/" + slug)).andReturn().getResponse().getStatus()).isEqualTo(404);

        MvcResult again = selfUpdate(p, "{\"publicProfile\":true}");
        assertThat((String) JsonPath.read(body(again), "$.publicSlug")).isEqualTo(slug);

        // Đang công khai mà tắt openToWork: ẩn khỏi /tutors.
        selfUpdate(p, "{\"openToWork\":false}");
        assertThat(mockMvc.perform(get("/api/public/talent/tutors/" + slug)).andReturn().getResponse().getStatus()).isEqualTo(404);
    }

    @Test
    @DisplayName("Không bật được khi: tên là phần trước @ của email, chưa có môn, đang đóng openToWork, bio có SĐT/link; sửa bio chèn liên hệ khi đang công khai cũng bị chặn")
    void publicToggleGuards() throws Exception {
        TalentProfile placeholder = tutor("x", false, true);
        placeholder.setFullName(placeholder.getEmail().substring(0, placeholder.getEmail().indexOf('@')));
        profileRepository.save(placeholder);
        assertThat(code(body(selfUpdate(placeholder, "{\"publicProfile\":true}")))).isEqualTo("TALENT_PUBLIC_PROFILE_NEEDS_NAME");

        TalentProfile noSubject = tutor("Nguyễn Văn An", false, true);
        noSubject.setSubjects(null);
        profileRepository.save(noSubject);
        assertThat(code(body(selfUpdate(noSubject, "{\"publicProfile\":true}")))).isEqualTo("TALENT_PUBLIC_PROFILE_NEEDS_SUBJECT");

        TalentProfile closed = tutor("Nguyễn Văn An", false, false);
        assertThat(code(body(selfUpdate(closed, "{\"publicProfile\":true}")))).isEqualTo("TALENT_PUBLIC_PROFILE_NEEDS_OPEN_TO_WORK");

        TalentProfile withPhone = tutor("Nguyễn Văn An", false, true);
        assertThat(code(body(selfUpdate(withPhone, "{\"publicProfile\":true,\"bio\":\"Gọi 0912 345 678 nhé\"}"))))
                .isEqualTo("TALENT_PUBLIC_PROFILE_CONTACT_IN_TEXT");
        assertThat(profileRepository.findById(withPhone.getId()).orElseThrow().isPublicProfile()).isFalse();

        TalentProfile live = publicTutor();
        assertThat(code(body(selfUpdate(live, "{\"headline\":\"Liên hệ zalo của tôi\"}"))))
                .isEqualTo("TALENT_PUBLIC_PROFILE_CONTACT_IN_TEXT");
    }

    // ───────────────────────────── mở liên hệ ─────────────────────────────

    @Test
    @DisplayName("Mở liên hệ: cần xác nhận (kèm giá 20), rồi trừ 20 Credits một lần; gọi lại / hai lần liền không trừ thêm; trạng thái có liên hệ")
    void unlockChargesOnce() throws Exception {
        Partner org = lite();
        TalentProfile t = publicTutor();
        fund(org, 100);

        // Chưa mở: trạng thái không có liên hệ.
        String before = body(mockMvc.perform(get("/api/talent/employer/tutors/" + t.getPublicSlug() + "/contact")
                .header("Authorization", employerBearer(org))).andReturn());
        assertThat((Boolean) JsonPath.read(before, "$.unlocked")).isFalse();
        assertThat(before).doesNotContain(PHONE).doesNotContain(t.getEmail());
        assertThat(((Number) JsonPath.read(before, "$.priceCredits")).intValue()).isEqualTo(20);

        for (String payload : new String[]{null, "{}", "{\"confirmCharge\":false}"}) {
            MvcResult res = unlock(org, t, payload);
            assertThat(res.getResponse().getStatus()).isEqualTo(400);
            assertThat(code(body(res))).isEqualTo("TALENT_UNLOCK_CONFIRM");
            assertThat((Integer) JsonPath.read(body(res), "$.credits")).isEqualTo(20);
        }
        assertThat(balanceMinor(org)).isEqualTo(100_000);

        MvcResult first = unlock(org, t, "{\"confirmCharge\":true}");
        assertThat(first.getResponse().getStatus()).isEqualTo(200);
        assertThat((String) JsonPath.read(body(first), "$.phone")).isEqualTo(PHONE);
        assertThat((String) JsonPath.read(body(first), "$.email")).isEqualTo(t.getEmail());
        assertThat(balanceMinor(org)).isEqualTo(80_000);

        // Gọi lại (kể cả không xác nhận): trả liên hệ, không trừ.
        assertThat(unlock(org, t, "{\"confirmCharge\":true}").getResponse().getStatus()).isEqualTo(200);
        assertThat(unlock(org, t, null).getResponse().getStatus()).isEqualTo(200);
        assertThat(balanceMinor(org)).isEqualTo(80_000);
        assertThat(unlockEntries(org)).isEqualTo(1);
        assertThat(unlockRepository.findByPartnerIdAndTalentProfileId(org.getId(), t.getId()).orElseThrow().getCreditsCharged()).isEqualTo(20);
        assertThat(ledgerRepository.findByIdempotencyKey("unlock-contact:" + org.getId() + ":" + t.getId())).isPresent();

        String after = body(mockMvc.perform(get("/api/talent/employer/tutors/" + t.getPublicSlug() + "/contact")
                .header("Authorization", employerBearer(org))).andReturn());
        assertThat((Boolean) JsonPath.read(after, "$.unlocked")).isTrue();
        assertThat((String) JsonPath.read(after, "$.contact.phone")).isEqualTo(PHONE);

        // Tổ chức khác vẫn phải trả riêng.
        Partner other = lite();
        fund(other, 100);
        assertThat(unlock(other, t, "{\"confirmCharge\":true}").getResponse().getStatus()).isEqualTo(200);
        assertThat(balanceMinor(other)).isEqualTo(80_000);
    }

    @Test
    @DisplayName("Thiếu Credits: 400 TALENT_WALLET_INSUFFICIENT kèm credits và balanceCredits, không có dòng mở khoá, liên hệ không lộ")
    void unlockInsufficientCredits() throws Exception {
        Partner org = lite();
        TalentProfile t = publicTutor();
        fund(org, 10);

        MvcResult res = unlock(org, t, "{\"confirmCharge\":true}");

        assertThat(res.getResponse().getStatus()).isEqualTo(400);
        assertThat(code(body(res))).isEqualTo("TALENT_WALLET_INSUFFICIENT");
        assertThat((Integer) JsonPath.read(body(res), "$.credits")).isEqualTo(20);
        assertThat((Integer) JsonPath.read(body(res), "$.balanceCredits")).isEqualTo(10);
        assertThat(body(res)).doesNotContain(PHONE).doesNotContain(t.getEmail());
        assertThat(unlockRepository.findByPartnerIdAndTalentProfileId(org.getId(), t.getId())).isEmpty();
        assertThat(balanceMinor(org)).isEqualTo(10_000);
    }

    @Test
    @DisplayName("Cờ ví tắt: mở liên hệ bị từ chối TALENT_WALLET_LEGAL_HOLD, không trừ, không lộ liên hệ")
    void unlockWalletDisabled() throws Exception {
        Partner org = lite();
        TalentProfile t = publicTutor();
        fund(org, 100);
        ReflectionTestUtils.setField(policy, "enabled", false);

        MvcResult res = unlock(org, t, "{\"confirmCharge\":true}");

        assertThat(res.getResponse().getStatus()).isEqualTo(400);
        assertThat(code(body(res))).isEqualTo("TALENT_WALLET_LEGAL_HOLD");
        assertThat(body(res)).doesNotContain(PHONE);
        assertThat(unlockEntries(org)).isZero();
        assertThat(balanceMinor(org)).isEqualTo(100_000);
    }

    @Test
    @DisplayName("Gia sư đã tự ứng tuyển vào tin của tổ chức: mở liên hệ miễn phí, kể cả khi ví trống; tin của tổ chức khác không tính")
    void appliedCandidateIsFree() throws Exception {
        Partner org = lite();
        TalentProfile t = publicTutor();
        JobPost mine = job(org, JobPostStatus.PUBLISHED);
        applicationRepository.save(JobApplication.builder().jobPostId(mine.getId()).talentProfileId(t.getId()).build());

        String status = body(mockMvc.perform(get("/api/talent/employer/tutors/" + t.getPublicSlug() + "/contact")
                .header("Authorization", employerBearer(org))).andReturn());
        assertThat((Boolean) JsonPath.read(status, "$.applied")).isTrue();
        assertThat((String) JsonPath.read(status, "$.contact.phone")).isEqualTo(PHONE);

        MvcResult res = unlock(org, t, null);
        assertThat(res.getResponse().getStatus()).isEqualTo(200);
        assertThat((String) JsonPath.read(body(res), "$.email")).isEqualTo(t.getEmail());
        assertThat(unlockEntries(org)).isZero();
        assertThat(unlockRepository.findByPartnerIdAndTalentProfileId(org.getId(), t.getId()).orElseThrow().getCreditsCharged()).isZero();

        // Ứng tuyển vào tổ chức khác thì tổ chức này vẫn phải trả.
        Partner stranger = lite();
        applicationRepository.save(JobApplication.builder().jobPostId(job(stranger, JobPostStatus.PUBLISHED).getId())
                .talentProfileId(tutor("Trần Văn Bình", true, true).getId()).build());
        TalentProfile notApplied = publicTutor();
        assertThat(code(body(unlock(org, notApplied, null)))).isEqualTo("TALENT_UNLOCK_CONFIRM");
    }

    @Test
    @DisplayName("Khách MoovOS (không theo luật Lite) bị TALENT_UNLOCK_LITE_ONLY; hồ sơ không công khai 404 khi mở; không token / token ứng viên bị chặn")
    void unlockAccessRules() throws Exception {
        Partner moovos = moovosWithAddon();
        TalentProfile t = publicTutor();
        MvcResult res = unlock(moovos, t, "{\"confirmCharge\":true}");
        assertThat(res.getResponse().getStatus()).isEqualTo(400);
        assertThat(code(body(res))).isEqualTo("TALENT_UNLOCK_LITE_ONLY");
        assertThat(body(res)).doesNotContain(PHONE);

        Partner org = lite();
        fund(org, 100);
        TalentProfile hidden = tutor("Lê Văn Cường", false, true);
        hidden.setPublicSlug("t-hid-" + uid());
        profileRepository.save(hidden);
        assertThat(unlock(org, hidden, "{\"confirmCharge\":true}").getResponse().getStatus()).isEqualTo(404);
        assertThat(balanceMinor(org)).isEqualTo(100_000);

        assertThat(mockMvc.perform(post("/api/talent/employer/tutors/" + t.getPublicSlug() + "/unlock")).andReturn()
                .getResponse().getStatus()).isEqualTo(401);
        assertThat(mockMvc.perform(post("/api/talent/employer/tutors/" + t.getPublicSlug() + "/unlock")
                .header("Authorization", candidateBearer(t))).andReturn().getResponse().getStatus()).isEqualTo(401);
    }

    // ───────────────────────────── mời ứng tuyển ─────────────────────────────

    @Test
    @DisplayName("Mời ứng tuyển: miễn phí, gửi email song ngữ có link tin, gửi lại không tạo lời mời / email thứ hai")
    void inviteIsFreeAndEmails() throws Exception {
        Partner org = lite();
        TalentProfile t = publicTutor();
        JobPost job = job(org, JobPostStatus.PUBLISHED);

        MvcResult res = invite(org, t, job.getId());

        assertThat(res.getResponse().getStatus()).isEqualTo(200);
        assertThat((Boolean) JsonPath.read(body(res), "$.alreadyInvited")).isFalse();
        assertThat(balanceMinor(org)).isZero();
        assertThat(inviteRepository.findByPartnerIdAndTalentProfileIdAndJobPostId(org.getId(), t.getId(), job.getId())).isPresent();
        verify(emailService, timeout(5000)).sendEmail(eq(t.getEmail()), contains(job.getTitle()),
                contains("/viec-lam/" + job.getSlug() + "-" + job.getId()));

        MvcResult again = invite(org, t, job.getId());
        assertThat((Boolean) JsonPath.read(body(again), "$.alreadyInvited")).isTrue();
        assertThat(inviteRepository.count()).isGreaterThanOrEqualTo(1);
        assertThat(inviteRepository.countByPartnerIdAndCreatedAtAfter(org.getId(), LocalDateTime.now().minusHours(1))).isEqualTo(1);
    }

    @Test
    @DisplayName("Mời ứng tuyển: tin phải PUBLISHED và của chính tổ chức; gia sư đã ứng tuyển tin đó thì từ chối; MoovOS bị chặn")
    void inviteRules() throws Exception {
        Partner org = lite();
        TalentProfile t = publicTutor();

        assertThat(code(body(invite(org, t, job(org, JobPostStatus.DRAFT).getId())))).isEqualTo("TALENT_INVITE_JOB_NOT_PUBLISHED");
        Partner other = lite();
        assertThat(invite(org, t, job(other, JobPostStatus.PUBLISHED).getId()).getResponse().getStatus()).isEqualTo(404);

        JobPost applied = job(org, JobPostStatus.PUBLISHED);
        applicationRepository.save(JobApplication.builder().jobPostId(applied.getId()).talentProfileId(t.getId()).build());
        assertThat(code(body(invite(org, t, applied.getId())))).isEqualTo("TALENT_INVITE_ALREADY_APPLIED");

        Partner moovos = moovosWithAddon();
        assertThat(code(body(invite(moovos, t, job(moovos, JobPostStatus.PUBLISHED).getId())))).isEqualTo("TALENT_UNLOCK_LITE_ONLY");
        assertThat(mockMvc.perform(post("/api/talent/employer/tutors/" + t.getPublicSlug() + "/invite")
                .header("Authorization", employerBearer(org)).contentType("application/json").content("{}")).andReturn()
                .getResponse().getStatus()).isEqualTo(400);
    }

    @Test
    @DisplayName("Giới hạn mời: một tổ chức tối đa 20 lời mời mỗi ngày; một gia sư tối đa 10 lời mời mỗi ngày từ mọi tổ chức")
    void inviteRateLimits() throws Exception {
        Partner org = lite();
        TalentProfile target = publicTutor();
        JobPost job = job(org, JobPostStatus.PUBLISHED);
        for (int i = 0; i < 20; i++) {
            inviteRepository.save(TalentInvite.builder().partnerId(org.getId())
                    .talentProfileId(publicTutor().getId()).jobPostId(job.getId()).build());
        }
        MvcResult res = invite(org, target, job.getId());
        assertThat(res.getResponse().getStatus()).isEqualTo(400);
        assertThat(code(body(res))).isEqualTo("TALENT_INVITE_RATE_LIMIT");
        assertThat((Integer) JsonPath.read(body(res), "$.limit")).isEqualTo(20);
        assertThat(inviteRepository.findByPartnerIdAndTalentProfileIdAndJobPostId(org.getId(), target.getId(), job.getId())).isEmpty();

        // Lời mời cũ hơn 24 giờ không tính: 20 lời mời hôm qua + 1 hôm nay vẫn qua.
        Partner veteran = lite();
        JobPost vjob = job(veteran, JobPostStatus.PUBLISHED);
        for (int i = 0; i < 20; i++) {
            TalentInvite old = inviteRepository.save(TalentInvite.builder().partnerId(veteran.getId())
                    .talentProfileId(publicTutor().getId()).jobPostId(vjob.getId()).build());
            jdbc.update("update talent_invites set created_at = ? where id = ?",
                    java.sql.Timestamp.valueOf(LocalDateTime.now().minusHours(30)), old.getId());
        }
        assertThat(invite(veteran, publicTutor(), vjob.getId()).getResponse().getStatus()).isEqualTo(200);

        TalentProfile popular = publicTutor();
        for (int i = 0; i < 10; i++) {
            Partner o = lite();
            inviteRepository.save(TalentInvite.builder().partnerId(o.getId()).talentProfileId(popular.getId())
                    .jobPostId(job(o, JobPostStatus.PUBLISHED).getId()).build());
        }
        Partner fresh = lite();
        MvcResult tutorLimit = invite(fresh, popular, job(fresh, JobPostStatus.PUBLISHED).getId());
        assertThat(code(body(tutorLimit))).isEqualTo("TALENT_INVITE_TUTOR_LIMIT");
    }

    // ───────────────────────────── riêng tư ─────────────────────────────

    @Test
    @DisplayName("Xoá hồ sơ gia sư: tắt công khai, bỏ slug, xoá dòng mở khoá và lời mời; sổ Credits của tổ chức giữ nguyên; 404 ở /tutors")
    void erasureRemovesPublicFootprint() throws Exception {
        Partner org = lite();
        TalentProfile t = publicTutor();
        String slug = t.getPublicSlug();
        fund(org, 100);
        unlock(org, t, "{\"confirmCharge\":true}");
        invite(org, t, job(org, JobPostStatus.PUBLISHED).getId());
        assertThat(unlockRepository.findByPartnerIdAndTalentProfileId(org.getId(), t.getId())).isPresent();

        mockMvc.perform(delete("/api/talent/me")
                .header("Authorization", candidateBearer(t)).contentType("application/json").content("{\"confirmation\":\"DELETE\"}"))
                .andExpect(status().isNoContent());

        TalentProfile erased = profileRepository.findById(t.getId()).orElseThrow();
        assertThat(erased.isPublicProfile()).isFalse();
        assertThat(erased.getPublicSlug()).isNull();
        assertThat(unlockRepository.findByPartnerIdAndTalentProfileId(org.getId(), t.getId())).isEmpty();
        assertThat(inviteRepository.countByTalentProfileIdAndCreatedAtAfter(t.getId(), LocalDateTime.now().minusDays(1))).isZero();
        assertThat(unlockEntries(org)).isEqualTo(1);
        assertThat(mockMvc.perform(get("/api/public/talent/tutors/" + slug)).andReturn().getResponse().getStatus()).isEqualTo(404);
    }

    // ───────────────────────────── sitemap feed + token chuỗi khác ─────────────────────────────

    @Test
    @DisplayName("Feed slug cho sitemap chỉ có gia sư đang công khai: không công khai, tắt openToWork, chưa có slug đều không xuất hiện; không lộ tên / liên hệ")
    void sitemapSlugsListOnlyVisibleTutors() throws Exception {
        TalentProfile visible = publicTutor();
        TalentProfile notPublic = tutor("Lê Văn Cường", false, true);
        notPublic.setPublicSlug("t-hid-" + uid()); // có slug nhưng không bật công khai
        profileRepository.save(notPublic);
        TalentProfile closed = publicTutor();
        closed.setOpenToWork(false);
        profileRepository.save(closed);

        String json = body(mockMvc.perform(get("/api/public/talent/tutors/slugs")).andExpect(status().isOk()).andReturn());

        assertThat(json).contains(visible.getPublicSlug()).doesNotContain(notPublic.getPublicSlug()).doesNotContain(closed.getPublicSlug());
        assertThat(json).doesNotContain(PHONE).doesNotContain(visible.getEmail()).doesNotContain("Văn An").doesNotContain("cvUrl");
        assertThat((List<String>) JsonPath.read(json, "$[?(@.slug=='" + visible.getPublicSlug() + "')].slug")).containsExactly(visible.getPublicSlug());
        // /slugs không bị route /{slug} nuốt và không phải một hồ sơ.
        assertThat(mockMvc.perform(get("/api/public/talent/tutors/slugs")).andReturn().getResponse().getContentType()).contains("json");
    }

    @Test
    @DisplayName("Token chuỗi khác (nhà tuyển dụng Talent, trung tâm MoovOS, admin hệ thống) trên /api/public/talent/tutors* và slugs: 200 như khách, không 401")
    void foreignChainTokensAreAnonymousOnPublicTutorEndpoints() throws Exception {
        TalentProfile t = publicTutor();
        List<String> tokens = List.of(employerBearer(lite()), employerBearer(moovosWithAddon()),
                bearer(ownerUserOf(rootCenter("MoovOS " + uid()))), bearer(user("sysadmin", com.moovpark.moovparkbackend.models.enums.UserRole.SYSTEM_ADMIN)));
        for (String auth : tokens) {
            for (String path : List.of("/api/public/talent/tutors", "/api/public/talent/tutors/slugs",
                    "/api/public/talent/tutors/" + t.getPublicSlug(), "/api/public/talent/classes", "/api/public/talent/classes/slugs")) {
                assertThat(mockMvc.perform(get(path).header("Authorization", auth)).andReturn().getResponse().getStatus())
                        .as("%s with a foreign-chain token", path).isEqualTo(200);
            }
        }
        // Token rác vẫn là 401 (chỉ token ký đúng của chuỗi khác mới coi là khách).
        assertThat(mockMvc.perform(get("/api/public/talent/tutors").header("Authorization", "Bearer not.a.jwt")).andReturn()
                .getResponse().getStatus()).isEqualTo(401);
    }
}
