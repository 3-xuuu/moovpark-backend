package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.TenantResponses.*;

import java.util.List;

public interface TenantService {

    /** Public API: resolve slug → tenant info (CENTER có subPartners, PARTNER thì không).
     *  @param lang target lang code (vi/en/zh/th/id/ms). Null → default vi. */
    PublicTenantResponse getTenantBySlug(String slug, String lang);

    /** Public API: lấy programs + courses cho visitor xem landing page (localized). */
    List<PublicProgramResponse> getPublicCourses(String slug, String lang);

    /** Public API: lấy danh sách teachers active cho visitor xem landing page. */
    List<PublicTeacherResponse> getPublicTeachers(String slug);

    /**
     * Public API: aggregated landing payload — tenant + programs + teachers trong 1 call.
     * WHY: Giảm 3 RTT FE↔BE xuống 1, đồng thời gom 3 query DB vào cùng 1 transaction
     * read-only → tận dụng Hibernate first-level cache + giảm connection acquisition cost.
     *
     * @param lang target lang. Translatable field cua tenant (introduction, slogan...) se duoc
     *             pick theo lang nay tu i18n cache; fallback ve raw source khi chua co dich.
     */
    PublicLandingResponse getPublicLanding(String slug, String lang);

    /** Admin API: lấy thông tin subdomain của Partner hiện tại. */
    TenantAdminInfo getAdminInfo(Integer partnerId);

    /**
     * Đảm bảo Partner có slug (idempotent).
     * WHY: Auto-provision khi upgrade gói — user không phải tự tạo slug.
     *      Nếu đã có slug, return nguyên, không đổi.
     */
    String ensureSlug(Integer partnerId);
}
