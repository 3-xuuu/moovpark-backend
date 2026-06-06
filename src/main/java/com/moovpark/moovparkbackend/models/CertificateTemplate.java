package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

/**
 * CertificateTemplate — Mẫu chứng chỉ tuỳ biến (white-label) của 1 trung tâm.
 *
 * <p>WHY: trước đây chứng chỉ chỉ là ảnh upload tay ({@link CertificateStudent#image}).
 * SaaS cần mỗi trung tâm tự thiết kế (màu, logo, chữ ký, con dấu, văn bản) rồi
 * cấp cho học sinh → hệ thống render PDF tự động với tên HS/lớp/khoá/ngày.</p>
 *
 * <p>Kiến trúc bám theo {@link ReportTemplate}: branding nhúng trên template,
 * scope theo {@code rootTenantId} (Complex/Center) để dùng chung toàn pool,
 * render bằng OpenHTMLtoPDF. Không có sections/criteria — chứng chỉ là layout
 * tĩnh, dữ liệu động chỉ vài field (tên/lớp/khoá/ngày) điền lúc cấp.</p>
 */
@Entity
@Table(name = "certificate_templates")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class CertificateTemplate extends BaseEntity {

    @Column(name = "root_tenant_id", nullable = false)
    private Integer rootTenantId;

    /**
     * Branch delegation (Phase 4): chi nhánh con sở hữu mẫu này.
     * NULL = mẫu cấp trung tâm (dùng chung/fallback). Non-null = mẫu riêng của zone.
     * rootTenantId luôn = root nên issuance (scope theo root) thấy cả branch lẫn root.
     */
    @Column(name = "branch_id")
    private Integer branchId;

    @Column(nullable = false)
    private String name;

    // DRAFT | PUBLISHED — chỉ PUBLISHED mới được chọn lúc cấp.
    @Column(nullable = false, length = 20)
    @Builder.Default
    private String status = "DRAFT";

    // --- Layout ---
    @Column(nullable = false, length = 20)
    @Builder.Default
    private String orientation = "LANDSCAPE";   // LANDSCAPE | PORTRAIT

    @Column(name = "page_size", nullable = false, length = 20)
    @Builder.Default
    private String pageSize = "A4";             // A4 | LETTER

    // --- Theme ---
    @Column(name = "primary_color", length = 20)
    @Builder.Default
    private String primaryColor = "#1d3a8a";

    @Column(name = "accent_color", length = 20)
    @Builder.Default
    private String accentColor = "#c9a227";

    // CLASSIC (khung viền đôi) | MODERN (góc nhấn) | PLAIN (không viền)
    @Column(name = "border_style", nullable = false, length = 20)
    @Builder.Default
    private String borderStyle = "CLASSIC";

    @Column(name = "background_image_url", length = 500)
    private String backgroundImageUrl;

    @Column(name = "logo_url", length = 500)
    private String logoUrl;

    @Column(name = "seal_image_url", length = 500)
    private String sealImageUrl;

    // --- Nội dung (hỗ trợ placeholder {studentName} {className} {courseName} {date} {center}) ---
    @Column(name = "heading_text")
    @Builder.Default
    private String headingText = "CERTIFICATE OF ACHIEVEMENT";

    @Column(name = "subheading_text")
    @Builder.Default
    private String subheadingText = "This certificate is proudly presented to";

    @Column(name = "body_text", columnDefinition = "TEXT")
    private String bodyText;

    @Column(name = "footer_text", length = 500)
    private String footerText;

    // --- Chữ ký (tối đa 2) ---
    @Column(name = "signature1_name", length = 150)
    private String signature1Name;

    @Column(name = "signature1_title", length = 150)
    private String signature1Title;

    @Column(name = "signature1_image_url", length = 500)
    private String signature1ImageUrl;

    @Column(name = "signature2_name", length = 150)
    private String signature2Name;

    @Column(name = "signature2_title", length = 150)
    private String signature2Title;

    @Column(name = "signature2_image_url", length = 500)
    private String signature2ImageUrl;
}
