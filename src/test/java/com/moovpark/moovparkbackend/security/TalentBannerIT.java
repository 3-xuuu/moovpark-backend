package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.JobCategory;
import com.moovpark.moovparkbackend.models.JobPost;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.TalentBanner;
import com.moovpark.moovparkbackend.models.enums.EmploymentType;
import com.moovpark.moovparkbackend.models.enums.JobCategoryTrack;
import com.moovpark.moovparkbackend.models.enums.JobPostStatus;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.JobPostRepository;
import com.moovpark.moovparkbackend.repositories.TalentBannerRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Banner quảng cáo ở hero talent (V187): khách chỉ thấy banner đang chạy (bật, trong khung giờ, tin còn mở), admin tạo /
 * bật tắt / xoá được, link ngoài phải là https, khách và nhân viên trung tâm không vào được route admin.
 */
class TalentBannerIT extends RoleAuditTestSupport {

    @Autowired TalentBannerRepository bannerRepository;
    @Autowired JobPostRepository jobPostRepository;

    private JobPost job(Partner org, JobPostStatus status) {
        JobCategory category = jobCategoryRepository.save(JobCategory.builder().groupCode("TEACHING").code("BN-" + uid())
                .slug("bn-" + uid()).name("Tutor " + uid()).track(JobCategoryTrack.TEACHER).needsSystemAccount(true).isActive(true).build());
        return jobPostRepository.save(JobPost.builder().partnerId(org.getId()).jobCategoryId(category.getId())
                .title("Giáo viên " + uid()).slug("bn-job-" + uid()).employmentType(EmploymentType.FULL_TIME).country("VN")
                .description("Dạy IELTS " + uid()).status(status).publishedAt(LocalDateTime.now()).build());
    }

    private TalentBanner banner(String title, TalentBanner.LinkType type, String target, boolean active,
                                LocalDateTime startsAt, LocalDateTime endsAt, int order) {
        return bannerRepository.save(TalentBanner.builder().title(title).imageUrl("talent-banners/" + uid() + ".webp")
                .linkType(type).linkTarget(target).active(active).startsAt(startsAt).endsAt(endsAt).sortOrder(order).build());
    }

    private String json(String title, String linkType, String target) {
        return "{\"title\":\"" + title + "\",\"imageUrl\":\"talent-banners/x.webp\",\"linkType\":\"" + linkType
                + "\",\"linkTarget\":\"" + target + "\",\"sortOrder\":1}";
    }

    @Test
    @DisplayName("Khách chỉ thấy banner đang chạy: tắt, chưa tới giờ, hết giờ và tin đã đóng đều bị bỏ; đúng thứ tự")
    void publicListShowsOnlyLiveBanners() throws Exception {
        Partner center = rootCenter("Banner Center " + uid());
        center.setSlug("bn-center-" + uid());
        center = partnerRepository.save(center);
        JobPost open = job(center, JobPostStatus.PUBLISHED);
        JobPost closed = job(center, JobPostStatus.CLOSED);
        String tag = uid();
        LocalDateTime now = LocalDateTime.now();
        banner("second-" + tag, TalentBanner.LinkType.JOB, open.getSlug(), true, null, null, 2);
        banner("first-" + tag, TalentBanner.LinkType.CENTER, center.getSlug(), true, now.minusDays(1), now.plusDays(1), 1);
        banner("off-" + tag, TalentBanner.LinkType.EXTERNAL, "https://example.com", false, null, null, 0);
        banner("future-" + tag, TalentBanner.LinkType.EXTERNAL, "https://example.com", true, now.plusDays(1), null, 0);
        banner("expired-" + tag, TalentBanner.LinkType.EXTERNAL, "https://example.com", true, null, now.minusMinutes(1), 0);
        banner("closed-job-" + tag, TalentBanner.LinkType.JOB, closed.getSlug(), true, null, null, 0);

        String body = body(mockMvc.perform(get("/api/public/talent/banners")).andReturn());
        assertThat(body).contains("first-" + tag, "second-" + tag)
                .doesNotContain("off-" + tag, "future-" + tag, "expired-" + tag, "closed-job-" + tag);
        assertThat(body.indexOf("first-" + tag)).isLessThan(body.indexOf("second-" + tag));
        assertThat(body).contains("\"href\":\"/jobs/" + open.getSlug() + "\"", "\"href\":\"/centers/" + center.getSlug() + "\"");
    }

    @Test
    @DisplayName("Admin tạo, tắt, xoá banner; link ngoài không phải https và slug sai bị từ chối")
    void adminManagesBanners() throws Exception {
        var admin = user("sysadmin", UserRole.SYSTEM_ADMIN);
        String tag = uid();

        var created = mockMvc.perform(post("/api/admin/talent/banners").header("Authorization", bearer(admin))
                .contentType("application/json").content(json("ads-" + tag, "EXTERNAL", "https://moovpark.com/ads"))).andReturn();
        assertThat(created.getResponse().getStatus()).isEqualTo(201);
        Integer id = bannerRepository.findAll().stream().filter(b -> b.getTitle().equals("ads-" + tag)).findFirst().orElseThrow().getId();
        assertThat(body(mockMvc.perform(get("/api/public/talent/banners")).andReturn())).contains("ads-" + tag);

        for (String bad : new String[]{"javascript:alert(1)", "http://moovpark.com", "https://"}) {
            assertThat(mockMvc.perform(post("/api/admin/talent/banners").header("Authorization", bearer(admin))
                    .contentType("application/json").content(json("bad-" + tag, "EXTERNAL", bad))).andReturn().getResponse().getStatus())
                    .as(bad).isEqualTo(400);
        }
        assertThat(mockMvc.perform(post("/api/admin/talent/banners").header("Authorization", bearer(admin))
                .contentType("application/json").content(json("bad-" + tag, "JOB", "no-such-job-" + tag))).andReturn().getResponse().getStatus())
                .isEqualTo(400);

        assertThat(mockMvc.perform(patch("/api/admin/talent/banners/" + id + "/active").param("value", "false")
                .header("Authorization", bearer(admin))).andReturn().getResponse().getStatus()).isEqualTo(200);
        assertThat(body(mockMvc.perform(get("/api/public/talent/banners")).andReturn())).doesNotContain("ads-" + tag);

        assertThat(mockMvc.perform(delete("/api/admin/talent/banners/" + id).header("Authorization", bearer(admin)))
                .andReturn().getResponse().getStatus()).isEqualTo(204);
        assertThat(bannerRepository.findById(id)).isEmpty();
    }

    @Test
    @DisplayName("Khách và chủ trung tâm không vào được route admin banner")
    void nonAdminsAreBlocked() throws Exception {
        assertThat(mockMvc.perform(get("/api/admin/talent/banners")).andReturn().getResponse().getStatus()).isIn(401, 403);
        var owner = ownerUserOf(rootCenter("Owner " + uid()));
        assertThat(mockMvc.perform(get("/api/admin/talent/banners").header("Authorization", bearer(owner)))
                .andReturn().getResponse().getStatus()).isEqualTo(403);
        assertThat(mockMvc.perform(post("/api/admin/talent/banners").header("Authorization", bearer(owner))
                .contentType("application/json").content(json("x", "EXTERNAL", "https://example.com"))).andReturn().getResponse().getStatus())
                .isEqualTo(403);
    }
}
