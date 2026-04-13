package com.moovpark.moovparkbackend.dto.response;

import java.util.List;

/**
 * Response DTOs cho Public Tenant API (subdomain landing pages).
 *
 * WHY tách riêng khỏi PartnerResponses?
 * -> Public endpoint không được leak trạng thái nội bộ (status, trial, planName...).
 *    Chỉ expose các field phục vụ marketing/hiển thị cho visitor.
 */
public class TenantResponses {

    /**
     * Response cho /api/public/tenants/{slug}.
     *
     * WHY có field 'type' + 'subPartners'?
     * -> Frontend phải render layout khác nhau:
     *    - CENTER: directory layout, list subPartners (chuỗi trung tâm)
     *    - PARTNER: landing page đơn lẻ (subPartners = null/empty)
     */
    public record PublicTenantResponse(
            Integer id,
            String slug,
            String type,          // "CENTER" | "PARTNER" | "MOOVPASS"
            String name,
            String introduction,
            String avatarUrl,
            String coverUrl,
            String email,
            String phone,
            String address,
            /** Chỉ populate khi type = CENTER (chuỗi trung tâm). */
            List<SubPartnerBrief> subPartners
    ) {}

    /** Sub-partner brief info hiển thị trên Center directory. */
    public record SubPartnerBrief(
            Integer id,
            String slug,
            String name,
            String introduction,
            String avatarUrl,
            String coverUrl,
            String address,
            String phone
    ) {}

    /**
     * Response cho admin khi xem subdomain info của mình.
     * Khác PublicTenantResponse ở chỗ có thêm subdomainUrl đầy đủ + số sub-partners.
     */
    public record TenantAdminInfo(
            Integer id,
            String slug,
            String subdomainUrl,    // Ví dụ: https://kidsmoov.moovpark.com
            String type,
            String name,
            String introduction,
            String avatarUrl,
            String coverUrl,
            int subPartnerCount,
            boolean tenantActive    // slug != null && status = ACTIVATE
    ) {}
}
