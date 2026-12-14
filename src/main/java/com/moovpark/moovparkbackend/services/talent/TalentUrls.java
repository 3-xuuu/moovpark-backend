package com.moovpark.moovparkbackend.services.talent;

import com.moovpark.moovparkbackend.models.JobPost;

/**
 * URL công khai của talent.moovpark.com: tin {@code /viec-lam/{slug}-{id}}, trung tâm {@code /tuyen-dung/{slug}-{id}}.
 * Id ở cuối là khóa tra cứu, slug chỉ để đẹp URL và để đổi tiêu đề không làm link cũ chết (web 301 về slug đúng).
 * Route cũ {@code /jobs/{slug}} vẫn chạy và được web 301 sang dạng này.
 */
public final class TalentUrls {

    private TalentUrls() {}

    public static String jobPath(String slug, Integer id) {
        return "/viec-lam/" + slug + "-" + id;
    }

    public static String jobUrl(String baseUrl, JobPost job) {
        return trim(baseUrl) + jobPath(job.getSlug(), job.getId());
    }

    public static String centerPath(String slug, Integer id) {
        return "/tuyen-dung/" + slug + "-" + id;
    }

    private static String trim(String base) {
        return base != null && base.endsWith("/") ? base.substring(0, base.length() - 1) : base;
    }
}
