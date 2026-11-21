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
    @Autowired TalentOtpCodeRepository otpCodes;
    @Autowired TalentPlacementRepository placements;
    @org.springframework.boot.test.mock.mockito.MockBean com.moovpark.moovparkbackend.services.FileService fileService;
    private String token(TalentProfile p) {
        return "Bearer " + jwtService.generateTokenForSubject(p.getEmail(), Map.of("role", "TALENT", "profileId", p.getId()));
    }
    private TalentProfile profile() {
        return profileRepository.save(TalentProfile.builder().email("privacy-" + uid() + "@test.local")
                .fullName("Private Name").phone("0901234567").bio("private bio")
                .headline("Private headline").yearsExp(5).skills("Math").videoUrl("https://example.test/video")
                .country("VN").province("HCMC").subjects("MATH").gradeLevels("PRIMARY").certificates("Legacy certificate")
                .teachRadiusKm(20).teachOnline(true).availability("MON_MORNING").identityVerifiedAt(LocalDateTime.now())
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
        var employedUser = teacherOf(center);
        own.setConvertedUserId(employedUser.getId());
        own.setIdentityVerifiedByUserId(center.getUserId());
        own = profileRepository.save(own);
        otpCodes.save(TalentOtpCode.builder().email(email).code("123456").expiresAt(LocalDateTime.now().plusMinutes(10)).build());
        otpCodes.save(TalentOtpCode.builder().email(other.getEmail()).code("654321").expiresAt(LocalDateTime.now().plusMinutes(10)).build());
        var category = jobCategoryRepository.save(JobCategory.builder().groupCode("TEACHING")
                .code("private-" + uid()).slug("private-" + uid()).name("Tutor")
                .track(JobCategoryTrack.TEACHER).needsSystemAccount(true).isActive(true).build());
        var job = jobPostRepository.save(JobPost.builder().partnerId(center.getId()).jobCategoryId(category.getId())
                .title("Tutor").slug("private-" + uid()).employmentType(EmploymentType.PART_TIME).country("VN")
                .status(JobPostStatus.PUBLISHED).build());
        var application = applicationRepository.save(JobApplication.builder().jobPostId(job.getId())
                .talentProfileId(own.getId()).note("private interview feedback").rating(5).build());
        var hiredJob = jobPostRepository.save(JobPost.builder().partnerId(center.getId()).jobCategoryId(category.getId())
                .title("Hired tutor").slug("hired-"+uid()).employmentType(EmploymentType.PART_TIME).country("VN")
                .status(JobPostStatus.CLOSED).build());
        var hiredApplication = applicationRepository.save(JobApplication.builder().jobPostId(hiredJob.getId())
                .talentProfileId(own.getId()).stage(ApplicationStage.HIRED).note("Hired private note").build());
        var teacher = teacherRepository.findByUserId(employedUser.getId()).orElseThrow();
        var placement = placements.save(TalentPlacement.builder().rootPartnerId(center.getId()).teacherId(teacher.getId())
                .jobApplicationId(hiredApplication.getId()).sessionFee(200000).currencyCode("VND").feeRateBps(500)
                .validFrom(java.time.LocalDate.now()).build());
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
        assertThat(erased.getHeadline()).isNull(); assertThat(erased.getYearsExp()).isNull();
        assertThat(erased.getSkills()).isNull(); assertThat(erased.getVideoUrl()).isNull();
        assertThat(erased.getCountry()).isNull(); assertThat(erased.getProvince()).isNull();
        assertThat(erased.getSubjects()).isNull(); assertThat(erased.getGradeLevels()).isNull();
        assertThat(erased.getCertificates()).isNull(); assertThat(erased.getTeachLongitude()).isNull();
        assertThat(erased.getTeachRadiusKm()).isNull(); assertThat(erased.isTeachOnline()).isFalse();
        assertThat(erased.getAvailability()).isNull(); assertThat(erased.getIdentityVerifiedAt()).isNull();
        assertThat(erased.getIdentityVerifiedByUserId()).isNull();
        assertThat(otpCodes.findTopByEmailOrderByCreatedAtDesc(email)).isEmpty();
        assertThat(otpCodes.findTopByEmailOrderByCreatedAtDesc(other.getEmail())).isPresent();
        assertThat(erased.getConvertedUserId()).isEqualTo(employedUser.getId());
        assertThat(userRepository.findById(employedUser.getId())).isPresent();
        assertThat(teacherRepository.findById(teacher.getId()).orElseThrow().getFullName()).isEqualTo(teacher.getFullName());
        assertThat(placements.findById(placement.getId()).orElseThrow().getJobApplicationId()).isEqualTo(hiredApplication.getId());
        assertThat(placements.findById(placement.getId()).orElseThrow().getSessionFee()).isEqualTo(200000);
        assertThat(applicationRepository.findById(hiredApplication.getId()).orElseThrow().getStage()).isEqualTo(ApplicationStage.HIRED);
        assertThat(applicationRepository.findById(hiredApplication.getId()).orElseThrow().getNote()).isNull();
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
    @Test void exportReturnsOnlyOwnDataAndNeedsLogin() throws Exception {
        var own = profile(); var other = profile();
        var post = jobPostRepository.save(com.moovpark.moovparkbackend.models.JobPost.builder().partnerId(
                partnerRepository.save(com.moovpark.moovparkbackend.models.Partner.builder().name("Exp " + uid())
                        .type(com.moovpark.moovparkbackend.models.enums.PartnerType.CENTER).slug("exp-" + uid()).country("VN").build()).getId())
                .title("Export job " + uid()).slug("exp-job-" + uid())
                .employmentType(com.moovpark.moovparkbackend.models.enums.EmploymentType.PART_TIME).country("VN").description("d")
                .status(com.moovpark.moovparkbackend.models.enums.JobPostStatus.PUBLISHED).build());
        applicationRepository.save(com.moovpark.moovparkbackend.models.JobApplication.builder().jobPostId(post.getId())
                .talentProfileId(own.getId()).stage(ApplicationStage.NEW).build());
        mockMvc.perform(get("/api/talent/me/export")).andExpect(status().isUnauthorized());
        String json = mockMvc.perform(get("/api/talent/me/export").header("Authorization", token(own)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(json).contains(own.getEmail()).contains("Private Name").contains(post.getTitle())
                .doesNotContain(other.getEmail());
    }
}
