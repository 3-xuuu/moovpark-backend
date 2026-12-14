package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.dto.request.JobPostRequests.CreateJobPostRequest;
import com.moovpark.moovparkbackend.dto.request.JobPostRequests.TutoringJobFilter;
import com.moovpark.moovparkbackend.dto.response.JobPostResponses.PublicJobSummary;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.JobApplication;
import com.moovpark.moovparkbackend.models.JobCategory;
import com.moovpark.moovparkbackend.models.JobPost;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.TalentProfile;
import com.moovpark.moovparkbackend.models.enums.EmploymentType;
import com.moovpark.moovparkbackend.models.enums.JobCategoryTrack;
import com.moovpark.moovparkbackend.models.enums.JobPostStatus;
import com.moovpark.moovparkbackend.models.enums.SalaryUnit;
import com.moovpark.moovparkbackend.repositories.JobApplicationRepository;
import com.moovpark.moovparkbackend.repositories.JobPostRepository;
import com.moovpark.moovparkbackend.repositories.TalentProfileRepository;
import com.moovpark.moovparkbackend.services.FlexibleAddonService;
import com.moovpark.moovparkbackend.services.JobApplicationService;
import com.moovpark.moovparkbackend.services.JobPostService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.data.domain.PageRequest;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Tin tuyển gia sư: lọc môn/khối/khoảng cách trên trang công khai, toạ độ mặc định, điểm khớp ở Kanban. */
class TalentTutoringSearchIT extends RoleAuditTestSupport {

    @MockBean FlexibleAddonService flexibleAddonService;

    /** Tin công khai chỉ hiện khi trung tâm còn add-on Talent (B14): ở đây coi mọi trung tâm đều còn. */
    @org.junit.jupiter.api.BeforeEach
    void everyCenterIsEntitled() {
        org.mockito.Mockito.when(flexibleAddonService.entitledRootIds(
                com.moovpark.moovparkbackend.models.enums.FlexibleAddonCode.TALENT_NETWORK)).thenAnswer(inv ->
                partnerRepository.findAll().stream().map(Partner::getId).collect(java.util.stream.Collectors.toSet()));
        org.mockito.Mockito.when(flexibleAddonService.hasEntitlement(org.mockito.ArgumentMatchers.anyInt(),
                org.mockito.ArgumentMatchers.eq(com.moovpark.moovparkbackend.models.enums.FlexibleAddonCode.TALENT_NETWORK)))
                .thenReturn(true);
    }

    @Autowired JobPostService jobPosts;
    @Autowired JobApplicationService applications;
    @Autowired JobPostRepository jobPostRepository;
    @Autowired JobApplicationRepository applicationRepository;
    @Autowired TalentProfileRepository profileRepository;

    // Hồ Gươm; ~5 km và ~30 km về phía nam.
    private static final double LAT = 21.0285, LNG = 105.8542;

    private JobCategory category() {
        return jobCategoryRepository.save(JobCategory.builder()
                .groupCode("TEACHING").code("TEACH-" + uid()).slug("teach-" + uid()).name("Tutor " + uid())
                .track(JobCategoryTrack.TEACHER).needsSystemAccount(true).isActive(true).build());
    }

    private JobPost post(Partner root, JobCategory category, String title, String subjects, Double lat, boolean online) {
        return jobPostRepository.save(JobPost.builder()
                .partnerId(root.getId()).jobCategoryId(category.getId()).title(title).slug("t-" + uid())
                .employmentType(EmploymentType.PART_TIME).country("VN").status(JobPostStatus.PUBLISHED)
                .publishedAt(java.time.LocalDateTime.now())
                .subjects(subjects).gradeLevels("PRIMARY")
                .latitude(lat).longitude(lat == null ? null : LNG).online(online).build());
    }

    private List<PublicJobSummary> search(String keyword, TutoringJobFilter filter) {
        return jobPosts.searchPublicJobs(null, null, null, null, null, keyword, null, null, filter,
                false, PageRequest.of(0, 20)).getContent();
    }

    @Test
    @DisplayName("Lọc theo vị trí: trong bán kính và lớp online lọt qua, xếp gần trước; xa hơn bán kính bị loại; toạ độ công khai làm tròn")
    void locationFilter() {
        Partner root = partnerRepository.save(rootCenter("TS" + uid()));
        JobCategory c = category();
        String tag = "geo" + uid();
        JobPost near = post(root, c, tag + " near", "MATH", LAT - 0.045, false);
        JobPost here = post(root, c, tag + " here", "MATH", LAT, false);
        JobPost far = post(root, c, tag + " far", "MATH", LAT - 0.27, false);
        JobPost online = post(root, c, tag + " online", "MATH", null, true);

        List<PublicJobSummary> found = search(tag, new TutoringJobFilter(null, null, LAT, LNG, 10, null));

        assertThat(found).extracting(PublicJobSummary::slug)
                .containsExactly(here.getSlug(), near.getSlug(), online.getSlug())
                .doesNotContain(far.getSlug());
        assertThat(found.get(1).distanceKm()).isBetween(4.5, 5.5);
        // Toạ độ công khai làm tròn ~1 km (lớp có thể ở nhà học sinh).
        assertThat(found.get(0).latitude()).isEqualTo(21.03);

        assertThat(search(tag, new TutoringJobFilter(null, null, LAT, LNG, 50, null)))
                .extracting(PublicJobSummary::slug).contains(far.getSlug());
        assertThat(search(tag, new TutoringJobFilter(null, null, null, null, null, true)))
                .extracting(PublicJobSummary::slug).containsExactly(online.getSlug());
    }

    @Test
    @DisplayName("Lọc môn khớp đúng mã, không khớp nhầm chuỗi con; mã lạ báo lỗi")
    void subjectFilter() {
        Partner root = partnerRepository.save(rootCenter("TS" + uid()));
        JobCategory c = category();
        String tag = "sub" + uid();
        JobPost ielts = post(root, c, tag + " ielts", "ENGLISH,IELTS", LAT, false);
        post(root, c, tag + " math", "MATH", LAT, false);

        assertThat(search(tag, new TutoringJobFilter("ielts", "PRIMARY", null, null, null, null)))
                .extracting(PublicJobSummary::slug).containsExactly(ielts.getSlug());
        assertThat(search(tag, new TutoringJobFilter("ENGLISH", "ADULT", null, null, null, null))).isEmpty();
        assertThatThrownBy(() -> search(tag, new TutoringJobFilter("NOPE", null, null, null, null, null)))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("Tạo tin không chấm bản đồ thì lấy toạ độ trung tâm; lưu môn, khối, đơn vị lương, khung giờ")
    void createUsesCenterLocation() {
        Partner root = rootCenter("TS" + uid());
        root.setLatitude(LAT);
        root.setLongitude(LNG);
        root = partnerRepository.save(root);
        var clazz = classOf(root);

        var created = jobPosts.createJobPost(new CreateJobPostRequest(
                category().getId(), "IELTS tutor " + uid(), EmploymentType.PART_TIME, 200_000, 250_000, "VND",
                "VN", null, null, null, 1, null, null, null, null, null, null, null, null, false,
                SalaryUnit.SESSION, List.of("ielts"), List.of("UPPER_SECONDARY"), null, null, false,
                List.of("TUE_EVENING"), clazz.getId(),
                null, null, null, null, null, null, null, null, null), root.getId());

        JobPost saved = jobPostRepository.findById(created.id()).orElseThrow();
        assertThat(saved.getLatitude()).isEqualTo(LAT);
        assertThat(saved.getLongitude()).isEqualTo(LNG);
        assertThat(saved.getSubjects()).isEqualTo("IELTS");
        assertThat(saved.getSalaryUnit()).isEqualTo(SalaryUnit.SESSION);
        assertThat(saved.getScheduleSlots()).isEqualTo("TUE_EVENING");
        assertThat(created.salaryUnit()).isEqualTo(SalaryUnit.SESSION);
        assertThat(saved.getClassId()).isEqualTo(clazz.getId());
        assertThat(jobPosts.getJobPost(created.id(), root.getId()).className()).isEqualTo(clazz.getClassName());

        // Lớp của trung tâm khác bị từ chối như không tồn tại.
        var foreignClass = classOf(partnerRepository.save(rootCenter("TS" + uid())));
        Integer rootId = root.getId();
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> jobPosts.updateJobPost(created.id(),
                new com.moovpark.moovparkbackend.dto.request.JobPostRequests.UpdateJobPostRequest(null, null, null, null, null,
                        null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null,
                        null, null, null, null, null, foreignClass.getId(),
                        null, null, null, null, null, null, null, null, null), rootId))
                .isInstanceOf(com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("Kanban: hồ sơ ứng viên có môn, khối và điểm khớp với tin")
    void kanbanShowsMatch() {
        Partner root = partnerRepository.save(rootCenter("TS" + uid()));
        JobPost job = post(root, category(), "match " + uid(), "MATH", LAT, false);
        TalentProfile tutor = profileRepository.save(TalentProfile.builder()
                .email("tm-" + uid() + "@test.local").fullName("Tutor").subjects("MATH").gradeLevels("PRIMARY")
                .teachLatitude(21.03).teachLongitude(105.85).teachRadiusKm(5).build());
        applicationRepository.save(JobApplication.builder().jobPostId(job.getId()).talentProfileId(tutor.getId()).build());

        var card = applications.listApplications(job.getId(), root.getId(), PageRequest.of(0, 10)).getContent().get(0);

        assertThat(card.subjects()).containsExactly("MATH");
        assertThat(card.match()).isNotNull();
        assertThat(card.match().score()).isEqualTo(100);
    }
}
