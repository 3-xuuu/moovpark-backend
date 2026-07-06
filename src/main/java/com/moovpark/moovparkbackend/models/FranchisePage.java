package com.moovpark.moovparkbackend.models;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.List;
import java.util.Map;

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

    /**
     * File tài liệu "Franchise Guide" (PDF) cho khách tải sau khi điền form.
     * WHY: gate tải xuống — URL này KHÔNG lộ trong response public getPublicPage,
     *      chỉ trả về ở response POST đăng ký lead (sau khi bắt được thông tin).
     */
    @Column(name = "guide_file_url", length = 500)
    private String guideFileUrl;

    /**
     * Cờ chỉ dùng cho public response (không persist): trang có tài liệu để tải
     * hay không. Cho FE hiện nút "Tải cẩm nang" mà không lộ URL thật.
     */
    @Transient
    private Boolean hasGuide;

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

    // ── Sections động (mirror thelittlegymfranchise.com) ────────────────────────

    /** Hàng chỉ số (value + label). Thứ tự = thứ tự render. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "stats", columnDefinition = "TEXT")
    private List<FranchiseSectionItem> stats;

    /** Grid "Why choose" (icon + title + description). */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "features", columnDefinition = "TEXT")
    private List<FranchiseSectionItem> features;

    /** Timeline các bước tham gia (value = số thứ tự "01", title, description). */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "steps", columnDefinition = "TEXT")
    private List<FranchiseSectionItem> steps;

    /** Cảm nhận chủ nhượng quyền (value = tên [ko dịch], label = vai trò/nơi, description = quote). */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "testimonials", columnDefinition = "TEXT")
    private List<FranchiseSectionItem> testimonials;

    /** URL video YouTube/embed (KHÔNG dịch). */
    @Column(name = "video_url", length = 500)
    private String videoUrl;

    /** Tiêu đề khối video. */
    @Column(name = "video_heading", columnDefinition = "VARCHAR(255)")
    private String videoHeading;

    /** Mô tả cạnh video. */
    @Column(name = "video_body", columnDefinition = "TEXT")
    private String videoBody;

    /**
     * i18n cache cho stats/features/video — Map&lt;compositeKey, Map&lt;lang, text&gt;&gt;.
     * compositeKey = {@code <itemId>.<field>} (stats/features) hoặc {@code video.heading}/
     * {@code video.body}. Fill bởi TranslationListener case "franchise_section".
     */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "sections_i18n", columnDefinition = "TEXT")
    private Map<String, Map<String, String>> sectionsI18n;
}
