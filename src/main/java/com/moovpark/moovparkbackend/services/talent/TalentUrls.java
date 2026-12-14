package com.moovpark.moovparkbackend.services.talent;

import com.moovpark.moovparkbackend.models.JobPost;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.utils.SlugGenerator;

/**
 * URL công khai của talent.moovpark.com: tin {@code /jobs/{slug}-{id}}, trung tâm {@code /centers/{slug}-{id}}.
 * Id ở cuối là khóa tra cứu, slug chỉ để đẹp URL và để đổi tiêu đề không làm link cũ chết (web 301 về slug đúng).
 * Route cũ {@code /jobs/{slug}} (không có id) và {@code /viec-lam/...}, {@code /tuyen-dung/...} vẫn chạy và được web 308 sang dạng này.
 */
public final class TalentUrls {

    private TalentUrls() {}

    public static String jobPath(String slug, Integer id) {
        return "/jobs/" + slug + "-" + id;
    }

    public static String jobUrl(String baseUrl, JobPost job) {
        return trim(baseUrl) + jobPath(job.getSlug(), job.getId());
    }

    public static String centerPath(String slug, Integer id) {
        return "/centers/" + slug + "-" + id;
    }

    /** Slug hiển thị của trung tâm: slug tenant nếu có, không thì sinh từ tên (trung tâm cũ chưa có slug vẫn có URL ổn định). */
    public static String centerSlug(Partner center) {
        if (center == null) return null;
        if (center.getSlug() != null && !center.getSlug().isBlank()) return center.getSlug();
        String generated = SlugGenerator.toSlug(center.getName());
        return generated.isEmpty() ? "trung-tam" : generated;
    }

    private static String trim(String base) {
        return base != null && base.endsWith("/") ? base.substring(0, base.length() - 1) : base;
    }
}
