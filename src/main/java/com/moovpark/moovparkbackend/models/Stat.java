package com.moovpark.moovparkbackend.models;

import com.fasterxml.jackson.annotation.JsonProperty;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

/**
 * Stat â€” KPI counter hien thi tren landing (5000+ Students, 98% Satisfaction...).
 *
 * WHY iconName la String thay vi enum?
 *   â†’ Lucide icon set co 1000+ icons. Enum se bi out-of-sync khi lucide update.
 *     Frontend co 1 map string â†’ component (giong zoneIconMap trong StandardDirectory).
 *
 * WHY value la Long?
 *   â†’ Sau khi tenant vuot 2 ty (vd "2.000.000.000+ phut hoc"), Integer khong du.
 *     Long du cho moi use case marketing.
 */
@Entity
@Table(name = "stats")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class Stat extends BaseEntity {

    @Column(name = "partner_id", nullable = false)
    private Integer partnerId;

    /** Ten lucide icon: "Users", "Star", "Award"... â€” frontend map sang component. */
    @Column(name = "icon_name", columnDefinition = "VARCHAR(50)")
    private String iconName;

    /** Tri so KPI. */
    @Column(nullable = false)
    @Builder.Default
    private Long value = 0L;

    /** Hau to: "+", "%", "K", "M". */
    @Column(columnDefinition = "VARCHAR(10)")
    private String suffix;

    /** Nhan: "Happy Students", "Parent Satisfaction"... CO i18n. */
    @Column(nullable = false, columnDefinition = "VARCHAR(255)")
    private String label;

    @Column(name = "label_i18n", columnDefinition = "TEXT")
    @jakarta.persistence.Convert(converter = com.moovpark.moovparkbackend.utils.JsonMapConverter.class)
    private java.util.Map<String, String> labelI18n;

    /** Color hex: "#50cddf", "#ff924e"... */
    @Column(columnDefinition = "VARCHAR(20)")
    private String accent;

    @Column(name = "display_order")
    @Builder.Default
    private Integer displayOrder = 0;

    @JsonProperty("isActive")
    @Column(name = "is_active")
    @Builder.Default
    private Boolean isActive = true;
}
