package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.dto.request.ApplicantSearchRequests.ApplicantFilter;
import com.moovpark.moovparkbackend.dto.request.ApplicantSearchRequests.ApplicantSort;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.JobApplication;
import com.moovpark.moovparkbackend.models.JobCategory;
import com.moovpark.moovparkbackend.models.JobPost;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.TalentProfile;
import com.moovpark.moovparkbackend.models.enums.ApplicationStage;
import com.moovpark.moovparkbackend.models.enums.EmploymentType;
import com.moovpark.moovparkbackend.models.enums.JobCategoryTrack;
import com.moovpark.moovparkbackend.models.enums.JobPostStatus;
import com.moovpark.moovparkbackend.repositories.JobApplicationRepository;
import com.moovpark.moovparkbackend.repositories.JobPostRepository;
import com.moovpark.moovparkbackend.repositories.TalentProfileRepository;
import com.moovpark.moovparkbackend.services.FlexibleAddonService;
import com.moovpark.moovparkbackend.services.talent.ApplicantSearchService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.data.domain.PageRequest;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Màn "Tất cả ứng viên": lọc nhiều tin, đếm theo trạng thái, phân trang, điểm khớp, cô lập trung tâm, chuyển hàng loạt. */
class ApplicantSearchIT extends RoleAuditTestSupport {

    @MockBean FlexibleAddonService flexibleAddonService;

    @Autowired ApplicantSearchService search;
    @Autowired JobPostRepository jobPostRepository;
    @Autowired JobApplicationRepository applicationRepository;
    @Autowired TalentProfileRepository profileRepository;

    private static final double LAT = 21.0285, LNG = 105.8542;

    private JobCategory category() {
        return jobCategoryRepository.save(JobCategory.builder()
                .groupCode("TEACHING").code("TEACH-" + uid()).slug("teach-" + uid()).name("Tutor " + uid())
                .track(JobCategoryTrack.TEACHER).needsSystemAccount(true).isActive(true).build());
    }

    private JobPost job(Partner root, JobCategory c, String subjects) {
        return jobPostRepository.save(JobPost.builder()
                .partnerId(root.getId()).jobCategoryId(c.getId()).title("Job " + uid()).slug("j-" + uid())
                .employmentType(EmploymentType.PART_TIME).country("VN").status(JobPostStatus.PUBLISHED)
                .subjects(subjects).latitude(LAT).longitude(LNG).build());
    }

    private JobApplication apply(JobPost job, String name, String subjects, Double lat, ApplicationStage stage, String cv) {
        TalentProfile p = profileRepository.save(TalentProfile.builder()
                .email("as-" + uid() + "@test.local").fullName(name).subjects(subjects).cvUrl(cv)
                .teachLatitude(lat).teachLongitude(lat == null ? null : LNG).teachRadiusKm(10).build());
        return applicationRepository.save(JobApplication.builder()
                .jobPostId(job.getId()).talentProfileId(p.getId()).stage(stage).build());
    }

    private static ApplicantFilter filter(List<ApplicationStage> stages, String q, String subject, Boolean hasCv,
                                          Integer minMatch, Double maxKm, ApplicantSort sort) {
        return new ApplicantFilter(null, stages, q, subject, null, null, hasCv, null, null, null, null, null, null,
                minMatch, maxKm, sort, null);
    }

    @Test
    @DisplayName("Gom hồ sơ mọi tin; lọc tên/môn/CV; đếm theo trạng thái bỏ qua lọc trạng thái; phân trang")
    void searchAcrossJobs() {
        Partner root = partnerRepository.save(rootCenter("AS" + uid()));
        JobCategory c = category();
        JobPost math = job(root, c, "MATH");
        JobPost ielts = job(root, c, "IELTS");
        apply(math, "Lan Nguyen", "MATH", LAT, ApplicationStage.NEW, "cv.pdf");
        apply(math, "Minh Tran", "PHYSICS", LAT, ApplicationStage.SCREENING, null);
        apply(ielts, "Lan Pham", "IELTS", LAT, ApplicationStage.SCREENING, "cv.pdf");

        var all = search.search(root.getId(), filter(null, null, null, null, null, null, null), PageRequest.of(0, 2));
        assertThat(all.totalElements()).isEqualTo(3);
        assertThat(all.content()).hasSize(2);
        assertThat(all.totalPages()).isEqualTo(2);
        assertThat(all.stageCounts().get(ApplicationStage.SCREENING)).isEqualTo(2);

        var lanScreening = search.search(root.getId(),
                filter(List.of(ApplicationStage.SCREENING), "lan", null, null, null, null, null), PageRequest.of(0, 20));
        assertThat(lanScreening.content()).extracting(r -> r.application().fullName()).containsExactly("Lan Pham");
        assertThat(lanScreening.content().get(0).jobTitle()).isEqualTo(ielts.getTitle());
        // Đếm theo trạng thái vẫn tính cả NEW dù đang lọc SCREENING.
        assertThat(lanScreening.stageCounts().get(ApplicationStage.NEW)).isEqualTo(1);

        assertThat(search.search(root.getId(), filter(null, null, "MATH", true, null, null, null), PageRequest.of(0, 20))
                .content()).extracting(r -> r.application().fullName()).containsExactly("Lan Nguyen");
    }

    @Test
    @DisplayName("Lọc và xếp theo điểm khớp, khoảng cách; trung tâm khác không thấy; tin của trung tâm khác báo 404")
    void matchAndIsolation() {
        Partner root = partnerRepository.save(rootCenter("AS" + uid()));
        Partner other = partnerRepository.save(rootCenter("AS" + uid()));
        JobPost math = job(root, category(), "MATH");
        JobPost foreign = job(other, category(), "MATH");
        apply(math, "Near match", "MATH", LAT, ApplicationStage.NEW, null);
        apply(math, "Far match", "MATH", LAT - 0.27, ApplicationStage.NEW, null);
        apply(math, "No subject", null, LAT, ApplicationStage.NEW, null);
        apply(foreign, "Foreign", "MATH", LAT, ApplicationStage.NEW, null);

        var byMatch = search.search(root.getId(), filter(null, null, null, null, null, null, ApplicantSort.MATCH), PageRequest.of(0, 20));
        assertThat(byMatch.content()).extracting(r -> r.application().fullName())
                // Đúng môn mà xa (35/60 = 58%) xếp trên không khai môn mà gần (25/60 = 42%).
                .containsExactly("Near match", "Far match", "No subject")
                .doesNotContain("Foreign");

        assertThat(search.search(root.getId(), filter(null, null, null, null, 90, null, null), PageRequest.of(0, 20))
                .content()).extracting(r -> r.application().fullName()).containsExactly("Near match");
        assertThat(search.search(root.getId(), filter(null, null, null, null, null, 10.0, null), PageRequest.of(0, 20))
                .content()).extracting(r -> r.application().fullName()).containsExactlyInAnyOrder("Near match", "No subject");

        var foreignFilter = new ApplicantFilter(foreign.getId(), null, null, null, null, null, null, null, null, null, null,
                null, null, null, null, null, null);
        assertThatThrownBy(() -> search.search(root.getId(), foreignFilter, PageRequest.of(0, 20)))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("Chuyển trạng thái hàng loạt trên nhiều tin; hồ sơ của trung tâm khác và hồ sơ đã kết thúc bị bỏ qua; xuất Excel")
    void bulkAndExport() {
        Partner root = partnerRepository.save(rootCenter("AS" + uid()));
        Partner other = partnerRepository.save(rootCenter("AS" + uid()));
        JobCategory c = category();
        JobApplication a1 = apply(job(root, c, "MATH"), "A1", "MATH", LAT, ApplicationStage.NEW, null);
        JobApplication a2 = apply(job(root, c, "IELTS"), "A2", "IELTS", LAT, ApplicationStage.NEW, null);
        JobApplication done = apply(job(root, c, "MATH"), "Done", "MATH", LAT, ApplicationStage.REJECTED, null);
        JobApplication foreign = apply(job(other, c, "MATH"), "Foreign", "MATH", LAT, ApplicationStage.NEW, null);

        var result = search.bulkMoveStage(root.getId(),
                List.of(a1.getId(), a2.getId(), done.getId(), foreign.getId()), ApplicationStage.SCREENING);

        assertThat(result.moved()).isEqualTo(2);
        assertThat(result.skipped()).isEqualTo(2);
        assertThat(applicationRepository.findById(a2.getId()).orElseThrow().getStage()).isEqualTo(ApplicationStage.SCREENING);
        assertThat(applicationRepository.findById(foreign.getId()).orElseThrow().getStage()).isEqualTo(ApplicationStage.NEW);

        byte[] xlsx = search.export(root.getId(), filter(null, null, null, null, null, null, null), List.of(), "en", "Tester");
        assertThat(xlsx).isNotEmpty();
    }
}
