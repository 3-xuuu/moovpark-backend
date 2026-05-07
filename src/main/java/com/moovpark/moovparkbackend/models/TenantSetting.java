package com.moovpark.moovparkbackend.models;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;

/**
 * TenantSetting — bảng chứa toàn bộ thông số branding/theme mà Partner (CENTER/COMPLEX)
 * được phép tuỳ biến cho landing page của mình.
 *
 * WHY tách sang entity riêng thay vì nhét vào Partner?
 *   → Partner là "core business entity" (identity, plan, status, owner). Branding
 *     là concern marketing, thay đổi thường xuyên → isolate để tránh "God Entity".
 *   → 1 Partner ↔ 1 TenantSetting (OneToOne) qua partner_id.
 *
 * WHY mọi field đều nullable + default rỗng?
 *   → Partner mới đăng ký chưa set gì → template FE sẽ fallback về default colours.
 *     Tránh NOT NULL constraint khiến flow tạo Partner phải bơm dummy values.
 */
@Entity
@Table(name = "tenant_settings")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TenantSetting extends BaseEntity {

    @Column(name = "partner_id", nullable = false)
    private Integer partnerId;

    // ==========================================
    // BRAND IDENTITY
    // ==========================================

    @Column(columnDefinition = "NVARCHAR(255)")
    private String slogan;

    /**
     * I18n cache cho slogan — JSON {"en":"...","zh":"...",...}. Source = field {@code slogan}.
     * WHY: xem Partner.introductionI18n — cung pattern.
     */
    @Column(name = "slogan_i18n", columnDefinition = "NVARCHAR(MAX)")
    @jakarta.persistence.Convert(converter = com.moovpark.moovparkbackend.utils.JsonMapConverter.class)
    private java.util.Map<String, String> sloganI18n;

    // ==========================================
    // COLOR PALETTE (3 màu chủ đạo cho toàn theme)
    // ==========================================

    /** Màu thương hiệu chính — dùng cho link, nút primary, icon accent. */
    @Column(name = "primary_color", length = 20)
    private String primaryColor;

    /** Màu phụ — thường dùng cho subtle accent, icons nhỏ, badge. */
    @Column(name = "secondary_color", length = 20)
    private String secondaryColor;

    /** Màu nhấn (CTA accent) — thường là màu ấm cho nút quan trọng nhất. */
    @Column(name = "accent_color", length = 20)
    private String accentColor;

    // ==========================================
    // HEADER
    // ==========================================

    @Column(name = "header_color", length = 20)
    private String headerColor;

    @Column(name = "header_text_color", length = 20)
    private String headerTextColor;

    /**
     * Header overlay behavior trên hero.
     * true: transparent header (overlay hero).
     * false: solid header.
     */
    @Column(name = "header_transparent_on_hero")
    private Boolean headerTransparentOnHero;

    // ==========================================
    // FOOTER
    // ==========================================

    @Column(name = "footer_color", length = 20)
    private String footerColor;

    @Column(name = "footer_text_color", length = 20)
    private String footerTextColor;

    // ==========================================
    // BODY / SECTIONS (default text appearance)
    // ==========================================

    @Column(name = "section_color", length = 20)
    private String sectionColor;

    @Column(name = "body_text_color", length = 20)
    private String bodyTextColor;

    @Column(name = "heading_color", length = 20)
    private String headingColor;

    @Column(name = "link_color", length = 20)
    private String linkColor;

    @Column(name = "muted_text_color", length = 20)
    private String mutedTextColor;

    // ==========================================
    // BUTTONS
    // ==========================================

    /** Nút Primary (ví dụ: "View All", "Learn More"). */
    @Column(name = "button_color", length = 20)
    private String buttonColor;

    @Column(name = "button_text_color", length = 20)
    private String buttonTextColor;

    /** Nút CTA chính (ví dụ: "Book Now", "Buy Ticket"). */
    @Column(name = "cta_button_color", length = 20)
    private String ctaButtonColor;

    @Column(name = "cta_button_text_color", length = 20)
    private String ctaButtonTextColor;

    // ==========================================
    // TYPOGRAPHY & SHAPE
    // ==========================================

    /** Font chữ body (utility-class tên: font-sans / font-serif / font-mono / font-display). */
    @Column(name = "font_family", length = 100)
    private String fontFamily;

    /** Font chữ heading — cho phép phân tách heading vs body typography. */
    @Column(name = "heading_font_family", length = 100)
    private String headingFontFamily;

    /** Scale font-size tổng thể: "sm" | "md" | "lg". */
    @Column(name = "font_scale", length = 10)
    private String fontScale;

    /** Tailwind border-radius utility: rounded-none / rounded-md / rounded-xl / rounded-3xl. */
    @Column(name = "border_radius", length = 50)
    private String borderRadius;

    /** Kích thước logo ở header: "sm" | "md" | "lg". */
    @Column(name = "logo_size", length = 10)
    private String logoSize;

    // ==========================================
    // HERO OVERLAY (dành riêng cho section Hero có cover ảnh/video)
    // ==========================================

    @Column(name = "hero_overlay_color", length = 20)
    private String heroOverlayColor;

    /** 0-100 — phần trăm độ mờ overlay đè lên cover. */
    @Column(name = "hero_overlay_opacity")
    private Integer heroOverlayOpacity;

    // ==========================================
    // SOCIAL
    // ==========================================

    @Column(name = "facebook_url", length = 255)
    private String facebookUrl;

    @Column(name = "instagram_url", length = 255)
    private String instagramUrl;

    @Column(name = "youtube_url", length = 255)
    private String youtubeUrl;

    @Column(name = "tiktok_url", length = 255)
    private String tiktokUrl;

    @Column(name = "zalo_url", length = 255)
    private String zaloUrl;

    @Column(name = "linkedin_url", length = 255)
    private String linkedinUrl;

    // ==========================================
    // ADVANCED (escape hatch cho power user)
    // ==========================================

    /** Custom CSS block — được inject vào {@code <style>} ở landing page. */
    @Lob
    @Column(name = "custom_css", columnDefinition = "NVARCHAR(MAX)")
    private String customCss;

    @JsonIgnore
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "partner_id", insertable = false, updatable = false)
    private Partner partner;
}
