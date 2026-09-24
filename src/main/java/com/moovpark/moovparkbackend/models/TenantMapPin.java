package com.moovpark.moovparkbackend.models;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;

/**
 * TenantMapPin â€” 1 marker tren map, link toi 1 Zone (Partner type=PARTNER, parent=COMPLEX).
 *
 * WHY pin link toi Zone thay vi standalone label?
 *   -> Zone da co name/description/programs/imageUrl. Pin chi can luu vi tri
 *      tren anh, click vao thi FE jump toi zone -> single source of truth.
 *      Tranh "duplicate label" giua pin va zone.
 *
 * WHY x/y la BigDecimal thay vi double?
 *   -> Truc co tolerance 0..100 voi 3 chu so thap phan. BigDecimal dam bao
 *      khong bi loi rounding khi roundtrip qua JSON/DB. Drag pin nhuan voi
 *      step ~0.01% van dat duoc.
 */
@Entity
@Table(name = "tenant_map_pins")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class TenantMapPin extends BaseEntity {

    @Column(name = "map_id", nullable = false, insertable = false, updatable = false)
    private Integer mapId;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "map_id", nullable = false)
    private TenantMap map;

    @Column(name = "zone_partner_id", nullable = false)
    private Integer zonePartnerId;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "zone_partner_id", referencedColumnName = "id", insertable = false, updatable = false)
    private Partner zone;

    /** % theo chieu rong cua anh, 0..100. Origin top-left. */
    @Column(name = "x_percent", nullable = false, precision = 6, scale = 3)
    private BigDecimal xPercent;

    /** % theo chieu cao cua anh, 0..100. */
    @Column(name = "y_percent", nullable = false, precision = 6, scale = 3)
    private BigDecimal yPercent;

    /**
     * Optional override label hien tren pin. Null -> FE dung Zone.name.
     *
     * WHY co customLabel?
     *   -> Doi khi marketing muon label ngan gon ("Lab A") thay vi
     *      ten zone day du ("Innovation Laboratory Zone"). Override
     *      tai pin level cho linh hoat ma khong dung den ten zone.
     */
    @Column(name = "custom_label", length = 120, columnDefinition = "VARCHAR(120)")
    private String customLabel;

    @Column(name = "custom_label_i18n", columnDefinition = "TEXT")
    @Convert(converter = com.moovpark.moovparkbackend.utils.JsonMapConverter.class)
    private java.util.Map<String, String> customLabelI18n;

    /**
     * Icon archetype hint cho FE: "lab" | "gym" | "sports" | "lawn" | ...
     * Null -> FE auto suy ra tu Zone.type hoac fallback default.
     */
    @Column(name = "icon_key", length = 40)
    private String iconKey;

    @Column(name = "display_order", nullable = false)
    @Builder.Default
    private Integer displayOrder = 0;
}
