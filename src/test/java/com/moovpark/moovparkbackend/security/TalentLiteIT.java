package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.dto.request.TalentEmployerRequests.SignupRequest;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.JobApplication;
import com.moovpark.moovparkbackend.models.JobCategory;
import com.moovpark.moovparkbackend.models.JobPost;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.TalentEmployerMember;
import com.moovpark.moovparkbackend.models.TalentProfile;
import com.moovpark.moovparkbackend.models.enums.ApplicationStage;
import com.moovpark.moovparkbackend.models.enums.EmploymentType;
import com.moovpark.moovparkbackend.models.enums.FlexibleAddonCode;
import com.moovpark.moovparkbackend.models.enums.JobCategoryTrack;
import com.moovpark.moovparkbackend.models.enums.JobPostStatus;
import com.moovpark.moovparkbackend.models.enums.PartnerStatus;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.enums.TalentOrgType;
import com.moovpark.moovparkbackend.models.enums.TenantKind;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.JobApplicationRepository;
import com.moovpark.moovparkbackend.repositories.JobPostRepository;
import com.moovpark.moovparkbackend.repositories.TalentEmployerMemberRepository;
import com.moovpark.moovparkbackend.repositories.TalentOtpCodeRepository;
import com.moovpark.moovparkbackend.repositories.TalentProfileRepository;
import com.moovpark.moovparkbackend.services.FlexibleAddonService;
import com.moovpark.moovparkbackend.services.JobApplicationService;
import com.moovpark.moovparkbackend.services.JobPostService;
import com.moovpark.moovparkbackend.services.TalentAuthService;
import com.moovpark.moovparkbackend.services.talent.JobPostRiskFilter;
import com.moovpark.moovparkbackend.services.talent.TalentEmployerService;
import com.moovpark.moovparkbackend.services.talent.TalentModerationService;
import com.moovpark.moovparkbackend.utils.IdentityBlindIndex;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.data.domain.PageRequest;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Talent Lite (docs/TALENT_PLAN.md Phase 1a–1c): đăng ký OTP, phân quyền token TALENT_EMPLOYER, gửi duyệt + hạn mức
 * 3 tin, hàng duyệt admin, hiện liên hệ từ NEW, tuyển không tạo tài khoản. Add-on Talent mock như TalentHiringRulesIT:
 * mặc định KHÔNG ai có add-on, nên Lite phải tự qua được mọi cổng.
 */
class TalentLiteIT extends RoleAuditTestSupport {

    @MockBean FlexibleAddonService flexibleAddonService;
    @MockBean com.moovpark.moovparkbackend.services.security.BotVerificationService bots;
    @Autowired com.fasterxml.jackson.databind.ObjectMapper objectMapper;

    @Autowired TalentEmployerService employers;
    @Autowired TalentAuthService talentAuth;
    @Autowired TalentOtpCodeRepository otpRepository;
    @Autowired TalentEmployerMemberRepository memberRepository;
    @Autowired JobPostService jobPosts;
    @Autowired JobPostRepository jobPostRepository;
    @Autowired JobApplicationService applications;
    @Autowired JobApplicationRepository applicationRepository;
    @Autowired TalentProfileRepository profileRepository;
    @Autowired TalentModerationService moderation;
    @Autowired com.moovpark.moovparkbackend.repositories.TalentParentRequestRepository parentRequests;
    @Autowired org.springframework.jdbc.core.JdbcTemplate jdbc;

    // ───────────────────────────── fixtures ─────────────────────────────

    private static String phone() {
        return "09" + ThreadLocalRandom.current().nextInt(10_000_000, 99_999_999);
    }

    private String otpFor(String email) {
        talentAuth.requestOtp(email);
        return otpRepository.findTopByEmailOrderByCreatedAtDesc(email).orElseThrow().getCode();
    }

    private SignupRequest signup(String email, String code, String phone, String taxCode) {
        return new SignupRequest(email, code, "Trung tâm " + uid(), TalentOrgType.TUTOR_CENTER, phone,
                "12 Lê Lợi", "Hồ Chí Minh", "VN", taxCode);
    }

    /** Tổ chức Lite + thành viên đăng nhập, tạo thẳng qua repo (nhanh hơn đi OTP ở mọi test). */
    private Partner liteOrg(boolean verified) {
        String email = "lite-" + uid() + "@test.local";
        Partner org = partnerRepository.save(Partner.builder()
                .name("Lite " + uid()).type(PartnerType.CENTER).tenantKind(TenantKind.TALENT_LITE)
                .orgType(TalentOrgType.CENTER).status(PartnerStatus.ACTIVATE).email(email).slug("lite-" + uid())
                .verifiedAt(verified ? LocalDateTime.now() : null).build());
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
                .groupCode("TEACHING").code("LITE-" + uid()).slug("lite-" + uid()).name("Tutor " + uid())
                .track(JobCategoryTrack.TEACHER).needsSystemAccount(true).isActive(true).build());
    }

    /** Tin DRAFT với mô tả riêng (uid) để không đụng cờ DUPLICATE_CONTENT giữa các test. */
    private JobPost draft(Partner org, String description) {
        return jobPostRepository.save(JobPost.builder()
                .partnerId(org.getId()).jobCategoryId(category().getId()).title("Gia sư Toán " + uid())
                .slug("lite-job-" + uid()).employmentType(EmploymentType.PART_TIME).country("VN")
                .description(description).status(JobPostStatus.DRAFT).build());
    }

    private JobPost cleanDraft(Partner org) {
        // Mô tả "sạch" phải không chứa chữ số ngẫu nhiên: hai uid hex cạnh nhau đôi khi ghép thành chuỗi giống SĐT
        // (regex cho phép cách bằng dấu cách) → bị gắn cờ CONTACT_IN_TEXT, test chập chờn. Đổi số thành chữ.
        return draft(org, "Dạy kèm Toán lớp 9 tại nhà học sinh, ba buổi mỗi tuần, mã lớp " + lettersOnly(uid()) + " " + lettersOnly(uid()));
    }

    private static String lettersOnly(String s) {
        StringBuilder sb = new StringBuilder();
        for (char c : s.toCharArray()) sb.append(Character.isDigit(c) ? (char) ('g' + (c - '0')) : c); // 0-9 → g-p, giữ nguyên độ duy nhất
        return sb.toString();
    }

    private TalentProfile candidate() {
        return profileRepository.save(TalentProfile.builder()
                .email("cand-" + uid() + "@test.local").fullName("Ứng viên " + uid()).phone("0912345678")
                .cvUrl("/uploads/cv-" + uid() + ".pdf").build());
    }

    private com.moovpark.moovparkbackend.dto.request.JobPostRequests.UpdateJobPostRequest descriptionUpdate(String description)
            throws Exception {
        return objectMapper.readValue(objectMapper.writeValueAsString(Map.of("description", description)),
                com.moovpark.moovparkbackend.dto.request.JobPostRequests.UpdateJobPostRequest.class);
    }

    private static void assertCode(Throwable e, String code) {
        assertThat(e).isInstanceOf(BusinessException.class);
        assertThat(((BusinessException) e).getErrorCode()).isEqualTo(code);
    }

    // ───────────────────────────── 1a: đăng ký / đăng nhập ─────────────────────────────

    @Test
    @DisplayName("Đăng ký qua HTTP trả token TALENT_EMPLOYER; /me có hạn mức 3 tin")
    void signupOverHttpAndMe() throws Exception {
        String email = "signup-" + uid() + "@test.local";
        mockMvc.perform(post("/api/talent/employer/auth/request-otp").contentType("application/json")
                        .content("{\"email\":\"" + email + "\",\"turnstileToken\":\"t\"}"))
                .andExpect(status().isOk());
        String code = otpRepository.findTopByEmailOrderByCreatedAtDesc(email).orElseThrow().getCode();

        var result = mockMvc.perform(post("/api/talent/employer/auth/signup").contentType("application/json")
                .content("{\"email\":\"" + email + "\",\"code\":\"" + code + "\",\"orgName\":\"Gia Sư Ánh Dương\","
                        + "\"orgType\":\"TUTOR_CENTER\",\"phone\":\"" + phone() + "\",\"address\":\"1 Lê Lợi\","
                        + "\"province\":\"Hà Nội\",\"country\":\"vn\"}")).andReturn();
        assertThat(result.getResponse().getStatus()).isEqualTo(200);
        String token = com.jayway.jsonpath.JsonPath.read(body(result), "$.accessToken");
        Integer partnerId = com.jayway.jsonpath.JsonPath.read(body(result), "$.partnerId");

        Partner org = partnerRepository.findById(partnerId).orElseThrow();
        assertThat(org.isTalentLite()).isTrue();
        assertThat(org.getUserId()).isNull();
        assertThat(org.getCountry()).isEqualTo("VN");

        var me = mockMvc.perform(get("/api/talent/employer/me").header("Authorization", "Bearer " + token)).andReturn();
        assertThat(me.getResponse().getStatus()).isEqualTo(200);
        assertThat(body(me)).contains("\"freeActiveLimit\":3").contains("\"activeCount\":0").contains("\"verified\":false");
    }

    @Test
    @DisplayName("Đăng nhập email chưa có tổ chức: TALENT_EMPLOYER_NOT_FOUND, mã chưa bị tiêu nên đăng ký tiếp được")
    void loginWithoutOrgKeepsCodeForSignup() {
        String email = "nologin-" + uid() + "@test.local";
        String code = otpFor(email);
        assertThatThrownBy(() -> employers.login(email, code))
                .satisfies(e -> assertCode(e, TalentEmployerService.EMPLOYER_NOT_FOUND));

        var result = employers.signup(signup(email, code, phone(), null));
        assertThat(result.accessToken()).isNotBlank();
        // Mã đã tiêu sau đăng ký.
        assertThatThrownBy(() -> employers.login(email, code)).isInstanceOf(BusinessException.class);
        // Mã mới thì đăng nhập được.
        assertThat(employers.login(email, otpFor2(email)).partnerId()).isEqualTo(result.partnerId());
    }

    /** Cooldown gửi lại 60 giây: test lùi mốc tạo của mã cũ thay vì chờ. */
    private String otpFor2(String email) {
        // created_at là @CreatedDate updatable=false: JPA không ghi lại được, phải sửa thẳng bằng SQL.
        jdbc.update("UPDATE talent_otp_codes SET created_at = now() - interval '2 minutes' WHERE email_hash = ?",
                IdentityBlindIndex.hashOf(email));
        return otpFor(email);
    }

    @Test
    @DisplayName("Chống lách hạn mức: trùng email, trùng SĐT (khác định dạng +84) hay trùng MST đều bị chặn")
    void signupRejectsDuplicates() {
        String phone = phone();
        String taxCode = "0" + ThreadLocalRandom.current().nextLong(100_000_000L, 999_999_999L);
        String first = "dup-" + uid() + "@test.local";
        employers.signup(signup(first, otpFor(first), phone, taxCode));

        assertThatThrownBy(() -> employers.signup(signup(first, otpFor2(first), phone(), null)))
                .satisfies(e -> assertCode(e, TalentEmployerService.EMPLOYER_EXISTS));

        String second = "dup2-" + uid() + "@test.local";
        String code = otpFor(second);
        String samePhoneIntl = "+84 " + phone.substring(1, 4) + " " + phone.substring(4);
        assertThatThrownBy(() -> employers.signup(signup(second, code, samePhoneIntl, null)))
                .satisfies(e -> assertCode(e, TalentEmployerService.PHONE_TAKEN));
        assertThatThrownBy(() -> employers.signup(signup(second, code, phone(), " " + taxCode.toLowerCase() + " ")))
                .satisfies(e -> assertCode(e, TalentEmployerService.TAX_CODE_TAKEN));
        // Lỗi nghiệp vụ không tiêu mã: sửa lại thông tin rồi gửi tiếp được.
        assertThat(employers.signup(signup(second, code, phone(), null)).partnerId()).isNotNull();
    }

    // ───────────────────────────── phân quyền ─────────────────────────────

    @Test
    @DisplayName("Token ứng viên TALENT không dùng được route nhà tuyển dụng, và ngược lại; Lite không vào /api/partner hay admin")
    void tokensDoNotCrossChains() throws Exception {
        Partner org = liteOrg(false);
        TalentProfile profile = candidate();
        String talent = "Bearer " + jwtService.generateTokenForSubject(profile.getEmail(),
                Map.of("role", "TALENT", "userType", "TALENT", "profileId", profile.getId(), "email", profile.getEmail()));
        String employer = employerBearer(org);

        assertThat(mockMvc.perform(get("/api/talent/employer/me").header("Authorization", talent))
                .andReturn().getResponse().getStatus()).isEqualTo(401);
        assertThat(mockMvc.perform(get("/api/talent/employer/me")).andReturn().getResponse().getStatus()).isEqualTo(401);
        assertThat(mockMvc.perform(get("/api/talent/employer/me").header("Authorization", employer))
                .andReturn().getResponse().getStatus()).isEqualTo(200);

        assertThat(mockMvc.perform(get("/api/talent/me").header("Authorization", employer))
                .andReturn().getResponse().getStatus()).isEqualTo(401);
        assertThat(mockMvc.perform(get("/api/partner/job-posts").header("Authorization", employer))
                .andReturn().getResponse().getStatus()).isEqualTo(401);
        assertThat(mockMvc.perform(get("/api/admin/talent/moderation/job-posts").header("Authorization", employer))
                .andReturn().getResponse().getStatus()).isEqualTo(401);

        // Cùng email vừa là ứng viên vừa là nhà tuyển dụng: token ứng viên vẫn không thành token nhà tuyển dụng.
        profileRepository.save(TalentProfile.builder().email(org.getEmail()).fullName("Same person").build());
        String sameEmailTalent = "Bearer " + jwtService.generateTokenForSubject(org.getEmail(),
                Map.of("role", "TALENT", "userType", "TALENT", "email", org.getEmail()));
        assertThat(mockMvc.perform(get("/api/talent/employer/me").header("Authorization", sameEmailTalent))
                .andReturn().getResponse().getStatus()).isEqualTo(401);
    }

    @Test
    @DisplayName("Ứng viên đã đăng nhập xem tin công khai với token TALENT: 200 như khách; token rác vẫn 401")
    void publicEndpointsIgnoreTalentToken() throws Exception {
        TalentProfile profile = candidate();
        String talent = "Bearer " + jwtService.generateTokenForSubject(profile.getEmail(),
                Map.of("role", "TALENT", "userType", "TALENT", "profileId", profile.getId(), "email", profile.getEmail()));

        assertThat(mockMvc.perform(get("/api/public/job-posts").header("Authorization", talent))
                .andReturn().getResponse().getStatus()).isEqualTo(200);
        assertThat(mockMvc.perform(get("/api/public/job-posts").header("Authorization", "Bearer abc.def.ghi"))
                .andReturn().getResponse().getStatus()).isEqualTo(401);
    }

    @Test
    @DisplayName("Tổ chức Lite bị khoá: token còn hạn cũng bị 401")
    void suspendedOrgIsLockedOut() throws Exception {
        Partner org = liteOrg(false);
        org.setStatus(PartnerStatus.SUSPENDED);
        partnerRepository.save(org);
        assertThat(mockMvc.perform(get("/api/talent/employer/me").header("Authorization", employerBearer(org)))
                .andReturn().getResponse().getStatus()).isEqualTo(401);
    }

    @Test
    @DisplayName("Lite bị loại khỏi danh sách trung tâm của admin hệ thống")
    void liteIsHiddenFromSystemCenterList() throws Exception {
        Partner org = liteOrg(false);
        var admin = user("sysadmin", UserRole.SYSTEM_ADMIN);
        var res = mockMvc.perform(get("/api/partners/admin/centers").header("Authorization", bearer(admin))).andReturn();
        assertThat(res.getResponse().getStatus()).isEqualTo(200);
        assertThat(body(res)).doesNotContain(org.getName());
    }

    // ───────────────────────────── 1b/1c: gửi duyệt + hạn mức ─────────────────────────────

    @Test
    @DisplayName("Tạo tin qua route nhà tuyển dụng không cần add-on; gửi thì vào PENDING_REVIEW (chưa xác minh)")
    void createAndSubmitOverHttp() throws Exception {
        Partner org = liteOrg(false);
        String auth = employerBearer(org);
        var created = mockMvc.perform(post("/api/talent/employer/job-posts").header("Authorization", auth)
                .contentType("application/json")
                .content("{\"jobCategoryId\":" + category().getId() + ",\"title\":\"Gia sư Anh " + uid()
                        + "\",\"employmentType\":\"PART_TIME\",\"country\":\"VN\",\"description\":\"Dạy tiếng Anh giao tiếp "
                        + uid() + " cho học sinh tiểu học, hai buổi mỗi tuần.\"}")).andReturn();
        assertThat(created.getResponse().getStatus()).isEqualTo(200);
        Integer id = com.jayway.jsonpath.JsonPath.read(body(created), "$.id");

        var submitted = mockMvc.perform(post("/api/talent/employer/job-posts/" + id + "/submit").header("Authorization", auth))
                .andReturn();
        assertThat(submitted.getResponse().getStatus()).isEqualTo(200);
        assertThat(body(submitted)).contains("\"status\":\"PENDING_REVIEW\"");
    }

    @Test
    @DisplayName("Đã xác minh + tin sạch: đăng ngay; đã xác minh nhưng bị gắn cờ: vào hàng duyệt kèm cờ")
    void verifiedCleanPostsPublishImmediately() {
        Partner org = liteOrg(true);
        var clean = jobPosts.submitJobPost(cleanDraft(org).getId(), org.getId());
        assertThat(clean.status()).isEqualTo(JobPostStatus.PUBLISHED);
        assertThat(clean.riskFlags()).isEmpty();

        JobPost dirty = draft(org, "Lớp Toán " + uid() + ", gia sư đóng phí hồ sơ 200k, liên hệ Zalo 0901234567");
        var flagged = jobPosts.submitJobPost(dirty.getId(), org.getId());
        assertThat(flagged.status()).isEqualTo(JobPostStatus.PENDING_REVIEW);
        assertThat(flagged.riskFlags()).extracting(JobPostRiskFilter.RiskFlag::code)
                .contains(JobPostRiskFilter.CONTACT_IN_TEXT, JobPostRiskFilter.UPFRONT_FEE);
    }

    @Test
    @DisplayName("Mô tả trùng tin khác (đơn vị khác) trong 30 ngày: gắn DUPLICATE_CONTENT")
    void duplicateDescriptionIsFlagged() {
        String text = "Tuyển gia sư Hoá lớp 11 khu Cầu Giấy, dạy tối thứ ba và thứ năm " + uid();
        Partner a = liteOrg(true);
        Partner b = liteOrg(true);
        assertThat(jobPosts.submitJobPost(draft(a, text).getId(), a.getId()).status()).isEqualTo(JobPostStatus.PUBLISHED);
        var copy = jobPosts.submitJobPost(draft(b, text.toUpperCase()).getId(), b.getId());
        assertThat(copy.status()).isEqualTo(JobPostStatus.PENDING_REVIEW);
        assertThat(copy.riskFlags()).extracting(JobPostRiskFilter.RiskFlag::code).containsExactly(JobPostRiskFilter.DUPLICATE_CONTENT);
    }

    @Test
    @DisplayName("Hạn mức: 3 tin PUBLISHED/PENDING_REVIEW; tin thứ 4 bị TALENT_LITE_FREE_QUOTA_REACHED; đóng một tin thì gửi tiếp được")
    void freeQuotaOfThreeActivePosts() {
        Partner org = liteOrg(false);
        JobPost first = cleanDraft(org);
        jobPosts.submitJobPost(first.getId(), org.getId());
        jobPosts.submitJobPost(cleanDraft(org).getId(), org.getId());
        jobPosts.submitJobPost(cleanDraft(org).getId(), org.getId());
        // Gửi lại tin đang chờ duyệt không đếm thêm.
        jobPosts.submitJobPost(first.getId(), org.getId());

        JobPost fourth = cleanDraft(org);
        assertThatThrownBy(() -> jobPosts.submitJobPost(fourth.getId(), org.getId()))
                .satisfies(e -> assertCode(e, JobPostService.LITE_FREE_QUOTA_REACHED));
        assertThat(jobPostRepository.findById(fourth.getId()).orElseThrow().getStatus()).isEqualTo(JobPostStatus.DRAFT);
        assertThat(employers.me(org.getId()).quota().activeCount()).isEqualTo(3);

        jobPosts.closeJobPost(first.getId(), org.getId());
        assertThat(jobPosts.submitJobPost(fourth.getId(), org.getId()).status()).isEqualTo(JobPostStatus.PENDING_REVIEW);
    }

    @Test
    @DisplayName("Lite sửa nội dung tin đang chạy: quay lại hàng duyệt")
    void editingPublishedLitePostSendsItBackToReview() throws Exception {
        Partner org = liteOrg(false);
        JobPost post = cleanDraft(org);
        jobPosts.submitJobPost(post.getId(), org.getId());
        moderation.approve(post.getId(), null);
        assertThat(jobPostRepository.findById(post.getId()).orElseThrow().getStatus()).isEqualTo(JobPostStatus.PUBLISHED);

        var update = descriptionUpdate("Mô tả mới " + uid() + ", gọi 0987654321");
        assertThat(jobPosts.updateJobPost(post.getId(), update, org.getId()).status()).isEqualTo(JobPostStatus.PENDING_REVIEW);
    }

    // ───────────────────────────── hàng duyệt admin ─────────────────────────────

    @Test
    @DisplayName("Admin: hàng duyệt kèm cờ + tổ chức; duyệt → PUBLISHED; từ chối → REJECTED + email; sửa rồi gửi lại được")
    void moderationFlow() throws Exception {
        Partner org = liteOrg(false);
        JobPost post = draft(org, "Lớp Lý " + uid() + " cần gia sư, phí nhận lớp 500k đóng trước");
        jobPosts.submitJobPost(post.getId(), org.getId());

        var admin = user("sysadmin", UserRole.SYSTEM_ADMIN);
        var queue = mockMvc.perform(get("/api/admin/talent/moderation/job-posts?size=200").header("Authorization", bearer(admin)))
                .andReturn();
        assertThat(queue.getResponse().getStatus()).isEqualTo(200);
        assertThat(body(queue)).contains(post.getSlug()).contains("UPFRONT_FEE").contains("\"tenantKind\":\"TALENT_LITE\"");

        var center = rootCenter("NotAdmin");
        assertThat(mockMvc.perform(get("/api/admin/talent/moderation/job-posts").header("Authorization", bearer(ownerUserOf(center))))
                .andReturn().getResponse().getStatus()).isEqualTo(403);

        var rejected = mockMvc.perform(post("/api/admin/talent/moderation/job-posts/" + post.getId() + "/reject")
                .header("Authorization", bearer(admin)).contentType("application/json")
                .content("{\"reason\":\"Thu phí <trước> khi nhận lớp\"}")).andReturn();
        assertThat(rejected.getResponse().getStatus()).isEqualTo(200);
        JobPost afterReject = jobPostRepository.findById(post.getId()).orElseThrow();
        assertThat(afterReject.getStatus()).isEqualTo(JobPostStatus.REJECTED);
        assertThat(afterReject.getReviewedBy()).isEqualTo(admin.getId());
        verify(emailService, timeout(5000)).sendEmail(eq(org.getEmail()), contains(post.getTitle()),
                contains("Thu phí &lt;trước&gt; khi nhận lớp"));

        // Sửa bỏ khoản thu trước rồi gửi lại: vào hàng duyệt, lý do cũ bị xoá.
        var update = descriptionUpdate(
                "Lớp Lý " + uid() + " cần gia sư, phí nhận lớp 30% lương tháng đầu, đóng sau khi nhận lớp.");
        jobPosts.updateJobPost(post.getId(), update, org.getId());
        var resubmitted = jobPosts.submitJobPost(post.getId(), org.getId());
        assertThat(resubmitted.status()).isEqualTo(JobPostStatus.PENDING_REVIEW);
        assertThat(resubmitted.rejectionReason()).isNull();
        assertThat(resubmitted.riskFlags()).isEmpty();

        var approved = mockMvc.perform(post("/api/admin/talent/moderation/job-posts/" + post.getId() + "/approve")
                .header("Authorization", bearer(admin))).andReturn();
        assertThat(approved.getResponse().getStatus()).isEqualTo(200);
        assertThat(jobPostRepository.findById(post.getId()).orElseThrow().getStatus()).isEqualTo(JobPostStatus.PUBLISHED);
    }

    @Test
    @DisplayName("MoovOS vẫn đăng thẳng, nhưng bộ lọc chạy ngầm và lưu cờ")
    void moovosPublishStillImmediateButFlagged() {
        Partner center = rootCenter("MoovOS");
        when(flexibleAddonService.hasEntitlement(center.getId(), FlexibleAddonCode.TALENT_NETWORK)).thenReturn(true);
        JobPost post = draft(center, "Giáo viên tiếng Anh " + uid() + ", liên hệ zalo cô Hoa");
        jobPosts.publishJobPost(post.getId(), center.getId());
        JobPost saved = jobPostRepository.findById(post.getId()).orElseThrow();
        assertThat(saved.getStatus()).isEqualTo(JobPostStatus.PUBLISHED);
        assertThat(JobPostRiskFilter.fromJson(saved.getRiskFlags())).extracting(JobPostRiskFilter.RiskFlag::code)
                .containsExactly(JobPostRiskFilter.CONTACT_IN_TEXT);
        assertThatThrownBy(() -> jobPosts.submitJobPost(post.getId(), center.getId())).isInstanceOf(BusinessException.class);
    }

    // ───────────────────────────── công khai + ứng viên ─────────────────────────────

    @Test
    @DisplayName("Huy hiệu Verified Partner công khai: tổ chức Lite chưa xác minh không có, đã xác minh GPKD thì có")
    void verifiedBadgeFollowsVerification() {
        Partner unverifiedOrg = liteOrg(false);
        JobPost unverifiedPost = cleanDraft(unverifiedOrg);
        unverifiedPost.setStatus(JobPostStatus.PUBLISHED);
        jobPostRepository.save(unverifiedPost);
        assertThat(jobPosts.getPublicJobBySlug(unverifiedPost.getSlug()).centerVerified()).isFalse();

        Partner verifiedOrg = liteOrg(true);
        JobPost verifiedPost = cleanDraft(verifiedOrg);
        verifiedPost.setStatus(JobPostStatus.PUBLISHED);
        jobPostRepository.save(verifiedPost);
        assertThat(jobPosts.getPublicJobBySlug(verifiedPost.getSlug()).centerVerified()).isTrue();
    }

    @Test
    @DisplayName("Tin Lite đã duyệt hiện công khai không cần add-on, ứng viên nộp được; liên hệ hiện ngay từ NEW")
    void publicListingApplyAndContactRule() throws Exception {
        Partner org = liteOrg(true);
        var detail = jobPosts.submitJobPost(cleanDraft(org).getId(), org.getId());
        assertThat(jobPosts.getPublicJobBySlug(detail.slug()).title()).isEqualTo(detail.title());

        TalentProfile profile = candidate();
        applications.apply(detail.slug(), profile.getEmail(), null);
        JobApplication application = applicationRepository.findAll().stream()
                .filter(a -> a.getTalentProfileId().equals(profile.getId())).findFirst().orElseThrow();

        var res = mockMvc.perform(get("/api/talent/employer/job-posts/" + detail.id() + "/applications")
                .header("Authorization", employerBearer(org))).andReturn();
        assertThat(res.getResponse().getStatus()).isEqualTo(200);
        assertThat(body(res)).contains(profile.getEmail()).contains("0912345678").contains("\"contactHidden\":false");

        // MoovOS giữ luật cũ: NEW vẫn che.
        Partner center = rootCenter("Masked");
        when(flexibleAddonService.hasEntitlement(center.getId(), FlexibleAddonCode.TALENT_NETWORK)).thenReturn(true);
        JobPost moovos = cleanDraft(center);
        moovos.setStatus(JobPostStatus.PUBLISHED);
        jobPostRepository.save(moovos);
        applicationRepository.save(JobApplication.builder().jobPostId(moovos.getId()).talentProfileId(profile.getId()).build());
        var masked = applications.listApplications(moovos.getId(), center.getId(), PageRequest.of(0, 10)).getContent().get(0);
        assertThat(masked.email()).isNull();
        assertThat(application.getStage()).isEqualTo(ApplicationStage.NEW);
    }

    @Test
    @DisplayName("Lite: kéo sang HIRED bị chặn; /hire chỉ đánh dấu HIRED, không tạo tài khoản; hire() MoovOS bị chặn cho Lite")
    void liteHireOnlyMarksHired() throws Exception {
        Partner org = liteOrg(true);
        var detail = jobPosts.submitJobPost(cleanDraft(org).getId(), org.getId());
        TalentProfile profile = candidate();
        JobApplication application = applicationRepository.save(JobApplication.builder()
                .jobPostId(detail.id()).talentProfileId(profile.getId()).build());
        String auth = employerBearer(org);

        var toHired = mockMvc.perform(patch("/api/talent/employer/applications/" + application.getId() + "/stage").header("Authorization", auth)
                .contentType("application/json").content("{\"stage\":\"HIRED\"}")).andReturn();
        assertThat(toHired.getResponse().getStatus()).isEqualTo(400);
        assertThat(body(toHired)).contains("USE_HIRE_ENDPOINT");

        var toScreening = mockMvc.perform(patch("/api/talent/employer/applications/" + application.getId() + "/stage").header("Authorization", auth)
                .contentType("application/json").content("{\"stage\":\"SCREENING\"}")).andReturn();
        assertThat(toScreening.getResponse().getStatus()).isEqualTo(204);

        assertThatThrownBy(() -> applications.hire(detail.id(), application.getId(), org.getId(), null, true, null, null))
                .satisfies(e -> assertCode(e, "TALENT_LITE_USE_MARK_HIRED"));

        var hired = mockMvc.perform(post("/api/talent/employer/applications/" + application.getId() + "/hire")
                .header("Authorization", auth)).andReturn();
        assertThat(hired.getResponse().getStatus()).isEqualTo(204);
        assertThat(applicationRepository.findById(application.getId()).orElseThrow().getStage()).isEqualTo(ApplicationStage.HIRED);
        assertThat(userRepository.findByEmail(profile.getEmail())).isEmpty();

        // Tổ chức khác không đụng được hồ sơ này.
        Partner other = liteOrg(true);
        assertThat(mockMvc.perform(post("/api/talent/employer/applications/" + application.getId() + "/hire")
                .header("Authorization", employerBearer(other))).andReturn().getResponse().getStatus()).isEqualTo(404);
    }

    @Test
    @org.junit.jupiter.api.DisplayName("Yêu cầu phụ huynh: Lite thấy hộp thư của mình, tổ chức khác không nhận được, nhận → tin nháp, từ chối được")
    void liteOrgHandlesParentRequests() throws Exception {
        Partner org = liteOrg(true);
        Partner other = liteOrg(true);
        var accepted = parentRequests.save(com.moovpark.moovparkbackend.models.TalentParentRequest.builder().partnerId(org.getId())
                .parentName("Phu huynh " + uid()).parentPhone("0909123456").subject("MATH").gradeLevel("GRADE_9")
                .schedule("T3 T5 toi").location("Quan 7").budget("250000/buoi").consentedAt(java.time.LocalDateTime.now()).build());
        var rejected = parentRequests.save(com.moovpark.moovparkbackend.models.TalentParentRequest.builder().partnerId(org.getId())
                .parentName("Phu huynh " + uid()).parentPhone("0909123457").subject("ENGLISH").gradeLevel("GRADE_4")
                .schedule("T7").location("Phu Nhuan").budget("200000/buoi").consentedAt(java.time.LocalDateTime.now()).build());

        mockMvc.perform(get("/api/talent/employer/parent-requests").header("Authorization", employerBearer(org)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2));
        mockMvc.perform(get("/api/talent/employer/parent-requests").header("Authorization", employerBearer(other)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0));
        mockMvc.perform(get("/api/talent/employer/parent-requests")).andExpect(status().isUnauthorized());

        String payload = "{\"jobCategoryId\":" + category().getId() + ",\"title\":\"Gia su Toan 9\",\"employmentType\":\"PART_TIME\",\"country\":\"VN\"}";
        String acceptUrl = "/api/talent/employer/parent-requests/" + accepted.getId() + "/accept";
        mockMvc.perform(post(acceptUrl).header("Authorization", employerBearer(other)).contentType("application/json").content(payload))
                .andExpect(status().isNotFound());
        long before = jobPostRepository.count();
        mockMvc.perform(post(acceptUrl).header("Authorization", employerBearer(org)).contentType("application/json").content(payload))
                .andExpect(status().isOk());
        assertThat(jobPostRepository.count()).isEqualTo(before + 1);
        // Nhận lần hai bị chặn, không tạo thêm tin.
        mockMvc.perform(post(acceptUrl).header("Authorization", employerBearer(org)).contentType("application/json").content(payload))
                .andExpect(status().is4xxClientError());
        assertThat(jobPostRepository.count()).isEqualTo(before + 1);

        mockMvc.perform(post("/api/talent/employer/parent-requests/" + rejected.getId() + "/reject").header("Authorization", employerBearer(org)))
                .andExpect(status().isNoContent());
        assertThat(parentRequests.findById(rejected.getId()).orElseThrow().getStatus()).isEqualTo("REJECTED");
    }
}
