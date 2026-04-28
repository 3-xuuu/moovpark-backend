package com.moovpark.moovparkbackend.models;

import com.fasterxml.jackson.annotation.JsonProperty;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

/**
 * SafetyPillar — tru cot cam ket an toan hien thi tren landing.
 *
 * WHY cho phep tenant override default 6 pillars?
 *   → MoovPark co 6 pillar mac dinh (PCCC, CCTV, MoovPass...). Mot so partner co
 *     bo sung dac biet (chung nhan ISO, doi tac y te...) → can co kha nang them.
 *     Bang nay store cac pillar partner curate; neu rong, frontend rot ve default.
 */
@Entity
@Table(name = "safety_pillars")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class SafetyPillar extends BaseEntity {

    @Column(name = "partner_id", nullable = false)
    private Integer partnerId;

    /** Ten lucide icon: "ShieldCheck", "Camera", "HeartPulse"... */
    @Column(name = "icon_name", columnDefinition = "VARCHAR(50)")
    private String iconName;

    @Column(nullable = false, columnDefinition = "NVARCHAR(255)")
    private String title;

    @Column(name = "title_i18n", columnDefinition = "NVARCHAR(MAX)")
    @jakarta.persistence.Convert(converter = com.moovpark.moovparkbackend.utils.JsonMapConverter.class)
    private java.util.Map<String, String> titleI18n;

    @Column(nullable = false, columnDefinition = "NVARCHAR(MAX)")
    private String description;

    @Column(name = "description_i18n", columnDefinition = "NVARCHAR(MAX)")
    @jakarta.persistence.Convert(converter = com.moovpark.moovparkbackend.utils.JsonMapConverter.class)
    private java.util.Map<String, String> descriptionI18n;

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
