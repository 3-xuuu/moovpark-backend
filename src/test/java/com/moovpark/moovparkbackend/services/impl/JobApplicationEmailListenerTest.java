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
        JobApplication app = JobApplication.builder().jobPostId(10).talentProfileId(20).stage(ApplicationStage.SCREENING).build();
        app.setId(1);
        JobPost job = JobPost.builder().partnerId(30).title("IELTS tutor").build();
        job.setId(10);
        Partner center = new Partner();
        center.setId(30);
        center.setName("Sao Mai");
        center.setEmail(centerEmail);
        when(applications.findById(1)).thenReturn(Optional.of(app));
        when(jobPosts.findById(10)).thenReturn(Optional.of(job));
        when(profiles.findById(20)).thenReturn(Optional.of(TalentProfile.builder().email("lan@test.local").fullName("Lan").build()));
        when(partners.findById(30)).thenReturn(Optional.of(center));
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
