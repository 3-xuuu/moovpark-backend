package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.JobApplication;
import com.moovpark.moovparkbackend.models.JobCategory;
import com.moovpark.moovparkbackend.models.JobPost;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.TalentProfile;
import com.moovpark.moovparkbackend.models.enums.EmploymentType;
import com.moovpark.moovparkbackend.models.enums.JobCategoryTrack;
import com.moovpark.moovparkbackend.models.enums.JobPostStatus;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.JobApplicationRepository;
import com.moovpark.moovparkbackend.repositories.JobPostRepository;
import com.moovpark.moovparkbackend.repositories.TalentProfileRepository;
import com.moovpark.moovparkbackend.services.FlexibleAddonService;
import com.moovpark.moovparkbackend.services.JobApplicationService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.data.domain.PageRequest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Gia sư thêm chứng chỉ có file; admin MoovPark xác minh danh tính và chứng chỉ; trung tâm thấy dấu xác minh ở Kanban. */
class TalentVerificationIT extends RoleAuditTestSupport {

    @MockBean FlexibleAddonService flexibleAddonService;
    // Môi trường test không có thư mục lưu file; chỉ cần đường dẫn trả về.
    @MockBean com.moovpark.moovparkbackend.services.FileService fileService;

    @Autowired TalentProfileRepository profileRepository;
    @Autowired JobPostRepository jobPostRepository;
    @Autowired JobApplicationRepository applicationRepository;
    @Autowired JobApplicationService applications;
    @Autowired ObjectMapper objectMapper;

    private String talentBearer(TalentProfile p) {
        return "Bearer " + jwtService.generateTokenForSubject(p.getEmail(),
                Map.of("role", "TALENT", "userType", "TALENT", "profileId", p.getId(), "email", p.getEmail()));
    }

    private JsonNode json(org.springframework.test.web.servlet.RequestBuilder request, int status) throws Exception {
        var response = mockMvc.perform(request).andReturn().getResponse();
        assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(status);
        String body = response.getContentAsString();
        return body.isEmpty() ? null : objectMapper.readTree(body);
    }

    @Test
    @DisplayName("Chứng chỉ có file, admin xác minh danh tính và chứng chỉ, Kanban hiện dấu xác minh; chỉ SYSTEM_ADMIN xác minh được")
    void certificatesAndVerification() throws Exception {
        org.mockito.Mockito.when(fileService.saveDocumentFile(org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.eq("talent-certificates"), org.mockito.ArgumentMatchers.anyLong()))
                .thenReturn("talent-certificates/ielts.pdf");
        TalentProfile tutor = profileRepository.save(TalentProfile.builder()
                .email("tv-" + uid() + "@test.local").fullName("Verify Me " + uid()).build());

        var pdf = new MockMultipartFile("file", "ielts.pdf", "application/pdf", "%PDF-1.4 test".getBytes());
        var name = new MockMultipartFile("name", "", "text/plain", "IELTS 8.0 (2024)".getBytes());
        JsonNode profile = json(MockMvcRequestBuilders.multipart("/api/talent/me/certificates").file(pdf).file(name)
                .header("Authorization", talentBearer(tutor)), 200);
        JsonNode cert = profile.get("certificates").get(0);
        assertThat(cert.get("name").asText()).isEqualTo("IELTS 8.0 (2024)");
        assertThat(cert.get("fileUrl").asText()).isNotBlank();
        assertThat(cert.get("verified").asBoolean()).isFalse();
        assertThat(profile.get("identityVerified").asBoolean()).isFalse();

        var text = new MockMultipartFile("file", "x.txt", "text/plain", "x".getBytes());
        json(MockMvcRequestBuilders.multipart("/api/talent/me/certificates").file(text).file(name)
                .header("Authorization", talentBearer(tutor)), 400);

        Partner root = partnerRepository.save(rootCenter("TV" + uid()));
        String owner = bearer(ownerUserOf(root));
        String admin = bearer(user("sysadmin", UserRole.SYSTEM_ADMIN));
        int certId = cert.get("id").asInt();

        json(MockMvcRequestBuilders.put("/api/admin/talent/profiles/" + tutor.getId() + "/identity")
                .header("Authorization", owner).contentType("application/json").content("{\"verified\":true}"), 403);

        JsonNode pending = json(MockMvcRequestBuilders.get("/api/admin/talent/profiles")
                .param("q", tutor.getEmail()).param("pendingOnly", "true").header("Authorization", admin), 200);
        assertThat(pending.get("content")).anySatisfy(row -> assertThat(row.get("id").asInt()).isEqualTo(tutor.getId()));

        json(MockMvcRequestBuilders.put("/api/admin/talent/profiles/" + tutor.getId() + "/identity")
                .header("Authorization", admin).contentType("application/json").content("{\"verified\":true}"), 204);
        json(MockMvcRequestBuilders.put("/api/admin/talent/certificates/" + certId + "/verification")
                .header("Authorization", admin).contentType("application/json").content("{\"verified\":true}"), 204);

        JsonNode done = json(MockMvcRequestBuilders.get("/api/admin/talent/profiles")
                .param("q", tutor.getEmail()).param("pendingOnly", "true").header("Authorization", admin), 200);
        assertThat(done.get("content")).noneSatisfy(row -> assertThat(row.get("id").asInt()).isEqualTo(tutor.getId()));

        JobCategory category = jobCategoryRepository.save(JobCategory.builder()
                .groupCode("TEACHING").code("TEACH-" + uid()).slug("teach-" + uid()).name("Tutor " + uid())
                .track(JobCategoryTrack.TEACHER).needsSystemAccount(true).isActive(true).build());
        JobPost post = jobPostRepository.save(JobPost.builder().partnerId(root.getId()).jobCategoryId(category.getId())
                .title("Tutor " + uid()).slug("tv-" + uid()).employmentType(EmploymentType.PART_TIME).country("VN")
                .status(JobPostStatus.PUBLISHED).build());
        applicationRepository.save(JobApplication.builder().jobPostId(post.getId()).talentProfileId(tutor.getId()).build());

        var card = applications.listApplications(post.getId(), root.getId(), PageRequest.of(0, 10)).getContent().get(0);
        assertThat(card.identityVerified()).isTrue();
        assertThat(card.certificates()).singleElement().satisfies(c -> assertThat(c.verified()).isTrue());

        JsonNode afterDelete = json(MockMvcRequestBuilders.delete("/api/talent/me/certificates/" + certId)
                .header("Authorization", talentBearer(tutor)), 200);
        assertThat(afterDelete.get("certificates")).isEmpty();
    }
}
