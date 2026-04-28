package com.moovpark.moovparkbackend.models;

import com.fasterxml.jackson.annotation.JsonProperty;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

/**
 * GalleryImage — anh co so vat chat / hoat dong hien thi tren landing.
 *
 * WHY tach bang rieng (khong gop vao Banner / Event.gallery)?
 *   → Gallery la "facility showcase" thuong xuyen → can CRUD doc lap, sort,
 *     toggle visibility. Banner la promo time-limited, Event.gallery scope theo
 *     1 event cu the. 3 use case khac nhau.
 *
 * WHY caption co i18n nhung alt khong?
 *   → Caption la noi dung visitor doc → can dich. Alt la a11y/SEO meta — nen
 *     viet o ngon ngu source, screen reader xu ly OK voi alt source-language.
 */
@Entity
@Table(name = "gallery_images")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class GalleryImage extends BaseEntity {

    @Column(name = "partner_id", nullable = false)
    private Integer partnerId;

    @Column(nullable = false, columnDefinition = "NVARCHAR(MAX)")
    private String url;

    /** Alt text cho a11y/SEO (KHONG i18n). */
    @Column(columnDefinition = "NVARCHAR(255)")
    private String alt;

    /** Caption hover/lightbox. CO i18n. */
    @Column(columnDefinition = "NVARCHAR(255)")
    private String caption;

    @Column(name = "caption_i18n", columnDefinition = "NVARCHAR(MAX)")
    @jakarta.persistence.Convert(converter = com.moovpark.moovparkbackend.utils.JsonMapConverter.class)
    private java.util.Map<String, String> captionI18n;

    @Column(name = "display_order")
    @Builder.Default
    private Integer displayOrder = 0;

    @JsonProperty("isActive")
    @Column(name = "is_active")
    @Builder.Default
    private Boolean isActive = true;
}
