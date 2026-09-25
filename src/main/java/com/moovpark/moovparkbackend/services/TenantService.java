package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.TenantResponses.*;

import java.util.List;
import java.util.Map;

public interface TenantService {

    /** Public API: resolve slug → tenant info (CENTER có subPartners, PARTNER thì không).
     *  @param lang target lang code (vi/en/zh/th/id/ms). Null → default vi. */
    PublicTenantResponse getTenantBySlug(String slug, String lang);

    /**
     * Public API: website của slug đang hiển thị hay tạm ngưng.
     * ACTIVE = các endpoint dữ liệu public trả nội dung bình thường.
     * SUSPENDED = tenant tồn tại nhưng website không còn được phép hiển thị
     * (add-on Website hết hạn, gói chính hết hạn/về Trial).
     *
     * @throws com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException slug không
     *         tồn tại hoặc không phải tenant root.
     */
    PublicTenantAvailability getPublicAvailability(String slug);

    /** Public API: lấy programs + courses cho visitor xem landing page (localized). */
    List<PublicProgramResponse> getPublicCourses(String slug, String lang);

    /** Public API: lấy danh sách teachers active cho visitor xem landing page. */
    List<PublicTeacherResponse> getPublicTeachers(String slug, String lang);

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

    /** Guard ownership for tenant data that is not tied to public-page eligibility. */
    void assertCanManageTenant(Integer partnerId);

    /**
     * Guard: CHỈ COMPLEX được quản lý trang public tenant — subdomain + nội dung
     * (FAQ, testimonial, gallery). Center (mọi gói Trial/Pro/Plus) bị chặn.
     *
     * WHY tập trung 1 method?
     * -> Rule "ai có trang public" thuộc về TenantService. Các content service
     *    (Faq/Testimonial/Gallery) gọi chung guard này → 1 nguồn chân lý, đổi
     *    rule chỉ sửa 1 chỗ.
     *
     * @throws com.moovpark.moovparkbackend.exceptions.BusinessException nếu không phải COMPLEX.
     */
    void assertCanManageTenantPage(Integer partnerId);

    /**
     * Đảm bảo Partner có slug (idempotent).
     * WHY: Auto-provision khi upgrade gói — user không phải tự tạo slug.
     *      Nếu đã có slug, return nguyên, không đổi.
     *
     * @deprecated User flow giờ pick slug qua {@link #assignSlug(Integer, String)}.
     *             Method này giữ lại để rollback an toàn nếu cần fallback auto-gen.
     */
    @Deprecated
    String ensureSlug(Integer partnerId);

    /**
     * Gán slug do user chọn cho Partner. KHÓA VĨNH VIỄN sau khi gán thành công.
     *
     * Validation pipeline:
     *   1. Type: phải là CENTER hoặc COMPLEX.
     *   2. Plan: paid only (trial bị reject).
     *   3. Lock: nếu slug đã tồn tại → throw (không cho đổi).
     *   4. Format/length/reserved: qua {@code SlugValidator}.
     *   5. Unique: reject (không auto-suffix như ensureSlug).
     *
     * @param requestedSlug slug user nhập, đã được FE normalize (lowercase, trim).
     *                      BE vẫn re-normalize + validate phòng client bypass.
     * @return slug đã lưu (giống requestedSlug sau normalize).
     * @throws com.moovpark.moovparkbackend.exceptions.BusinessException nếu vi phạm rule.
     */
    String assignSlug(Integer partnerId, String requestedSlug);

    /**
     * Live availability check cho UI khi user gõ. KHÔNG mutate database.
     *
     * @param requestedSlug slug đang được kiểm tra (raw input từ client).
     * @return SlugCheckResponse với {@code available}, {@code reason}, optional {@code suggestion}.
     */
    SlugCheckResponse checkSlugAvailability(String requestedSlug);

    /**
     * Suggest slug khởi tạo cho Partner (từ tên + uniqueness check).
     * UI gọi 1 lần khi mở modal "Choose subdomain" để pre-fill input.
     */
    String suggestSlug(Integer partnerId);

    // ==========================================
    // DRAFT (B1) — sửa không đụng trang thật, xem trước rồi mới xuất bản
    // ==========================================

    /**
     * Ghi đè draft (layoutConfig/landingCopy) — PATCH semantics, null = không đụng
     * field đó. KHÔNG apply lên trang thật, KHÔNG trigger dịch/revalidate cache.
     *
     * @return TenantAdminInfo mới nhất (kèm draft) để editor rehydrate.
     */
    TenantAdminInfo saveDraft(
            Integer partnerId,
            java.util.List<com.moovpark.moovparkbackend.models.LayoutSection> layoutConfig,
            Map<String, String> landingCopy,
            java.util.List<com.moovpark.moovparkbackend.models.NavItem> navConfig,
            Map<String, com.moovpark.moovparkbackend.models.ContentBlock> contentBlocks,
            /** Page configs (Lát 04) — Map&lt;pageKey, danh sách LayoutSection&gt;. Null = không đụng field draft này. */
            Map<String, java.util.List<com.moovpark.moovparkbackend.models.LayoutSection>> pageConfigs,
            com.moovpark.moovparkbackend.models.TenantTemplateDraft template
    );

    /**
     * Ghi LIVE nội dung 3 trang pháp lý (/privacy /refund /terms) — KHÔNG qua draft.
     * Màn soạn nằm ở tenant-content (không có DraftStatusBar), xem javadoc bản cài đặt.
     */
    TenantAdminInfo updateLegalPages(
            Integer partnerId,
            Map<String, com.moovpark.moovparkbackend.models.LegalDoc> legalPages
    );

    /** Bản RAW theo source lang của tenant (chưa localize) — cho form admin. */
    Map<String, com.moovpark.moovparkbackend.models.LegalDoc> getLegalPages(Integer partnerId);

    /**
     * Copy draft → live (chỉ field nào ĐANG có draft), null draft sau khi xong.
     * Trigger revalidate cache + dịch lại các landingCopy key thật sự thay đổi
     * (giống hệt semantics update trực tiếp qua UpdateProfileRequest).
     * No-op an toàn nếu không có draft nào đang chờ.
     */
    TenantAdminInfo publishDraft(Integer partnerId);

    /** Xoá draft, KHÔNG đụng live. No-op an toàn nếu không có draft. */
    TenantAdminInfo discardDraft(Integer partnerId);

    /**
     * Preview landing với draft chưa xuất bản — CHỈ tenant xem draft của chính
     * mình (403 nếu requesterPartnerId không khớp tenant của slug). KHÔNG dùng
     * Spring @Cacheable (khác getPublicLanding) — draft đổi liên tục, cache sẽ
     * stale ngay và có nguy cơ rò draft sang cache dùng chung với live.
     */
    PublicLandingResponse getPublicLandingPreview(
            Integer requesterPartnerId, String slug, String lang);

    /**
     * Đếm nội dung hiện có theo section (teachers/programs/testimonials/gallery/
     * safety/faq/events/stats/blog/tickets) — editor dùng để cảnh báo "section
     * đang BẬT nhưng chưa có nội dung, khách sẽ thấy khoảng trống" (xem §9.6).
     * Key = SectionKey (FE), value = số bản ghi ĐANG hiển thị công khai (cùng
     * filter với buildPublicTenant — không phải tổng số bản ghi kể cả ẩn).
     */
    Map<String, Integer> getContentCounts(Integer partnerId);
}
