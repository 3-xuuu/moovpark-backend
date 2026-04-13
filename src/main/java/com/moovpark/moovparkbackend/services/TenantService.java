package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.TenantResponses.*;

public interface TenantService {

    /** Public API: resolve slug → tenant info (CENTER có subPartners, PARTNER thì không). */
    PublicTenantResponse getTenantBySlug(String slug);

    /** Admin API: lấy thông tin subdomain của Partner hiện tại. */
    TenantAdminInfo getAdminInfo(Integer partnerId);

    /**
     * Đảm bảo Partner có slug (idempotent).
     * WHY: Auto-provision khi upgrade gói — user không phải tự tạo slug.
     *      Nếu đã có slug, return nguyên, không đổi.
     */
    String ensureSlug(Integer partnerId);
}
