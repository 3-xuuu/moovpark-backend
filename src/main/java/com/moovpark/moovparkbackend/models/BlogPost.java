package com.moovpark.moovparkbackend.models;

import com.fasterxml.jackson.annotation.JsonProperty;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;

/**
 * BlogPost — bai viet blog per-tenant (gan subdomain landing cua 1 COMPLEX).
 *
 * WHY mirror Faq (i18n cache + source/translated tach roi)?
 *   → Cung mo hinh content cong khai da ngu: admin nhap 1 lang (sourceLang cua
 *     partner), Azure dich 5 lang con lai vao *_i18n qua TranslationListener.
 *     Public endpoint pick theo lang nguoi xem.
 *
 * WHY category la VARCHAR thay vi @Enumerated?
 *   → Tranh DB CHECK constraint cung nhac khi them gia tri moi (gotcha he thong:
 *     ddl-auto khong tu sua CHECK cu). FE rang buoc tap gia tri
 *     FRANCHISE/BRANCH/NEWS/GENERAL; BE luu raw string → mo cho category tuong lai.
 */
@Entity
@Table(name = "blog_posts",
        uniqueConstraints = @UniqueConstraint(name = "uk_blog_partner_slug",
                columnNames = {"partner_id", "slug"}))
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class BlogPost extends BaseEntity {

    @Column(name = "partner_id", nullable = false)
    private Integer partnerId;

    /** URL-friendly key, unique trong pham vi 1 partner → route /blog/{slug}. */
    @Column(nullable = false, length = 160)
    private String slug;

    @Column(nullable = false, columnDefinition = "VARCHAR(255)")
    private String title;

    @Column(name = "title_i18n", columnDefinition = "TEXT")
    @jakarta.persistence.Convert(converter = com.moovpark.moovparkbackend.utils.JsonMapConverter.class)
    private java.util.Map<String, String> titleI18n;

    /** Tom tat ngan hien o card list. */
    @Column(columnDefinition = "TEXT")
    private String excerpt;

    @Column(name = "excerpt_i18n", columnDefinition = "TEXT")
    @jakarta.persistence.Convert(converter = com.moovpark.moovparkbackend.utils.JsonMapConverter.class)
    private java.util.Map<String, String> excerptI18n;

    /** Noi dung day du (markdown/HTML do admin nhap). */
    @Column(columnDefinition = "TEXT")
    private String content;

    @Column(name = "content_i18n", columnDefinition = "TEXT")
    @jakarta.persistence.Convert(converter = com.moovpark.moovparkbackend.utils.JsonMapConverter.class)
    private java.util.Map<String, String> contentI18n;

    @Column(name = "cover_image_url")
    private String coverImageUrl;

    /** FRANCHISE | BRANCH | NEWS | GENERAL — phan loai phuc vu "nhuong quyen / chi nhanh". */
    @Column(length = 30)
    @Builder.Default
    private String category = "GENERAL";

    @Column(name = "display_order")
    @Builder.Default
    private Integer displayOrder = 0;

    @JsonProperty("isPublished")
    @Column(name = "is_published")
    @Builder.Default
    private Boolean isPublished = false;

    @Column(name = "published_at")
    private LocalDateTime publishedAt;
}
