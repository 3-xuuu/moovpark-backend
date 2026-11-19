package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.models.JobApplication;
import com.moovpark.moovparkbackend.models.JobPost;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.TalentProfile;
import com.moovpark.moovparkbackend.models.enums.ApplicationStage;
import com.moovpark.moovparkbackend.repositories.JobApplicationRepository;
import com.moovpark.moovparkbackend.repositories.JobPostRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.TalentProfileRepository;
import com.moovpark.moovparkbackend.services.EmailService;
import com.moovpark.moovparkbackend.services.JobApplicationStageChangedEvent;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class JobApplicationEmailListenerTest {

    private final JobApplicationRepository applications = mock(JobApplicationRepository.class);
    private final JobPostRepository jobPosts = mock(JobPostRepository.class);
    private final TalentProfileRepository profiles = mock(TalentProfileRepository.class);
    private final PartnerRepository partners = mock(PartnerRepository.class);
    private final EmailService email = mock(EmailService.class);
    private final JobApplicationEmailListener listener =
            new JobApplicationEmailListener(applications, jobPosts, profiles, partners, email);

    private void givenApplication(String centerEmail) {
        givenApplication(centerEmail, "Sao Mai", ApplicationStage.SCREENING, null);
    }

    private void givenApplication(String centerEmail, String centerName, ApplicationStage stage, String profileCountry) {
        JobApplication app = JobApplication.builder().jobPostId(10).talentProfileId(20).stage(stage).build();
        app.setId(1);
        JobPost job = JobPost.builder().partnerId(30).title("IELTS tutor").build();
        job.setId(10);
        Partner center = new Partner();
        center.setId(30);
        center.setName(centerName);
        center.setEmail(centerEmail);
        when(applications.findById(1)).thenReturn(Optional.of(app));
        when(jobPosts.findById(10)).thenReturn(Optional.of(job));
        when(profiles.findById(20)).thenReturn(Optional.of(
                TalentProfile.builder().email("lan@test.local").fullName("Lan").country(profileCountry).build()));
        when(partners.findById(30)).thenReturn(Optional.of(center));
    }

    @Test
    @DisplayName("B16: ứng viên ở VN nhận thư tiếng Việt")
    void vietnameseCandidateGetsVietnameseEmail() {
        givenApplication("hr@saomai.vn", "Sao Mai", ApplicationStage.INTERVIEW, "VN");
        listener.onStageChanged(new JobApplicationStageChangedEvent(1, ApplicationStage.INTERVIEW));
        var html = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(email).sendEmail(eq("lan@test.local"), contains("Cập nhật hồ sơ ứng tuyển"), html.capture(), eq("hr@saomai.vn"));
        org.assertj.core.api.Assertions.assertThat(html.getValue()).contains("vòng phỏng vấn").contains("Phỏng vấn");
    }

    @Test
    @DisplayName("B16: ứng viên ngoài VN nhận thư tiếng Anh")
    void otherCandidatesGetEnglishEmail() {
        givenApplication("hr@saomai.vn", "Sao Mai", ApplicationStage.OFFER, "SG");
        listener.onStageChanged(new JobApplicationStageChangedEvent(1, ApplicationStage.OFFER));
        verify(email).sendEmail(eq("lan@test.local"), contains("Update on your application"), contains("make you an offer"),
                eq("hr@saomai.vn"));
    }

    @Test
    @DisplayName("B16: tên trung tâm được escape ở cả câu lẫn bảng của thư")
    void centerNameIsEscaped() {
        givenApplication("hr@saomai.vn", "<b onmouseover=\"x\">Evil</b>", ApplicationStage.INTERVIEW, null);
        listener.onStageChanged(new JobApplicationStageChangedEvent(1, ApplicationStage.INTERVIEW));
        var html = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(email).sendEmail(eq("lan@test.local"), anyString(), html.capture(), eq("hr@saomai.vn"));
        org.assertj.core.api.Assertions.assertThat(html.getValue()).doesNotContain("<b onmouseover").contains("&lt;b onmouseover");
    }

    @Test
    @DisplayName("B7: thư cấp tài khoản của Hire chỉ gửi từ listener AFTER_COMMIT")
    void hireAccountEmailIsSentFromTheListener() {
        listener.onHireAccountCreated(new com.moovpark.moovparkbackend.services.TalentHireAccountCreatedEvent(
                "lan@test.local", "lan@test.local", "secret-pass", "TEACHER"));
        verify(email).sendNewAccountEmail("lan@test.local", "lan@test.local", "secret-pass", "TEACHER");
    }

    @Test
    @DisplayName("Email đổi trạng thái gửi ứng viên với Reply-To là email trung tâm")
    void replyToCenter() {
        givenApplication("hr@saomai.vn");
        listener.onStageChanged(new JobApplicationStageChangedEvent(1, ApplicationStage.SCREENING));
        verify(email).sendEmail(eq("lan@test.local"), contains("IELTS tutor"), anyString(), eq("hr@saomai.vn"));
    }

    @Test
    @DisplayName("Trung tâm không có email: Reply-To để trống, EmailService dùng hộp thư mặc định")
    void centerWithoutEmail() {
        givenApplication(null);
        listener.onStageChanged(new JobApplicationStageChangedEvent(1, ApplicationStage.SCREENING));
        verify(email).sendEmail(eq("lan@test.local"), anyString(), anyString(), isNull());
    }
}
