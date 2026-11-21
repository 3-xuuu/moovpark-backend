package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.JobCategory;
import com.moovpark.moovparkbackend.models.JobPost;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.TalentClass;
import com.moovpark.moovparkbackend.models.TalentEmployerMember;
import com.moovpark.moovparkbackend.models.TalentProfile;
import com.moovpark.moovparkbackend.models.enums.EmploymentType;
import com.moovpark.moovparkbackend.models.enums.JobCategoryTrack;
import com.moovpark.moovparkbackend.models.enums.JobPostStatus;
import com.moovpark.moovparkbackend.models.enums.PartnerStatus;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.enums.SalaryUnit;
import com.moovpark.moovparkbackend.models.enums.TalentClassStatus;
import com.moovpark.moovparkbackend.models.enums.TalentOrgType;
import com.moovpark.moovparkbackend.models.enums.TenantKind;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.JobPostRepository;
import com.moovpark.moovparkbackend.repositories.TalentClassRepository;
import com.moovpark.moovparkbackend.repositories.TalentEmployerMemberRepository;
import com.moovpark.moovparkbackend.repositories.TalentProfileRepository;
import com.moovpark.moovparkbackend.services.LeadIntakeRateLimiter;
import com.moovpark.moovparkbackend.utils.IdentityBlindIndex;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDateTime;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Nút báo cáo Talent (docs/TALENT_PLAN.md Phase 1): đủ 3 người báo cáo khác nhau thì tin / hồ sơ gia sư / lớp tự ẩn chờ admin,
 * báo cáo lặp của cùng một IP không tính thêm, admin bỏ qua báo cáo thì hồ sơ hiện lại, admin khoá tổ chức Lite thì tin rời
 * công khai và token cũ không ghi được, khách không vào được route admin.
 */
class TalentReportIT extends RoleAuditTestSupport {

    @Autowired JobPostRepository jobPostRepository;
    @Autowired TalentProfileRepository profileRepository;
    @Autowired TalentClassRepository classRepository;
    @Autowired TalentEmployerMemberRepository memberRepository;
    @Autowired LeadIntakeRateLimiter limiter;

    private int ipCounter = 10;

    private Partner lite() {
        String email = "lite-" + uid() + "@test.local";
        Partner org = partnerRepository.save(Partner.builder().name("Lite " + uid()).type(PartnerType.CENTER)
                .tenantKind(TenantKind.TALENT_LITE).orgType(TalentOrgType.CENTER).status(PartnerStatus.ACTIVATE)
                .email(email).slug("lite-" + uid()).country("VN").build());
        memberRepository.save(TalentEmployerMember.builder().partnerId(org.getId()).email(email)
                .emailHash(IdentityBlindIndex.hashOf(email)).build());
        return org;
    }

    private JobPost publishedJob(Partner org) {
        JobCategory category = jobCategoryRepository.save(JobCategory.builder().groupCode("TEACHING").code("RP-" + uid())
                .slug("rp-" + uid()).name("Tutor " + uid()).track(JobCategoryTrack.TEACHER).needsSystemAccount(true).isActive(true).build());
        return jobPostRepository.save(JobPost.builder().partnerId(org.getId()).jobCategoryId(category.getId())
                .title("Gia sư " + uid()).slug("rp-job-" + uid()).employmentType(EmploymentType.PART_TIME).country("VN")
                .description("Dạy Toán " + uid()).status(JobPostStatus.PUBLISHED).publishedAt(LocalDateTime.now()).build());
    }

    private TalentProfile publicTutor() {
        String id = uid();
        return profileRepository.save(TalentProfile.builder().email("rt-" + id + "@test.local").fullName("Nguyễn Văn An")
                .phone("0987654321").headline("Gia sư " + id).country("VN").province("Hà Nội").subjects("MATH")
                .gradeLevels("LOWER_SECONDARY").teachOnline(true).openToWork(true).publicProfile(true).publicSlug("rt-" + id).build());
    }

    private TalentClass publishedClass() {
        String id = uid();
        return classRepository.save(TalentClass.builder().slug("rc-" + id).subject("MATH").gradeLevels("GRADE_9")
                .scheduleSlots("MON_EVENING").feeAmount(200_000).feeUnit(SalaryUnit.HOUR).parentName("PH").parentPhone("0987654321")
                .parentEmail("ph-" + id + "@test.local").parentEmailHash("h-" + id).consentedAt(LocalDateTime.now())
                .status(TalentClassStatus.PUBLISHED).expiresAt(LocalDateTime.now().plusDays(20)).publishedAt(LocalDateTime.now()).build());
    }

    private int report(String type, String ref, String ip) throws Exception {
        return mockMvc.perform(post("/api/public/talent/reports").contentType("application/json")
                .content("{\"targetType\":\"" + type + "\",\"ref\":\"" + ref + "\",\"reason\":\"SCAM\",\"note\":\"thu phí trước\"}")
                .with(r -> {
                    r.setRemoteAddr(ip);
                    return r;
                })).andReturn().getResponse().getStatus();
    }

    private String nextIp() {
        return "10.20.30." + (ipCounter++);
    }

    @Test
    @DisplayName("Đủ 3 IP khác nhau báo cáo thì tin PUBLISHED về PENDING_REVIEW kèm cờ REPORTED; báo cáo lặp cùng IP không tính")
    void jobPostHidesAtThreshold() throws Exception {
        JobPost job = publishedJob(lite());
        String first = nextIp();
        assertThat(report("JOB_POST", job.getSlug(), first)).isEqualTo(204);
        assertThat(report("JOB_POST", job.getSlug(), first)).isEqualTo(204);
        assertThat(report("JOB_POST", job.getSlug(), nextIp())).isEqualTo(204);
        assertThat(jobPostRepository.findById(job.getId()).orElseThrow().getStatus()).isEqualTo(JobPostStatus.PUBLISHED);

        assertThat(report("JOB_POST", job.getSlug(), nextIp())).isEqualTo(204);
        JobPost hidden = jobPostRepository.findById(job.getId()).orElseThrow();
        assertThat(hidden.getStatus()).isEqualTo(JobPostStatus.PENDING_REVIEW);
        assertThat(hidden.getRiskFlags()).contains("REPORTED");
        // Tin đã ẩn không còn nhận báo cáo mới (404): không ai dò được trạng thái bằng cách báo thêm.
        assertThat(report("JOB_POST", job.getSlug(), nextIp())).isEqualTo(404);
    }

    @Test
    @DisplayName("Hồ sơ gia sư bị ẩn khỏi /tutors khi đủ báo cáo, admin bỏ qua báo cáo thì hiện lại")
    void tutorHidesAndAdminRestores() throws Exception {
        TalentProfile tutor = publicTutor();
        for (int i = 0; i < 3; i++) assertThat(report("TUTOR", tutor.getPublicSlug(), nextIp())).isEqualTo(204);
        assertThat(mockMvc.perform(get("/api/public/talent/tutors/" + tutor.getPublicSlug())).andReturn().getResponse().getStatus()).isEqualTo(404);
        assertThat(profileRepository.findById(tutor.getId()).orElseThrow().isPublicProfile()).isTrue();

        var admin = user("sysadmin", UserRole.SYSTEM_ADMIN);
        String queue = body(mockMvc.perform(get("/api/admin/talent/reports").header("Authorization", bearer(admin))).andReturn());
        assertThat(queue).contains(tutor.getPublicSlug()).contains("\"reports\":3");
        assertThat(mockMvc.perform(post("/api/admin/talent/reports/TUTOR/" + tutor.getId() + "/dismiss")
                .header("Authorization", bearer(admin))).andReturn().getResponse().getStatus()).isEqualTo(204);
        assertThat(mockMvc.perform(get("/api/public/talent/tutors/" + tutor.getPublicSlug())).andReturn().getResponse().getStatus()).isEqualTo(200);
        assertThat(body(mockMvc.perform(get("/api/admin/talent/reports").header("Authorization", bearer(admin))).andReturn()))
                .doesNotContain(tutor.getPublicSlug());
    }

    @Test
    @DisplayName("Lớp phụ huynh đủ báo cáo thì về PENDING_REVIEW")
    void classHidesAtThreshold() throws Exception {
        TalentClass c = publishedClass();
        for (int i = 0; i < 3; i++) assertThat(report("CLASS", c.getSlug(), nextIp())).isEqualTo(204);
        assertThat(classRepository.findById(c.getId()).orElseThrow().getStatus()).isEqualTo(TalentClassStatus.PENDING_REVIEW);
    }

    @Test
    @DisplayName("Kiểu đối tượng lạ bị 400, slug không có bị 404")
    void badInput() throws Exception {
        assertThat(report("USER", "x", nextIp())).isEqualTo(400);
        assertThat(report("JOB_POST", "khong-co-" + uid(), nextIp())).isEqualTo(404);
    }

    @Test
    @DisplayName("Admin khoá tổ chức Lite: tin rời công khai, token cũ không đăng tin được; mở khoá thì tin hiện lại")
    void adminSuspendsLiteOrg() throws Exception {
        Partner org = lite();
        JobPost job = publishedJob(org);
        var admin = user("sysadmin", UserRole.SYSTEM_ADMIN);
        String employer = "Bearer " + jwtService.generateTokenForSubject(TalentEmployerPrincipal.subjectOf(org.getEmail()),
                Map.of("role", "TALENT_EMPLOYER", "partnerId", org.getId(), "email", org.getEmail()));
        assertThat(mockMvc.perform(get("/api/public/job-posts/" + job.getSlug())).andReturn().getResponse().getStatus()).isEqualTo(200);

        assertThat(mockMvc.perform(post("/api/admin/talent/partners/" + org.getId() + "/suspend")
                .header("Authorization", bearer(admin))).andReturn().getResponse().getStatus()).isEqualTo(204);
        assertThat(partnerRepository.findById(org.getId()).orElseThrow().getStatus()).isEqualTo(PartnerStatus.SUSPENDED);
        assertThat(mockMvc.perform(get("/api/public/job-posts/" + job.getSlug())).andReturn().getResponse().getStatus()).isEqualTo(404);
        var create = mockMvc.perform(post("/api/talent/employer/job-posts").header("Authorization", employer)
                .contentType("application/json").content("{}")).andReturn();
        assertThat(create.getResponse().getStatus()).isNotEqualTo(200).isNotEqualTo(201);

        assertThat(mockMvc.perform(post("/api/admin/talent/partners/" + org.getId() + "/reinstate")
                .header("Authorization", bearer(admin))).andReturn().getResponse().getStatus()).isEqualTo(204);
        assertThat(mockMvc.perform(get("/api/public/job-posts/" + job.getSlug())).andReturn().getResponse().getStatus()).isEqualTo(200);
    }

    @Test
    @DisplayName("Huy hiệu Verified của Lite chỉ có sau khi admin xác minh GPKD, và gỡ được")
    void adminVerifiesLiteOrg() throws Exception {
        Partner org = lite();
        JobPost job = publishedJob(org);
        var admin = user("sysadmin", UserRole.SYSTEM_ADMIN);
        assertThat(body(mockMvc.perform(get("/api/public/job-posts/" + job.getSlug())).andReturn())).contains("\"centerVerified\":false");

        assertThat(mockMvc.perform(post("/api/admin/talent/partners/" + org.getId() + "/verify")
                .header("Authorization", bearer(admin))).andReturn().getResponse().getStatus()).isEqualTo(204);
        assertThat(partnerRepository.findById(org.getId()).orElseThrow().getVerifiedAt()).isNotNull();
        assertThat(body(mockMvc.perform(get("/api/public/job-posts/" + job.getSlug())).andReturn())).contains("\"centerVerified\":true");

        assertThat(mockMvc.perform(post("/api/admin/talent/partners/" + org.getId() + "/unverify")
                .header("Authorization", bearer(admin))).andReturn().getResponse().getStatus()).isEqualTo(204);
        assertThat(body(mockMvc.perform(get("/api/public/job-posts/" + job.getSlug())).andReturn())).contains("\"centerVerified\":false");
    }

    @Test
    @DisplayName("Chỉ SYSTEM_ADMIN vào được hàng báo cáo và khoá tổ chức; MoovOS không khoá được ở đây")
    void adminOnly() throws Exception {
        assertThat(mockMvc.perform(get("/api/admin/talent/reports")).andReturn().getResponse().getStatus()).isIn(401, 403);
        Partner moovos = partnerRepository.save(Partner.builder().name("M " + uid()).type(PartnerType.CENTER)
                .tenantKind(TenantKind.MOOVOS).status(PartnerStatus.ACTIVATE).email("m-" + uid() + "@test.local").slug("m-" + uid()).country("VN").build());
        var admin = user("sysadmin", UserRole.SYSTEM_ADMIN);
        assertThat(mockMvc.perform(post("/api/admin/talent/partners/" + moovos.getId() + "/suspend")
                .header("Authorization", bearer(admin))).andReturn().getResponse().getStatus()).isEqualTo(400);
    }
}
