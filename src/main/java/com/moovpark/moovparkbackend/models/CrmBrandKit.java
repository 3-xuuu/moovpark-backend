package com.moovpark.moovparkbackend.models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Một bộ thương hiệu của thư CRM. {@code marketCode} null là bộ mặc định toàn cầu; có mã nước là ghi đè riêng nước đó.
 * Trường nào null nghĩa là kế thừa từ bộ mặc định rồi tới cấu hình yml (xem {@code CrmBrandKitService.resolve}).
 */
@Entity
@Table(name = "crm_brand_kits")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CrmBrandKit {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "market_code", length = 2)
    private String marketCode;

    @Column(name = "brand_name", length = 80)
    private String brandName;

    @Column(name = "logo_url", length = 500)
    private String logoUrl;

    @Column(name = "logo_dark_url", length = 500)
    private String logoDarkUrl;

    @Column(name = "logo_width")
    private Integer logoWidth;

    @Column(name = "primary_color", length = 7)
    private String primaryColor;

    @Column(name = "secondary_color", length = 7)
    private String secondaryColor;

    @Column(name = "accent_color", length = 7)
    private String accentColor;

    @Column(name = "text_color", length = 7)
    private String textColor;

    @Column(name = "page_bg_color", length = 7)
    private String pageBgColor;

    @Column(name = "footer_bg_color", length = 7)
    private String footerBgColor;

    @Column(name = "font_key", length = 20)
    private String fontKey;

    @Column(name = "company_name", length = 120)
    private String companyName;

    @Column(length = 160)
    private String tagline;

    @Column(name = "legal_address", length = 400)
    private String legalAddress;

    @Column(name = "site_url", length = 300)
    private String siteUrl;

    @Column(name = "privacy_url", length = 300)
    private String privacyUrl;

    /** JSON {@code {"facebook":"https://..."}}. Đọc/ghi qua {@code CrmBrandKitService}. */
    @Column(columnDefinition = "TEXT")
    private String social;

    @Column(name = "footer_text", length = 500)
    private String footerText;

    @Column(name = "signature_style", length = 10)
    private String signatureStyle;

    @Column(nullable = false)
    @Builder.Default
    private Integer revision = 0;

    @Column(name = "updated_by_user_id")
    private Integer updatedByUserId;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private LocalDateTime updatedAt = LocalDateTime.now();
}
