package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.TenantResponses.*;

import java.util.List;

public interface TenantService {

    /** Public API: resolve slug → tenant info (CENTER có subPartners, PARTNER thì không). */
    PublicTenantResponse getTenantBySlug(String slug);

    /** Public API: lấy programs + courses cho visitor xem landing page. */
    List<PublicProgramResponse> getPublicCourses(String slug);

    /** Public API: lấy danh sách teachers active cho visitor xem landing page. */
    List<PublicTeacherResponse> getPublicTeachers(String slug);

    /**
     * Public API: aggregated landing payload — tenant + programs + teachers trong 1 call.
     * WHY: Giảm 3 RTT FE↔BE xuống 1, đồng thời gom 3 query DB vào cùng 1 transaction
     * read-only → tận dụng Hibernate first-level cache + giảm connection acquisition cost.
     */
    PublicLandingResponse getPublicLanding(String slug);

    /** Admin API: lấy thông tin subdomain của Partner hiện tại. */
    TenantAdminInfo getAdminInfo(Integer partnerId);

    /**
     * Đảm bảo Partner có slug (idempotent).
     * WHY: Auto-provision khi upgrade gói — user không phải tự tạo slug.
     *      Nếu đã có slug, return nguyên, không đổi.
     */
    String ensureSlug(Integer partnerId);
}
