package com.moovpark.moovparkbackend.dto.response;

import java.util.List;
import java.util.Map;

/**
 * Response DTOs cho Public Tenant API (subdomain landing pages).
 *
 * WHY tách riêng khỏi PartnerResponses?
 * -> Public endpoint không được leak trạng thái nội bộ (status, trial, planName...).
 *    Chỉ expose các field phục vụ marketing/hiển thị cho visitor.
 *
 * WHY bỏ ComplexZone/SignaturePrograms/Events?
 * -> Zone giờ là Partner(type=PARTNER, parent=COMPLEX) — tận dụng toàn bộ module
 *    Program/Course/Class/Schedule có sẵn. Directory (CENTER hay COMPLEX) dùng
 *    chung một field {@code subPartners}.
 */
public class TenantResponses {

    /**
     * Response cho /api/public/tenants/{slug}.
     *
     * WHY unify {@code subPartners} cho cả CENTER và COMPLEX?
     * -> Cả 2 đều là "tenant root" có con trực thuộc:
     *    - CENTER: subPartners = chuỗi trung tâm nhượng quyền
     *    - COMPLEX: subPartners = các Zone
     *    Dùng 1 schema giúp FE render chung layout directory, khác nhau chỉ ở label.
     */
    public record PublicTenantResponse(
            Integer id,
            String slug,
            String type,          // "CENTER" | "COMPLEX"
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
            String headerColor,
            String footerColor,
            String sectionColor,
            /** CENTER: danh sách partner con. COMPLEX: danh sách zone. */
            List<SubPartnerBrief> subPartners,
            /** Chỉ populate khi type = COMPLEX: "STANDARD" | "FLAGSHIP" | "RESORT". */
            String complexModel,
            List<PublicEventBrief> events,
            List<SignatureProgramBrief> signaturePrograms,
            List<TicketBrief> tickets
    ) {}

    /**
     * Ticket brief for landing page display.
     */
    public record TicketBrief(
            Integer id,
            String name,
            int passType,
            double price,
            String currency,
            List<String> features,
            boolean isFeatured
    ) {}

    /**
     * Sub-partner brief — dùng chung cho sub-partner của CENTER và zone của COMPLEX.
     *
     * WHY có courseCount + teacherCount?
     * -> Directory card cần hiển thị quy mô. Không cần load detail — count là đủ.
     */
    public record SubPartnerBrief(
            Integer id,
            String slug,           // Null nếu không có subdomain riêng (mặc định với Zone)
            String name,
            String introduction,
            String avatarUrl,
            String coverUrl,
            String address,
            String phone,
            int courseCount,
            int teacherCount,
            List<SignatureProgramBrief> programs
    ) {}

    /**
     * Brief version của AcademicProgram cho landing pages.
     */
    public record SignatureProgramBrief(
            Integer id,
            String name,
            String shortDesc,
            String icon,
            String image,
            String themeColor,
            Integer displayOrder,
            List<String> gallery
    ) {}

    /**
     * Response cho admin khi xem subdomain info của mình.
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
            String headerColor,
            String footerColor,
            String sectionColor,
            int subPartnerCount,
            boolean tenantActive,   // slug != null && status = ACTIVATE
            boolean isTrial,
            String complexModel
    ) {}

    // ==========================================
    // PUBLIC CATALOG — courses + teachers cho visitor
    // ==========================================

    public record PublicProgramResponse(
            Integer id,
            String name,
            String description,
            String imageUrl,
            List<PublicCourseResponse> courses
    ) {}

    public record PublicCourseResponse(
            Integer id,
            String title,
            String level,
            Integer totalLessons,
            String imageUrl,
            List<String> gallery,
            String introduction,
            Map<String, List<String>> extraFields
    ) {}

    public record PublicTeacherResponse(
            Integer id,
            String fullName,
            String avatar,
            String degree,
            String areaOfExpertise,
            String yearsOfExperience
    ) {}

    public record PublicEventBrief(
            Integer id,
            String title,
            String description,
            String coverImage,
            String tag,
            String startDate,
            String endDate,
            String location,
            String ctaText,
            String ctaPhone
    ) {}
}
