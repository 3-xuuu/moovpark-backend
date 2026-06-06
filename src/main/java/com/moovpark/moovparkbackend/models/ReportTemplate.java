package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.util.ArrayList;
import java.util.List;

/**
 * ReportTemplate — Template báo cáo theo mẫu (V20260602: structured + branding).
 *
 * <p>Tiến hoá từ template phẳng (title/description) thành <b>document blueprint</b>
 * giống PDF term report: metadata (program/level/term + intro), nhóm tiêu chí
 * (sections → criteria), và branding tuỳ biến theo trung tâm (logo/khổ giấy/màu).</p>
 *
 * <p>Backward-compat: {@code title}/{@code description}/{@code courseId} giữ
 * nguyên — row cũ vẫn hợp lệ. Cột mới nullable/default.</p>
 */
@Entity
@Table(name = "report_templates")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class ReportTemplate extends BaseEntity {

    /**
     * Root tenant (Complex/Center) so huu template (V20260516).
     *
     * <p>WHY chuyen tu partner (zone) -> root: template chuan hoa cho ca Complex
     * de teacher cross-zone dung 1 bo nhat quan. Truoc day zone admin tao
     * template -> teacher mobile khong thay (filter sai partnerId).</p>
     */
    @Column(name = "root_tenant_id", nullable = false)
    private Integer rootTenantId;

    /**
     * Branch delegation (Phase 4): chi nhánh con sở hữu mẫu này.
     * NULL = mẫu cấp trung tâm (dùng chung/fallback). Non-null = mẫu riêng của zone.
     * rootTenantId luôn = root nên issuance (scope theo root) thấy cả branch lẫn root.
     */
    @Column(name = "branch_id")
    private Integer branchId;

    @Column(name = "course_id")
    private Integer courseId;

    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    // --- Structured metadata (V20260602) ---

    @Column(name = "program_id")
    private Integer programId;

    private String level;   // "K2", "N1" (nullable: template dùng chung level)

    private String term;    // "TERM 2" — kỳ học

    @Column(name = "intro_text", columnDefinition = "TEXT")
    private String introText;

    @Column(name = "level_intro_text", columnDefinition = "TEXT")
    private String levelIntroText;

    @Column(name = "trainer_notes_label")
    @Builder.Default
    private String trainerNotesLabel = "TRAINERS NOTES";

    // DRAFT | PUBLISHED — validate ở service.
    @Column(nullable = false, length = 20)
    @Builder.Default
    private String status = "DRAFT";

    // --- Branding (white-label per center) ---

    @Column(name = "logo_url", length = 500)
    private String logoUrl;

    @Column(nullable = false, length = 20)
    @Builder.Default
    private String orientation = "PORTRAIT";   // PORTRAIT | LANDSCAPE

    @Column(name = "page_size", nullable = false, length = 20)
    @Builder.Default
    private String pageSize = "A4";            // A4 | LETTER

    @Column(name = "primary_color", length = 20)
    @Builder.Default
    private String primaryColor = "#1d4ed8";

    @Column(name = "header_text")
    private String headerText;

    @Column(name = "footer_text")
    private String footerText;

    // Footer brand logo (vd: Kids Moov) — tách khỏi logoUrl (header logo) vì mẫu
    // thật đặt logo thương hiệu ở footer, còn header là banner tên chương trình.
    @Column(name = "footer_logo_url", length = 500)
    private String footerLogoUrl;

    // Social block ở footer (V20260603).
    @Column(name = "website_url")
    private String websiteUrl;

    @Column(name = "facebook_url")
    private String facebookUrl;

    @Column(name = "instagram_url")
    private String instagramUrl;

    // Ảnh minh hoạ/trang trí (mascot) — float góc phải đầu trang (V20260603_02).
    @Column(name = "illustration1_url", length = 500)
    private String illustration1Url;

    @Column(name = "illustration2_url", length = 500)
    private String illustration2Url;

    // --- Sections (aggregate children) ---

    /**
     * Nhóm tiêu chí. Cascade ALL + orphanRemoval: ReportTemplate là aggregate
     * root — lưu/xoá cả cây trong 1 transaction. @OrderBy giữ thứ tự builder.
     */
    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @JoinColumn(name = "template_id", nullable = false)
    @OrderBy("sortOrder ASC, id ASC")
    @Builder.Default
    private List<ReportTemplateSection> sections = new ArrayList<>();

    // --- Relationships ---

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "root_tenant_id", insertable = false, updatable = false)
    private Partner rootTenant;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "course_id", insertable = false, updatable = false)
    private Course course;
}
