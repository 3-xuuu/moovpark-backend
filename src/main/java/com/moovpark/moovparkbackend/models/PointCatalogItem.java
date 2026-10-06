package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.PointCatalogCategory;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;

/**
 * Món bán bằng điểm (V22, docs/WALLET_POINTS_PLAN.md §3.1).
 *
 * <p>{@link #sellerNodeId} là người bán: tổ hợp, hoặc một khu của tổ hợp (luật 10). Món của khu
 * cho thuê luôn {@code acceptsBonus = false} (luật 8) — {@code PointCatalogServiceImpl} ép khi lưu.</p>
 */
@Entity
@Table(name = "point_catalog_items")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class PointCatalogItem extends BaseEntity {

    @Column(name = "root_partner_id", nullable = false)
    private Integer rootPartnerId;

    @Column(name = "seller_node_id", nullable = false)
    private Integer sellerNodeId;

    @Column(name = "name", nullable = false, length = 160)
    private String name;

    /** Bản dịch tự động của {@link #name} — JSON {"vi":"...","en":"..."}, TranslationListener ghi (§7.16). */
    @Column(name = "name_i18n", columnDefinition = "TEXT")
    @Convert(converter = com.moovpark.moovparkbackend.utils.JsonMapConverter.class)
    private java.util.Map<String, String> nameI18n;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false, length = 20)
    private PointCatalogCategory category;

    @Column(name = "price_points", nullable = false)
    private int pricePoints;

    @Column(name = "image_url", length = 500)
    private String imageUrl;

    @Column(name = "accepts_bonus", nullable = false)
    private boolean acceptsBonus;

    /** Thuế suất GTGT (%) — hoá đơn lập lúc tiêu theo từng món (Q7). {@code null} = kế toán chưa nhập. */
    @Column(name = "vat_rate", precision = 5, scale = 2)
    private BigDecimal vatRate;

    @Column(name = "active", nullable = false)
    private boolean active;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;
}
