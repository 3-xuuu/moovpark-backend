package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.JobApplication;
import com.moovpark.moovparkbackend.models.JobCategory;
import com.moovpark.moovparkbackend.models.JobInterview;
import com.moovpark.moovparkbackend.models.JobPost;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.TalentEmployerMember;
import com.moovpark.moovparkbackend.models.TalentProfile;
import com.moovpark.moovparkbackend.models.enums.ApplicationStage;
import com.moovpark.moovparkbackend.models.enums.EmploymentType;
import com.moovpark.moovparkbackend.models.enums.FlexibleAddonCode;
import com.moovpark.moovparkbackend.models.enums.InterviewStatus;
import com.moovpark.moovparkbackend.models.enums.JobCategoryTrack;
import com.moovpark.moovparkbackend.models.enums.JobPostStatus;
import com.moovpark.moovparkbackend.models.enums.PartnerStatus;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.enums.TalentOrgType;
import com.moovpark.moovparkbackend.models.enums.TenantKind;
import com.moovpark.moovparkbackend.repositories.JobApplicationRepository;
import com.moovpark.moovparkbackend.repositories.JobInterviewRepository;
import com.moovpark.moovparkbackend.repositories.JobPostRepository;
import com.moovpark.moovparkbackend.repositories.TalentEmployerMemberRepository;
import com.moovpark.moovparkbackend.repositories.TalentProfileRepository;
import com.moovpark.moovparkbackend.services.FlexibleAddonService;
import com.moovpark.moovparkbackend.services.JobInterviewService;
import com.moovpark.moovparkbackend.utils.IdentityBlindIndex;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * Phỏng vấn video của Talent Lite: hẹn, dời, hủy, mở phòng qua HTTP; không cần add-on; không đọc hay sửa được lịch của tổ
 * chức khác; thư in đúng múi giờ của ứng viên. Add-on mock như TalentLiteIT: mặc định không ai có.
 */
class TalentLiteInterviewIT extends RoleAuditTestSupport {

    @MockBean FlexibleAddonService flexibleAddonService;
    @MockBean com.moovpark.moovparkbackend.services.security.BotVerificationService bots;

    @Autowired TalentEmployerMemberRepository memberRepository;
    @Autowired JobPostRepository jobPostRepository;
    @Autowired JobApplicationRepository applicationRepository;
    @Autowired JobInterviewRepository interviewRepository;
    @Autowired TalentProfileRepository profileRepository;
    @Autowired JobInterviewService moovosInterviews;
    @Autowired com.moovpark.moovparkbackend.services.talent.TalentReportService reportService;
    @Autowired org.springframework.transaction.PlatformTransactionManager transactionManager;
    @Autowired com.moovpark.moovparkbackend.services.talent.TalentPrivacyService privacyService;

    // ───────────────────────────── fixtures ─────────────────────────────

    private Partner org(TenantKind kind) {
        String email = "iv-" + uid() + "@test.local";
        Partner org = partnerRepository.save(Partner.builder()
                .name("Trung tâm <Sao> " + uid()).type(PartnerType.CENTER).tenantKind(kind).orgType(TalentOrgType.CENTER)
                .status(PartnerStatus.ACTIVATE).email(email).slug("iv-" + uid()).build());
        memberRepository.save(TalentEmployerMember.builder().partnerId(org.getId()).email(email)
                .emailHash(IdentityBlindIndex.hashOf(email)).build());
        return org;
    }

    private String bearerOf(Partner org) {
        return "Bearer " + jwtService.generateTokenForSubject(TalentEmployerPrincipal.subjectOf(org.getEmail()),
                Map.of("role", "TALENT_EMPLOYER", "partnerId", org.getId(), "email", org.getEmail()));
    }

    private JobPost jobPost(Partner org) {
        JobCategory category = jobCategoryRepository.save(JobCategory.builder()
                .groupCode("TEACHING").code("IV-" + uid()).slug("iv-" + uid()).name("Tutor " + uid())
                .track(JobCategoryTrack.TEACHER).needsSystemAccount(true).isActive(true).build());
        return jobPostRepository.save(JobPost.builder()
                .partnerId(org.getId()).jobCategoryId(category.getId()).title("Gia sư Toán " + uid())
                .slug("iv-job-" + uid()).employmentType(EmploymentType.PART_TIME).country("VN")
                .description("Dạy Toán").status(JobPostStatus.PUBLISHED).build());
    }

    private TalentProfile person(String country) {
        return profileRepository.save(TalentProfile.builder()
                .email("iv-cand-" + uid() + "@test.local").fullName("Ứng viên " + uid()).phone("0912345678")
                .country(country).cvUrl("/uploads/cv-" + uid() + ".pdf").build());
    }

    private JobApplication application(JobPost post, TalentProfile person, ApplicationStage stage) {
        return applicationRepository.save(JobApplication.builder()
                .jobPostId(post.getId()).talentProfileId(person.getId()).stage(stage).build());
    }

    /** 08:30 UTC của ngày kia = 15:30 ở Việt Nam, 16:30 ở Singapore. */
    private static LocalDateTime at0830Utc() {
        return LocalDateTime.now(ZoneOffset.UTC).plusDays(2).truncatedTo(ChronoUnit.DAYS).withHour(8).withMinute(30);
    }

    private static String json(LocalDateTime at, int minutes, String note) {
        return "{\"scheduledAt\":\"" + at + ":00\",\"durationMinutes\":" + minutes + ",\"note\":\"" + note + "\"}";
    }

    private MockHttpServletResponse call(MockHttpServletRequestBuilder request, Partner as, String content) throws Exception {
        request.header("Authorization", bearerOf(as)).contentType("application/json");
        if (content != null) request.content(content);
        MockHttpServletResponse response = mockMvc.perform(request).andReturn().getResponse();
        response.setCharacterEncoding("UTF-8");
        return response;
    }

    private MockHttpServletResponse schedule(JobApplication app, Partner as, LocalDateTime at) throws Exception {
        return call(post("/api/talent/employer/applications/" + app.getId() + "/interviews"), as, json(at, 45, "Dạy thử 10 phút"));
    }

    private JobInterview only(JobApplication app) {
        List<JobInterview> all = interviewRepository.findByJobApplicationIdOrderByScheduledAtDesc(app.getId());
        assertThat(all).hasSize(1);
        return all.get(0);
    }

    private ApplicationStage stageOf(JobApplication app) {
        return applicationRepository.findById(app.getId()).orElseThrow().getStage();
    }

    // ───────────────────────────── tests ─────────────────────────────

    @Test
    @DisplayName("Hẹn từ Mới nộp: sang vòng Phỏng vấn, ứng viên nhận đúng MỘT thư, tiếng Việt, giờ Việt Nam có ghi múi giờ")
    void scheduleMovesStageAndSendsOneLocalisedEmail() throws Exception {
        Partner org = org(TenantKind.TALENT_LITE);
        TalentProfile person = person("VN");
        JobApplication app = application(jobPost(org), person, ApplicationStage.NEW);

        var res = schedule(app, org, at0830Utc());
        assertThat(res.getStatus()).isEqualTo(200);
        assertThat(res.getContentAsString()).contains("\"status\":\"SCHEDULED\"").contains(person.getFullName())
                .contains("\"roomOpened\":false").doesNotContain(person.getEmail()).doesNotContain("hybelive");
        assertThat(stageOf(app)).isEqualTo(ApplicationStage.INTERVIEW);

        // Đợi thư @Async (nếu có) rồi đếm: không được có thêm thư "hồ sơ đã chuyển vòng".
        Thread.sleep(400);
        verify(emailService, times(1)).sendEmail(eq(person.getEmail()), any(), any(), any());
        verify(emailService).sendEmail(eq(person.getEmail()), contains("Mời phỏng vấn"),
                argThat(html -> html.contains("15:30") && html.contains("GMT+7") && html.contains("45 phút")
                        && html.contains("Dạy thử 10 phút") && html.contains("&lt;Sao&gt;")), eq(org.getEmail()));
    }

    @Test
    @DisplayName("Ứng viên ở Singapore: thư tiếng Anh, giờ Singapore")
    void emailUsesCandidateTimeZone() throws Exception {
        Partner org = org(TenantKind.TALENT_LITE);
        TalentProfile person = person("SG");
        assertThat(schedule(application(jobPost(org), person, ApplicationStage.INTERVIEW), org, at0830Utc()).getStatus()).isEqualTo(200);
        verify(emailService).sendEmail(eq(person.getEmail()), contains("Interview invitation"),
                argThat(html -> html.contains("16:30") && html.contains("GMT+8")), any());
    }

    @Test
    @DisplayName("Mỗi hồ sơ một buổi đang mở; giờ đã qua, quá 90 ngày và hồ sơ đã chốt đều bị chặn kèm mã lỗi")
    void scheduleRules() throws Exception {
        Partner org = org(TenantKind.TALENT_LITE);
        JobPost post = jobPost(org);
        JobApplication app = application(post, person("VN"), ApplicationStage.SCREENING);
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC).truncatedTo(ChronoUnit.MINUTES);

        assertThat(schedule(app, org, now.minusHours(1)).getContentAsString()).contains("TALENT_INTERVIEW_TIME_INVALID");
        assertThat(schedule(app, org, now.plusDays(91)).getContentAsString()).contains("TALENT_INTERVIEW_TIME_INVALID");
        // Bị chặn thì vòng tuyển không đổi.
        assertThat(stageOf(app)).isEqualTo(ApplicationStage.SCREENING);

        assertThat(schedule(app, org, at0830Utc()).getStatus()).isEqualTo(200);
        assertThat(schedule(app, org, at0830Utc()).getContentAsString()).contains("TALENT_INTERVIEW_EXISTS");
        only(app);

        JobApplication rejected = application(post, person("VN"), ApplicationStage.REJECTED);
        assertThat(schedule(rejected, org, at0830Utc()).getContentAsString()).contains("TALENT_APPLICATION_CLOSED");
    }

    @Test
    @DisplayName("Dời rồi hủy: mỗi lần một thư; hủy lần hai không gửi thêm; hủy xong hẹn lại được")
    void rescheduleAndCancel() throws Exception {
        Partner org = org(TenantKind.TALENT_LITE);
        TalentProfile person = person("VN");
        JobApplication app = application(jobPost(org), person, ApplicationStage.INTERVIEW);
        schedule(app, org, at0830Utc());
        String url = "/api/talent/employer/interviews/" + only(app).getId();

        assertThat(call(put(url), org, json(at0830Utc().plusHours(2), 60, "")).getStatus()).isEqualTo(200);
        assertThat(only(app).getDurationMinutes()).isEqualTo(60);
        verify(emailService).sendEmail(eq(person.getEmail()), contains("Đổi giờ phỏng vấn"),
                argThat(html -> html.contains("17:30") && html.contains("60 phút")), any());

        assertThat(call(post(url + "/cancel"), org, null).getStatus()).isEqualTo(200);
        assertThat(call(post(url + "/cancel"), org, null).getStatus()).isEqualTo(200);
        verify(emailService, times(1)).sendEmail(eq(person.getEmail()), contains("Hủy buổi phỏng vấn"), any(), any());
        assertThat(call(put(url), org, json(at0830Utc(), 30, "")).getContentAsString()).contains("TALENT_INTERVIEW_CLOSED");
        assertThat(call(patch(url + "/room"), org, "{\"code\":\"ABC123\"}").getContentAsString()).contains("TALENT_INTERVIEW_CLOSED");

        assertThat(schedule(app, org, at0830Utc()).getStatus()).isEqualTo(200);
    }

    @Test
    @DisplayName("Mở phòng: LIVE, gửi thư kèm link; mã có ký tự lạ bị từ chối; kết thúc thì COMPLETED")
    void openRoomAndComplete() throws Exception {
        Partner org = org(TenantKind.TALENT_LITE);
        TalentProfile person = person("VN");
        JobApplication app = application(jobPost(org), person, ApplicationStage.INTERVIEW);
        schedule(app, org, at0830Utc());
        String url = "/api/talent/employer/interviews/" + only(app).getId();

        assertThat(call(patch(url + "/room"), org, "{\"code\":\"a\\\"><b>\"}").getStatus()).isEqualTo(400);
        assertThat(call(patch(url + "/room"), org, "{\"code\":\"ABC-123\"}").getContentAsString())
                .contains("\"status\":\"LIVE\"").contains("\"roomOpened\":true");
        // Web gửi lại cùng mã khi rớt mạng: không gửi thư lần hai.
        assertThat(call(patch(url + "/room"), org, "{\"code\":\"ABC-123\"}").getStatus()).isEqualTo(200);
        verify(emailService, times(1)).sendEmail(eq(person.getEmail()), contains("Phòng phỏng vấn đã mở"),
                contains("/me/interviews?code=ABC-123"), any());

        assertThat(call(post(url + "/complete"), org, null).getStatus()).isEqualTo(200);
        assertThat(only(app).getStatus()).isEqualTo(InterviewStatus.COMPLETED);
    }

    @Test
    @DisplayName("Từ chối hồ sơ: buổi hẹn còn treo tự hủy, không gửi thêm thư hủy")
    void rejectingClosesOpenInterview() throws Exception {
        Partner org = org(TenantKind.TALENT_LITE);
        TalentProfile person = person("VN");
        JobApplication app = application(jobPost(org), person, ApplicationStage.INTERVIEW);
        schedule(app, org, at0830Utc());

        String stage = "/api/talent/employer/applications/" + app.getId() + "/stage";
        assertThat(call(patch(stage), org, "{\"stage\":\"OFFER\"}").getStatus()).isEqualTo(204);
        assertThat(only(app).getStatus()).isEqualTo(InterviewStatus.SCHEDULED);
        assertThat(call(patch(stage), org, "{\"stage\":\"REJECTED\"}").getStatus()).isEqualTo(204);
        assertThat(only(app).getStatus()).isEqualTo(InterviewStatus.CANCELLED);
        verify(emailService, never()).sendEmail(eq(person.getEmail()), contains("Hủy buổi phỏng vấn"), any(), any());
    }

    @Test
    @DisplayName("Đã tuyển: buổi hẹn tự hủy VÀ ứng viên nhận thư hủy, vì tuyển qua Lite không có thư nào khác")
    void hiringClosesOpenInterviewAndTellsCandidate() throws Exception {
        Partner org = org(TenantKind.TALENT_LITE);
        TalentProfile person = person("VN");
        JobApplication app = application(jobPost(org), person, ApplicationStage.OFFER);
        schedule(app, org, at0830Utc());

        assertThat(call(post("/api/talent/employer/applications/" + app.getId() + "/hire"), org, null).getStatus()).isEqualTo(204);
        assertThat(only(app).getStatus()).isEqualTo(InterviewStatus.CANCELLED);
        verify(emailService, times(1)).sendEmail(eq(person.getEmail()), contains("Hủy buổi phỏng vấn"), any(), any());
    }

    @Test
    @DisplayName("Hồ sơ đã có kết quả từ nơi khác: không dời, không lấy token, không mở phòng được")
    void decidedApplicationCannotBeInterviewed() throws Exception {
        Partner org = org(TenantKind.TALENT_LITE);
        TalentProfile person = person("VN");
        JobApplication app = application(jobPost(org), person, ApplicationStage.INTERVIEW);
        schedule(app, org, at0830Utc());
        app = applicationRepository.findById(app.getId()).orElseThrow();
        app.moveTo(ApplicationStage.REJECTED);
        applicationRepository.save(app);

        String url = "/api/talent/employer/interviews/" + only(app).getId();
        assertThat(call(put(url), org, json(at0830Utc(), 30, "")).getContentAsString()).contains("TALENT_APPLICATION_CLOSED");
        assertThat(call(post(url + "/host-token"), org, null).getContentAsString()).contains("TALENT_APPLICATION_CLOSED");
        assertThat(call(patch(url + "/room"), org, "{\"code\":\"ABC123\"}").getContentAsString()).contains("TALENT_APPLICATION_CLOSED");
        verify(emailService, never()).sendEmail(eq(person.getEmail()), contains("Phòng phỏng vấn đã mở"), any(), any());
    }

    @Test
    @DisplayName("Lịch gồm cả buổi hẹn trên tin của chi nhánh")
    void listIncludesBranches() throws Exception {
        Partner org = org(TenantKind.TALENT_LITE);
        Partner branch = org(TenantKind.TALENT_LITE);
        branch.setParentId(org.getId());
        partnerRepository.save(branch);
        JobApplication app = application(jobPost(branch), person("VN"), ApplicationStage.INTERVIEW);
        assertThat(schedule(app, org, at0830Utc()).getStatus()).isEqualTo(200);
        assertThat(call(get("/api/talent/employer/interviews"), org, null).getContentAsString())
                .contains("\"id\":" + only(app).getId() + ",");
    }

    @Test
    @DisplayName("Admin khoá tổ chức: mọi buổi còn hẹn bị hủy và ứng viên được báo")
    void suspendingCancelsInterviews() throws Exception {
        Partner org = org(TenantKind.TALENT_LITE);
        TalentProfile person = person("VN");
        JobApplication app = application(jobPost(org), person, ApplicationStage.INTERVIEW);
        schedule(app, org, at0830Utc());

        reportService.suspendLiteOrg(org.getId(), 1);
        assertThat(only(app).getStatus()).isEqualTo(InterviewStatus.CANCELLED);
        verify(emailService, times(1)).sendEmail(eq(person.getEmail()), contains("Hủy buổi phỏng vấn"), any(), any());
    }

    @Test
    @DisplayName("Ứng viên xóa tài khoản: buổi đã phỏng vấn không bị báo nhầm là chưa mở phòng, tên không còn hiện")
    void erasedCandidateIsNotReportedAsMissed() throws Exception {
        Partner org = org(TenantKind.TALENT_LITE);
        TalentProfile person = person("VN");
        JobApplication app = application(jobPost(org), person, ApplicationStage.INTERVIEW);
        schedule(app, org, at0830Utc());
        String url = "/api/talent/employer/interviews/" + only(app).getId();
        call(patch(url + "/room"), org, "{\"code\":\"ABC123\"}");
        call(post(url + "/complete"), org, null);

        // Một transaction như request thật (open-in-view), để hồ sơ vẫn do Hibernate quản lý.
        new org.springframework.transaction.support.TransactionTemplate(transactionManager).executeWithoutResult(tx -> {
            TalentProfile saved = profileRepository.findById(person.getId()).orElseThrow();
            saved.setCvUrl(null); // đường dẫn CV giả của fixture không nằm trong kho file riêng tư
            privacyService.erase(saved);
        });
        assertThat(call(get("/api/talent/employer/interviews"), org, null).getContentAsString())
                .contains("\"status\":\"COMPLETED\"").contains("\"roomOpened\":true").contains("\"candidateName\":null")
                .doesNotContain(person.getFullName());
    }

    @Test
    @DisplayName("Tổ chức khác: không thấy trong danh sách, mọi thao tác trả 404; khách và token ứng viên không vào được")
    void otherOrganisationsAreLockedOut() throws Exception {
        Partner org = org(TenantKind.TALENT_LITE);
        Partner other = org(TenantKind.TALENT_LITE);
        JobApplication app = application(jobPost(org), person("VN"), ApplicationStage.INTERVIEW);
        assertThat(schedule(app, other, at0830Utc()).getStatus()).isEqualTo(404);
        schedule(app, org, at0830Utc());
        JobInterview interview = only(app);
        String url = "/api/talent/employer/interviews";

        assertThat(call(get(url), org, null).getContentAsString()).contains("\"id\":" + interview.getId() + ",");
        assertThat(call(get(url), other, null).getContentAsString()).isEqualTo("[]");
        String one = url + "/" + interview.getId();
        assertThat(call(put(one), other, json(at0830Utc(), 30, "")).getStatus()).isEqualTo(404);
        assertThat(call(post(one + "/cancel"), other, null).getStatus()).isEqualTo(404);
        assertThat(call(post(one + "/complete"), other, null).getStatus()).isEqualTo(404);
        assertThat(call(post(one + "/host-token"), other, null).getStatus()).isEqualTo(404);
        assertThat(call(patch(one + "/room"), other, "{\"code\":\"ABC123\"}").getStatus()).isEqualTo(404);
        assertThat(interviewRepository.findById(interview.getId()).orElseThrow().getStatus()).isEqualTo(InterviewStatus.SCHEDULED);

        assertThat(mockMvc.perform(get(url)).andReturn().getResponse().getStatus()).isEqualTo(401);
        assertThat(mockMvc.perform(get(url).header("Authorization", bearer(ownerUserOf(rootCenter("Iv")))))
                .andReturn().getResponse().getStatus()).isIn(401, 403);
    }

    @Test
    @DisplayName("MoovOS không đổi: thiếu add-on Talent vẫn bị chặn, có add-on thì hẹn được")
    void moovosStillNeedsAddon() {
        Partner center = rootCenter("MoovOS");
        JobPost post = jobPost(center);
        JobApplication app = application(post, person("VN"), ApplicationStage.INTERVIEW);
        doThrow(new BusinessException("ADDON", "Subscription required")).when(flexibleAddonService)
                .assertEntitled(center.getId(), FlexibleAddonCode.TALENT_NETWORK);
        assertThatThrownBy(() -> moovosInterviews.schedule(post.getId(), app.getId(), center.getId(), at0830Utc(), 30, null))
                .isInstanceOf(BusinessException.class);

        org.mockito.Mockito.reset(flexibleAddonService);
        assertThat(moovosInterviews.schedule(post.getId(), app.getId(), center.getId(), at0830Utc(), 30, null).getStatus())
                .isEqualTo(InterviewStatus.SCHEDULED);
    }
}
