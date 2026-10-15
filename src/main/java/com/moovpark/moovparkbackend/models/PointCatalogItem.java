package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.PointCatalogCategory;
import com.moovpark.moovparkbackend.models.enums.PointType;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import com.fasterxml.jackson.databind.JsonNode;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Món bán bằng điểm (V22, docs/WALLET_POINTS_PLAN.md §3.1).
 *
 * <p>{@link #sellerNodeId} là người bán: tổ hợp, hoặc một khu của tổ hợp. Khu cho thuê chỉ có món
 * {@link PointType#PAID}; quà {@link PointType#REWARD} chỉ do tổ hợp / khu tự vận hành quản lý.</p>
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

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "point_type", nullable = false, length = 10)
    private PointType pointType = PointType.PAID;

    /** Thuế suất GTGT (%) của món, chỉ dùng cho bảng kê / đối soát; VAT khách đã ghi lúc nạp điểm. */
    @Column(name = "vat_rate", precision = 5, scale = 2)
    private BigDecimal vatRate;

    @Column(name = "sku", length = 80) private String sku;
    @Column(name = "barcode", length = 120) private String barcode;
    @Builder.Default @Column(name = "track_stock", nullable = false) private boolean trackStock = false;
    @Builder.Default @Column(name = "stock_qty", nullable = false) private int stockQty = 0;
    @Builder.Default @Column(name = "low_stock_threshold", nullable = false) private int lowStockThreshold = 0;
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "option_groups", columnDefinition = "jsonb") private JsonNode optionGroups;

    @Column(name = "active", nullable = false)
    private boolean active;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;
}
