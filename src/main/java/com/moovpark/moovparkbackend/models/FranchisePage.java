package com.moovpark.moovparkbackend.models;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

/**
 * FranchisePage — trang "Cơ hội nhượng quyền" của 1 COMPLEX (singleton: 1 partner = 1 trang).
 *
 * WHY singleton (unique partner_id) thay vì list như blog?
 *   → Đây là 1 trang giới thiệu cố định (hero + nội dung dài markdown), không phải
 *     danh sách bài. Route công khai /co-hoi-nhuong-quyen duy nhất.
 *
 * Auto-dịch heroTitle/heroSubtitle/content qua TranslationListener (case "franchise_page").
 */
@Entity
@Table(name = "franchise_pages")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class FranchisePage extends BaseEntity {

    @Column(name = "partner_id", nullable = false, unique = true)
    private Integer partnerId;

    @JsonProperty("isEnabled")
    @Column(name = "is_enabled")
    @Builder.Default
    private Boolean isEnabled = false;

    @Column(name = "hero_title", columnDefinition = "VARCHAR(255)")
    private String heroTitle;

    @Column(name = "hero_title_i18n", columnDefinition = "TEXT")
    @jakarta.persistence.Convert(converter = com.moovpark.moovparkbackend.utils.JsonMapConverter.class)
    private java.util.Map<String, String> heroTitleI18n;

    @Column(name = "hero_subtitle", columnDefinition = "TEXT")
    private String heroSubtitle;

    @Column(name = "hero_subtitle_i18n", columnDefinition = "TEXT")
    @jakarta.persistence.Convert(converter = com.moovpark.moovparkbackend.utils.JsonMapConverter.class)
    private java.util.Map<String, String> heroSubtitleI18n;

    @Column(name = "cover_image_url")
    private String coverImageUrl;

    /** Nội dung chính (markdown/HTML — heading, đoạn, ảnh inline). */
    @Column(columnDefinition = "TEXT")
    private String content;

    @Column(name = "content_i18n", columnDefinition = "TEXT")
    @jakarta.persistence.Convert(converter = com.moovpark.moovparkbackend.utils.JsonMapConverter.class)
    private java.util.Map<String, String> contentI18n;

    /** Tiêu đề khối form đăng ký ở cuối trang. */
    @Column(name = "cta_heading", columnDefinition = "VARCHAR(255)")
    private String ctaHeading;

    @Column(name = "cta_heading_i18n", columnDefinition = "TEXT")
    @jakarta.persistence.Convert(converter = com.moovpark.moovparkbackend.utils.JsonMapConverter.class)
    private java.util.Map<String, String> ctaHeadingI18n;
}
