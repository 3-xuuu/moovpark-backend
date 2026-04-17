package com.moovpark.moovparkbackend.dto.response;

import java.util.List;
import java.util.Map;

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
            // Branding
            String slogan,
            String primaryColor,
            String facebookUrl,
            String instagramUrl,
            String youtubeUrl,
            String fontFamily,
            String borderRadius,
            /** Chỉ populate khi type = CENTER (chuỗi trung tâm). */
            List<SubPartnerBrief> subPartners,
            /** Chỉ populate khi type = COMPLEX (tổ hợp giải trí). */
            List<ComplexZone> zones
    ) {}

    /**
     * Sub-partner brief info hiển thị trên Center directory.
     *
     * WHY có courseCount + teacherCount?
     * -> Trang nhượng quyền CENTER cần hiển thị quy mô từng trung tâm con
     *    để visitor đánh giá trung tâm nào phù hợp. Không cần load toàn bộ
     *    course/teacher detail — chỉ count là đủ cho card overview.
     */
    public record SubPartnerBrief(
            Integer id,
            String slug,
            String name,
            String introduction,
            String avatarUrl,
            String coverUrl,
            String address,
            String phone,
            int courseCount,
            int teacherCount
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
            // Branding
            String slogan,
            String primaryColor,
            String facebookUrl,
            String instagramUrl,
            String youtubeUrl,
            String fontFamily,
            String borderRadius,
            int subPartnerCount,
            boolean tenantActive,   // slug != null && status = ACTIVATE
            boolean isTrial,         // true nếu partner đang dùng gói Trial
            List<ComplexZone> zones
    ) {}

    // ==========================================
    // PUBLIC CATALOG — courses + teachers cho visitor
    // ==========================================

    /**
     * Program với danh sách courses lồng bên trong.
     *
     * WHY gộp programs + courses vào 1 response thay vì 2 endpoint?
     * -> Frontend hiện tại render Courses section theo cấu trúc Program > Courses.
     *    1 request = đủ data, tránh waterfall calls.
     */
    public record PublicProgramResponse(
            Integer id,
            String name,
            String description,
            List<PublicCourseResponse> courses
    ) {}

    /**
     * Course info cho visitor — chỉ expose marketing-safe fields.
     *
     * WHY merge Course + CourseData?
     * -> Course chứa title/totalLessons, CourseData chứa imageUrl/introduction/extraFields.
     *    Visitor cần cả 2. Tách endpoint sẽ bắt frontend gọi 2 API rồi merge → phức tạp.
     */
    public record PublicCourseResponse(
            Integer id,
            String title,
            String level,
            Integer totalLessons,
            String imageUrl,
            String introduction,
            Map<String, List<String>> extraFields
    ) {}

    /**
     * Teacher info cho visitor — chỉ expose thông tin công khai.
     *
     * WHY không trả email/phone?
     * -> Bảo mật PII: visitor không cần liên hệ trực tiếp teacher.
     *    Nếu cần contact → qua form liên hệ trung tâm.
     */
    public record PublicTeacherResponse(
            Integer id,
            String fullName,
            String avatar,
            String degree,
            String areaOfExpertise,
            String yearsOfExperience
    ) {}
}
