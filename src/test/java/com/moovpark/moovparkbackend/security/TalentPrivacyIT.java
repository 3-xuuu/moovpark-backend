package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.models.enums.*;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import java.util.Map;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class TalentPrivacyIT extends RoleAuditTestSupport {
    @Autowired TalentCertificateRepository certificates;
    @Autowired TalentProfileRepository profileRepository;
    @Autowired JobApplicationRepository applicationRepository;
    @Autowired JobPostRepository jobPostRepository;
    @Autowired JobInterviewRepository interviews;
    @Autowired SavedJobRepository savedJobs;
    @org.springframework.boot.test.mock.mockito.MockBean com.moovpark.moovparkbackend.services.FileService fileService;
    private String token(TalentProfile p) {
        return "Bearer " + jwtService.generateTokenForSubject(p.getEmail(), Map.of("role", "TALENT", "profileId", p.getId()));
    }
    private TalentProfile profile() {
        return profileRepository.save(TalentProfile.builder().email("privacy-" + uid() + "@test.local")
                .fullName("Private Name").phone("0901234567").bio("private bio")
                .cvUrl("talent-cv/private.pdf").teachLatitude(10.1).teachLongitude(106.1).build());
    }
    @Test void deleteOwnCvAndRequireConfirmation() throws Exception {
        var own = profile(); var other = profile();
        mockMvc.perform(delete("/api/talent/me/cv")).andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/api/talent/me").header("Authorization", token(own))
                .contentType("application/json").content("{\"confirmation\":\"no\"}"))
                .andExpect(status().isBadRequest());
        assertThat(profileRepository.findById(own.getId()).orElseThrow().getEmail()).isEqualTo(own.getEmail());
        mockMvc.perform(delete("/api/talent/me/cv").header("Authorization", token(own))).andExpect(status().isNoContent());
        assertThat(profileRepository.findById(own.getId()).orElseThrow().getCvUrl()).isNull();
        assertThat(profileRepository.findById(other.getId()).orElseThrow().getCvUrl()).isEqualTo("talent-cv/private.pdf");
        verify(fileService).deletePrivateFile("talent-cv/private.pdf");
    }
    @Test void storageFailureKeepsDeletionRetryable() throws Exception {
        var own = profile();
        org.mockito.Mockito.doThrow(new com.moovpark.moovparkbackend.exceptions.BusinessException("Storage unavailable"))
                .when(fileService).deletePrivateFile("talent-cv/private.pdf");
        mockMvc.perform(delete("/api/talent/me").header("Authorization", token(own))
                .contentType("application/json").content("{\"confirmation\":\"DELETE\"}"))
                .andExpect(status().isBadRequest());
        var retained = profileRepository.findById(own.getId()).orElseThrow();
        assertThat(retained.getEmail()).isEqualTo(own.getEmail());
        assertThat(retained.getCvUrl()).isEqualTo("talent-cv/private.pdf");
    }
    @Test void erasureRemovesIdentityAndRejectsOldTokenAfterRecreation() throws Exception {
        var own = profile(); var other = profile();
        String email = own.getEmail(), oldToken = token(own);
        var center = rootCenter("privacy");
        var category = jobCategoryRepository.save(JobCategory.builder().groupCode("TEACHING")
                .code("private-" + uid()).slug("private-" + uid()).name("Tutor")
                .track(JobCategoryTrack.TEACHER).needsSystemAccount(true).isActive(true).build());
        var job = jobPostRepository.save(JobPost.builder().partnerId(center.getId()).jobCategoryId(category.getId())
                .title("Tutor").slug("private-" + uid()).employmentType(EmploymentType.PART_TIME).country("VN")
                .status(JobPostStatus.PUBLISHED).build());
        var application = applicationRepository.save(JobApplication.builder().jobPostId(job.getId())
                .talentProfileId(own.getId()).note("private interview feedback").rating(5).build());
        var interview = interviews.save(JobInterview.builder().jobApplicationId(application.getId())
                .scheduledAt(LocalDateTime.now().plusDays(1)).note("private note").hybeliveCode("private-room").build());
        savedJobs.save(SavedJob.builder().talentProfileId(own.getId()).jobPostId(job.getId()).build());
        certificates.save(TalentCertificate.builder().talentProfileId(own.getId()).name("Private cert")
                .fileUrl("talent-certificates/private.pdf").build());
        mockMvc.perform(delete("/api/talent/me").header("Authorization", oldToken)
                .contentType("application/json").content("{\"confirmation\":\"DELETE\"}"))
                .andExpect(status().isNoContent());
        var erased = profileRepository.findById(own.getId()).orElseThrow();
        assertThat(erased.getFullName()).isEqualTo("Deleted candidate");
        assertThat(erased.getEmail()).endsWith("@deleted.invalid");
        assertThat(erased.getPhone()).isNull(); assertThat(erased.getCvUrl()).isNull();
        assertThat(erased.getBio()).isNull(); assertThat(erased.getTeachLatitude()).isNull();
        assertThat(erased.getOpenToWork()).isFalse();
        assertThat(certificates.countByTalentProfileId(own.getId())).isZero();
        verify(fileService).deletePrivateFile("talent-certificates/private.pdf");
        var erasedApplication = applicationRepository.findById(application.getId()).orElseThrow();
        assertThat(erasedApplication.getNote()).isNull(); assertThat(erasedApplication.getRating()).isNull();
        assertThat(erasedApplication.getStage()).isEqualTo(ApplicationStage.REJECTED);
        var erasedInterview = interviews.findById(interview.getId()).orElseThrow();
        assertThat(erasedInterview.getNote()).isNull(); assertThat(erasedInterview.getHybeliveCode()).isNull();
        assertThat(erasedInterview.getStatus()).isEqualTo(InterviewStatus.CANCELLED);
        assertThat(savedJobs.findByTalentProfileIdOrderByCreatedAtDesc(own.getId())).isEmpty();
        assertThat(profileRepository.findById(other.getId()).orElseThrow().getFullName()).isEqualTo("Private Name");
        var replacement = profileRepository.save(TalentProfile.builder().email(email).fullName("New candidate").build());
        mockMvc.perform(get("/api/talent/me").header("Authorization", oldToken)).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/talent/me").header("Authorization", token(replacement))).andExpect(status().isOk());
    }
}
