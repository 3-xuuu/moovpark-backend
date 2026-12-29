package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.JobCategory;
import com.moovpark.moovparkbackend.models.JobPost;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.enums.*;
import com.moovpark.moovparkbackend.repositories.JobPostRepository;
import com.moovpark.moovparkbackend.services.JobPostService;
import com.moovpark.moovparkbackend.services.FlexibleAddonService;
import com.moovpark.moovparkbackend.services.talent.JobPostPublishValidator;
import com.moovpark.moovparkbackend.services.talent.TalentCatalogService;
import com.moovpark.moovparkbackend.services.talent.TalentJobBackfillRunner;
import com.moovpark.moovparkbackend.services.talent.TalentJobSearchService;
import com.moovpark.moovparkbackend.services.talent.TalentJobSearchService.Query;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Tìm việc kiểu JobsGo: lọc OR trong nhóm / AND giữa nhóm, facet disjunctive, nhóm lương, sắp xếp, backfill, validator đăng tin. */
class TalentJobSearchIT extends RoleAuditTestSupport {

    @MockBean FlexibleAddonService flexibleAddonService;

    @org.junit.jupiter.api.BeforeEach
    void everyCenterIsEntitled() {
        org.mockito.Mockito.when(flexibleAddonService.entitledRootIds(FlexibleAddonCode.TALENT_NETWORK)).thenAnswer(inv ->
                partnerRepository.findAll().stream().map(Partner::getId).collect(java.util.stream.Collectors.toSet()));
        org.mockito.Mockito.when(flexibleAddonService.hasEntitlement(org.mockito.ArgumentMatchers.anyInt(),
                org.mockito.ArgumentMatchers.eq(FlexibleAddonCode.TALENT_NETWORK))).thenReturn(true);
        search.clearCache();
    }

    @Autowired com.moovpark.moovparkbackend.repositories.TalentSeoLandingRepository seoLandingRepository;
    @Autowired JobPostRepository jobPostRepository;
    @Autowired TalentJobSearchService search;
    @Autowired TalentCatalogService catalog;
    @Autowired JobPostService jobPosts;
    @Autowired TalentJobBackfillRunner backfill;

    @Autowired org.springframework.jdbc.core.JdbcTemplate wardJdbc;

    @Test
    @DisplayName("Lọc phường/xã nhận cả slug trên URL lẫn mã")
    void wardFilterAcceptsSlugAndCode() {
        Partner root = partnerRepository.save(rootCenter("TJ" + uid()));
        String tag = "zk" + uid().replace("-", "");
        String code = "W" + uid().substring(0, 8).toUpperCase();
        String slug = "phuong-" + code.toLowerCase();
        wardJdbc.update("INSERT INTO geo_wards (code, province_code, name, slug) VALUES (?, 'HN', ?, ?)", code, slug, slug);
        post(root, category(), tag, j -> j.setWardCode(code));

        for (String value : List.of(slug, code)) {
            assertThat(search.search(new Query(tag, null, List.of("HN"), List.of(value), null, null, null, null, null, null,
                    null, null, "newest", 0, 20, false, null)).total()).as(value).isEqualTo(1);
        }
        assertThat(search.search(new Query(tag, null, List.of("HN"), List.of("khong-co"), null, null, null, null, null, null,
                null, null, "newest", 0, 20, false, null)).total()).isZero();
    }

    private JobCategory category() {
        return jobCategoryRepository.save(JobCategory.builder()
                .groupCode("TEACHING").code("TEACH-" + uid()).slug("teach-" + uid()).name("Teacher " + uid())
                .track(JobCategoryTrack.TEACHER).needsSystemAccount(true).isActive(true).build());
    }

    /** Tin có từ khóa duy nhất {@code tag} trong tiêu đề để các test không lẫn dữ liệu của nhau. */
    private JobPost post(Partner root, JobCategory c, String tag, java.util.function.Consumer<JobPost> tweak) {
        JobPost jp = JobPost.builder()
                .partnerId(root.getId()).jobCategoryId(c.getId()).title("Job " + tag).slug("t-" + uid())
                .employmentType(EmploymentType.FULL_TIME).country("VN").status(JobPostStatus.PUBLISHED)
                .publishedAt(LocalDateTime.now()).provinceCode("HN").jobLevel(JobLevel.TEACHER)
                .experienceReq(ExperienceReq.NONE).educationReq(EducationReq.NONE).workMode(WorkMode.ONSITE)
                .fieldCodes(new String[]{"MATH"}).certificateCodes(new String[]{})
                .salaryMin(8_000_000).salaryMax(12_000_000).salaryCurrency("VND")
                .salaryUnit(SalaryUnit.MONTH).searchText(tag.toLowerCase()).build();
        tweak.accept(jp);
        return jobPostRepository.save(jp);
    }

    private Query q(String tag, java.util.function.UnaryOperator<QueryBuilder> f) {
        return f.apply(new QueryBuilder(tag)).build();
    }

    /** Dựng Query gọn cho test. */
    private static final class QueryBuilder {
        final String tag;
        List<String> province, field, type, level, exp, edu, cert, mode, salary;
        String sort = "newest";

        QueryBuilder(String tag) {
            this.tag = tag;
        }

        QueryBuilder province(String... v) { province = List.of(v); return this; }
        QueryBuilder field(String... v) { field = List.of(v); return this; }
        QueryBuilder type(String... v) { type = List.of(v); return this; }
        QueryBuilder level(String... v) { level = List.of(v); return this; }
        QueryBuilder mode(String... v) { mode = List.of(v); return this; }
        QueryBuilder salary(String... v) { salary = List.of(v); return this; }
        QueryBuilder sort(String v) { sort = v; return this; }

        Query build() {
            return new Query(tag, null, province, null, field, type, level, exp, edu, cert, mode, salary, sort, 0, 20, true, null);
        }
    }

    @Test
    @DisplayName("Cùng nhóm OR, khác nhóm AND; facet đếm bỏ qua chính nhóm đó")
    void orWithinGroupAndAcrossGroups() {
        Partner root = partnerRepository.save(rootCenter("TJ" + uid()));
        JobCategory c = category();
        String tag = "zq" + uid().replace("-", "");
        post(root, c, tag + "a", j -> {});
        post(root, c, tag + "b", j -> { j.setProvinceCode("HCM"); j.setFieldCodes(new String[]{"ENGLISH"}); });
        post(root, c, tag + "c", j -> { j.setProvinceCode("HCM"); j.setEmploymentType(EmploymentType.PART_TIME); });

        var all = search.search(q(tag, b -> b));
        assertThat(all.total()).isEqualTo(3);

        var hnOrHcm = search.search(q(tag, b -> b.province("hn", "HCM")));
        assertThat(hnOrHcm.total()).isEqualTo(3);

        var hcmPart = search.search(q(tag, b -> b.province("HCM").type("part-time")));
        assertThat(hcmPart.total()).isEqualTo(1);
        // Slug cũ (tiếng Việt) vẫn được nhận để bộ lọc/URL đã lưu không vỡ.
        assertThat(search.search(q(tag, b -> b.province("HCM").type("ban-thoi-gian"))).total()).isEqualTo(1);
        // Facet tỉnh bỏ điều kiện tỉnh nhưng giữ điều kiện loại hình: 1 tin part-time ở HCM, 0 ở HN.
        assertThat(hcmPart.facets().get("province")).containsEntry("HCM", 1L).doesNotContainKey("HN");
        // Facet loại hình bỏ điều kiện loại hình nhưng giữ tỉnh HCM: 1 full-time + 1 part-time.
        assertThat(hcmPart.facets().get("type")).containsEntry("FULL_TIME", 1L).containsEntry("PART_TIME", 1L);

        var english = search.search(q(tag, b -> b.field("english")));
        assertThat(english.total()).isEqualTo(1);
        // Giá trị lạ cho 0 tin, không bị bỏ qua.
        assertThat(search.search(q(tag, b -> b.level("khong-ton-tai"))).total()).isZero();
    }

    @Test
    @DisplayName("Nhóm lương: xếp theo mức cao nhất, giờ gộp buổi, thỏa thuận, USD không lọt vào nhóm VND")
    void salaryBuckets() {
        Partner root = partnerRepository.save(rootCenter("TJ" + uid()));
        JobCategory c = category();
        String tag = "zs" + uid().replace("-", "");
        post(root, c, tag + "a", j -> {}); // 8–12 triệu/tháng: nằm ở 10–15, không ở 5–10 vì trả tới 12
        post(root, c, tag + "b", j -> { j.setSalaryUnit(SalaryUnit.SESSION); j.setSalaryMin(150_000); j.setSalaryMax(180_000); });
        post(root, c, tag + "c", j -> { j.setSalaryMin(null); j.setSalaryMax(null); j.setSalaryNegotiable(true); });
        post(root, c, tag + "d", j -> { j.setSalaryCurrency("USD"); });

        assertThat(search.search(q(tag, b -> b.salary("m-5-10"))).total()).isZero();
        assertThat(search.search(q(tag, b -> b.salary("m-10-15"))).total()).isEqualTo(1);
        assertThat(search.search(q(tag, b -> b.salary("h-100-200"))).total()).isEqualTo(1);
        assertThat(search.search(q(tag, b -> b.salary("negotiable"))).total()).isEqualTo(1);
        assertThat(search.search(q(tag, b -> b.salary("m-10-15", "h-100-200"))).total()).isEqualTo(2);
        var facets = search.search(q(tag, b -> b)).facets().get("salary");
        assertThat(facets).containsEntry("m-5-10", 0L).containsEntry("m-10-15", 1L).containsEntry("h-100-200", 1L).containsEntry("negotiable", 1L);
    }

    @Test
    @DisplayName("Ranh giới nhóm lương: đúng mức trần thuộc nhóm dưới; tin chỉ ghi mức thấp nhất vẫn vào một nhóm")
    void salaryBucketEdges() {
        Partner root = partnerRepository.save(rootCenter("TJ" + uid()));
        JobCategory c = category();
        String tag = "ze" + uid().replace("-", "");
        post(root, c, tag + "a", j -> { j.setSalaryMin(5_000_000); j.setSalaryMax(10_000_000); });
        post(root, c, tag + "b", j -> { j.setSalaryMin(10_000_000); j.setSalaryMax(20_000_000); });
        post(root, c, tag + "c", j -> { j.setSalaryMin(7_000_000); j.setSalaryMax(null); });
        post(root, c, tag + "d", j -> { j.setSalaryMin(3_000_000); j.setSalaryMax(5_000_000); });

        var facets = search.search(q(tag, b -> b)).facets().get("salary");
        assertThat(facets).containsEntry("m-0-5", 1L).containsEntry("m-5-10", 2L).containsEntry("m-10-15", 0L)
                .containsEntry("m-15-20", 1L);
    }

    @Test
    @DisplayName("Mỗi loại tiền một bộ mốc: tin SGD chỉ vào nhóm SGD, không quy đổi sang nhóm VND")
    void salaryBucketsPerCurrency() {
        Partner root = partnerRepository.save(rootCenter("TJ" + uid()));
        JobCategory c = category();
        String tag = "zc" + uid().replace("-", "");
        post(root, c, tag + "a", j -> { j.setCountry("SG"); j.setSalaryCurrency("sgd"); j.setSalaryMin(3_200); j.setSalaryMax(3_800); });
        post(root, c, tag + "b", j -> {}); // VND

        assertThat(search.search(q(tag, b -> b.salary("sg-m-3000-4000"))).total()).isEqualTo(1);
        assertThat(search.search(q(tag, b -> b.salary("m-0-5"))).total()).isZero();
        var facets = search.search(q(tag, b -> b)).facets().get("salary");
        assertThat(facets).containsEntry("sg-m-3000-4000", 1L).containsEntry("sg-m-0-3000", 0L).containsEntry("m-10-15", 1L);
    }

    @Test
    @DisplayName("Tin hết hạn / chưa duyệt bị ẩn; sắp xếp lương cao và phân trang")
    void hiddenAndSort() {
        Partner root = partnerRepository.save(rootCenter("TJ" + uid()));
        JobCategory c = category();
        String tag = "zh" + uid().replace("-", "");
        post(root, c, tag + "low", j -> { j.setSalaryMax(9_000_000); });
        post(root, c, tag + "high", j -> { j.setSalaryMax(40_000_000); });
        post(root, c, tag + "neg", j -> { j.setSalaryMin(null); j.setSalaryMax(null); j.setSalaryNegotiable(true); });
        post(root, c, tag + "old", j -> j.setExpiresAt(LocalDateTime.now().minusDays(1)));
        post(root, c, tag + "draft", j -> j.setStatus(JobPostStatus.DRAFT));

        var res = search.search(q(tag, b -> b.sort("highest-salary")));
        assertThat(res.total()).isEqualTo(3);
        assertThat(res.items()).extracting(i -> i.title()).containsExactly("Job " + tag + "high", "Job " + tag + "low", "Job " + tag + "neg");
    }

    private List<String> titles(String tag, String sort, int page, int size) {
        return search.search(new Query(tag, null, null, null, null, null, null, null, null, null, null, null, sort, page, size, false, null))
                .items().stream().map(i -> i.title().substring(("Job " + tag).length())).toList();
    }

    @Test
    @DisplayName("Mới nhất / phù hợp nhất xếp theo lần làm mới, tin Gấp không được xếp trên; lương cao nhất không bị ảnh hưởng")
    void refreshedPostRisesAndUrgentDoesNot() {
        Partner root = partnerRepository.save(rootCenter("TJ" + uid()));
        JobCategory c = category();
        String tag = "zr" + uid().replace("-", "");
        LocalDateTime now = LocalDateTime.now();
        post(root, c, tag + "urgent", j -> { j.setPublishedAt(now.minusDays(2)); j.setUrgent(true); j.setSalaryMax(20_000_000); });
        post(root, c, tag + "new", j -> { j.setPublishedAt(now.minusDays(1)); j.setSalaryMax(30_000_000); });
        JobPost old = post(root, c, tag + "old", j -> { j.setPublishedAt(now.minusDays(9)); j.setBumpedAt(now.minusDays(9)); });

        assertThat(titles(tag, "newest", 0, 20)).containsExactly("new", "urgent", "old");
        assertThat(search.search(q(tag, b -> b)).items()).allMatch(i -> i.refreshedAt() == null);

        old.setBumpedAt(now);
        jobPostRepository.save(old);

        assertThat(titles(tag, "newest", 0, 20)).containsExactly("old", "new", "urgent");
        assertThat(titles(tag, "best-match", 0, 20)).containsExactly("old", "new", "urgent");
        assertThat(titles(tag, "highest-salary", 0, 20)).containsExactly("new", "urgent", "old");
        var top = search.search(q(tag, b -> b)).items().get(0);
        assertThat(top.refreshedAt()).isNotNull();
        assertThat(top.publishedAt()).isBefore(now.minusDays(8));
    }

    @Test
    @DisplayName("Tin đẩy trộn tối đa 30% mỗi trang: tin vừa làm mới vẫn ở trang 1, phân trang đủ, không trùng, tổng đúng")
    void boostedPostsAreMixedIn() {
        Partner root = partnerRepository.save(rootCenter("TJ" + uid()));
        JobCategory c = category();
        String tag = "zm" + uid().replace("-", "");
        LocalDateTime now = LocalDateTime.now();
        for (int i = 0; i < 12; i++) post(root, c, tag + "boost" + i, j -> j.setFeaturedUntil(now.plusDays(3)));
        for (int i = 0; i < 9; i++) {
            int days = i + 1;
            post(root, c, tag + "plain" + i, j -> { j.setPublishedAt(now.minusDays(days)); j.setBumpedAt(now.minusDays(days)); });
        }

        // Khung xoay 10 phút có thể đổi giữa hai lần gọi: làm lại một lần nếu gặp đúng lúc đó.
        List<String> seen = List.of();
        for (int attempt = 0; attempt < 2; attempt++) {
            List<String> first = titles(tag, "newest", 0, 10);
            assertThat(first).hasSize(10).startsWith("boost" + first.get(0).substring(5)).contains("plain0");
            assertThat(first.stream().filter(t -> t.startsWith("boost"))).hasSize(3);
            seen = new java.util.ArrayList<>(first);
            seen.addAll(titles(tag, "newest", 1, 10));
            seen.addAll(titles(tag, "newest", 2, 10));
            if (new java.util.HashSet<>(seen).size() == 21) break;
        }
        assertThat(seen).hasSize(21).doesNotHaveDuplicates();
        assertThat(search.search(q(tag, b -> b)).total()).isEqualTo(21);
        assertThat(titles(tag, "newest", 3, 10)).isEmpty();
        // Lương cao nhất không chen tin đẩy.
        assertThat(titles(tag, "highest-salary", 0, 20)).hasSize(20);
    }

    @Test
    @DisplayName("Từ khóa không dấu khớp tiêu đề có dấu; catalog có đủ nhóm")
    void unaccentedKeywordAndCatalog() {
        Partner root = partnerRepository.save(rootCenter("TJ" + uid()));
        String tag = "zk" + uid().replace("-", "");
        JobCategory c = category();
        post(root, c, tag, j -> j.setSearchText("giao vien tieng anh " + tag));
        assertThat(search.search(new Query("giáo viên tiếng anh " + tag, null, null, null, null, null, null, null, null, null,
                null, null, "newest", 0, 20, false, null)).total()).isEqualTo(1);

        // Lọc theo trung tâm: cùng từ khóa, chỉ tin của đúng partner.
        assertThat(search.search(new Query(tag, null, null, null, null, null, null, null, null, null,
                null, null, "newest", 0, 20, false, root.getId())).total()).isEqualTo(1);
        assertThat(search.search(new Query(tag, null, null, null, null, null, null, null, null, null,
                null, null, "newest", 0, 20, false, root.getId() + 1_000_000)).total()).isZero();

        var cat = catalog.catalog("vi", null);
        assertThat(cat.fields()).extracting(f -> f.slug()).contains("math", "english", "ielts");
        assertThat(cat.salaryBuckets()).extracting(b -> b.code())
                .contains("m-0-5", "m-5-10", "m-30", "h-0-100", "h-100-200", "h-300", "sg-m-3000-4000", "sg-h-80", "negotiable");
        assertThat(cat.salaryBuckets()).extracting(b -> b.name()).contains("5–10 triệu VND", "3.000–4.000 SGD", "Trên 80 SGD/giờ");
        assertThat(cat.types()).extracting(t -> t.slug()).contains("part-time", "home-tutor");
        assertThat(cat.levels()).extracting(l -> l.slug()).contains("teacher");
        assertThat(cat.wards()).isNull();
        assertThat(cat.provinces()).hasSize(34);
        assertThat(cat.areas()).filteredOn(a -> a.country().equals("VN")).hasSize(34);
        assertThat(cat.areas()).filteredOn(a -> a.slug().equals("ile-de-france")).singleElement()
                .satisfies(a -> assertThat(a.aliases()).contains("Paris"));
    }

    @Test
    @DisplayName("Backfill điền search_text, mã tỉnh, cấp bậc cho tin cũ và chạy lại không đổi gì")
    void backfillIsIdempotent() {
        Partner root = partnerRepository.save(rootCenter("TJ" + uid()));
        JobCategory c = category();
        JobPost old = post(root, c, "legacy" + uid().replace("-", ""), j -> { j.setSearchText(null); j.setProvinceCode(null); j.setJobLevel(null); });
        ReflectionTestUtils.setField(old, "province", "Hà Nội");
        jobPostRepository.save(old);

        int first = backfill.backfill();
        assertThat(first).isGreaterThanOrEqualTo(1);
        JobPost after = jobPostRepository.findById(old.getId()).orElseThrow();
        assertThat(after.getSearchText()).isNotBlank();
        assertThat(after.getProvinceCode()).isEqualTo("HA-NOI");
        assertThat(after.getJobLevel()).isNotNull();
        assertThat(backfill.backfill()).isZero();
    }

    @Test
    @DisplayName("Validator đăng tin báo đủ các trường thiếu; tin đủ trường qua được")
    void publishValidator() {
        JobPost bare = JobPost.builder().title("x").description("short").workMode(WorkMode.ONSITE).build();
        var validator = new JobPostPublishValidator(true);
        {
            assertThat(validator.missing(bare)).contains("fieldCodes", "jobLevel", "province", "salary", "experienceReq",
                    "educationReq", "description");
            assertThatThrownBy(() -> validator.assertComplete(bare))
                    .isInstanceOf(com.moovpark.moovparkbackend.exceptions.BusinessException.class);
            JobPost ok = JobPost.builder().title("x").description("x".repeat(60)).workMode(WorkMode.ONSITE)
                    .fieldCodes(new String[]{"MATH"}).jobLevel(JobLevel.TEACHER).provinceCode("HN").salaryNegotiable(true)
                    .experienceReq(ExperienceReq.NONE).educationReq(EducationReq.NONE).build();
            assertThat(validator.missing(ok)).isEmpty();
        }
    }

    @Test
    @DisplayName("API công khai: ẩn danh gọi được search, catalog, slugs và chi tiết theo id")
    void publicEndpointsAreAnonymous() throws Exception {
        Partner root = partnerRepository.save(rootCenter("TJ" + uid()));
        String tag = "ze" + uid().replace("-", "");
        JobPost jp = post(root, category(), tag, j -> {});
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/public/talent/jobs/search")
                        .param("q", tag).param("facets", "true"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.total").value(1))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.facets.province.HN").value(1));
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/public/talent/catalog").param("lang", "vi"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.salaryBuckets.length()").value(20));
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/public/talent/jobs/slugs"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk());
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/public/talent/jobs/" + jp.getId()))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.id").value(jp.getId()));

        // Landing SEO ghi đè: có dòng → 200 kèm map ngôn ngữ; không có → 204 (web dùng template).
        String path = "/jobs-it-" + uid();
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/public/talent/seo-landing").param("path", path))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isNoContent());
        seoLandingRepository.save(com.moovpark.moovparkbackend.models.TalentSeoLanding.builder().path(path)
                .titleI18n(java.util.Map.of("en", "Custom title")).noindex(true).updatedAt(java.time.LocalDateTime.now()).build());
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/public/talent/seo-landing").param("path", path))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.titleI18n.en").value("Custom title"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.noindex").value(true));
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/public/talent/seo-landing/noindex"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$[?(@ == '" + path + "')]").isNotEmpty());
        seoLandingRepository.deleteById(path);
    }
}
