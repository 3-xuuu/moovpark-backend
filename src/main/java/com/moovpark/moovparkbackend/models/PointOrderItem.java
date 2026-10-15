package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.PointType;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import com.fasterxml.jackson.databind.JsonNode;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Dòng đơn tiêu điểm — chụp tên, giá, loại điểm và thuế suất LÚC BÁN. Sửa danh mục sau đó
 * không đổi đơn cũ hay bảng kê hoá đơn (Q7). {@code itemId} null = "nhập số điểm".
 */
@Entity
@Table(name = "point_order_items")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class PointOrderItem extends BaseEntity {

    @Column(name = "order_id", nullable = false)
    private Integer orderId;

    @Column(name = "item_id")
    private Integer itemId;

    @Column(name = "name_snapshot", nullable = false, length = 160)
    private String nameSnapshot;

    @Column(name = "unit_points", nullable = false)
    private int unitPoints;

    @Column(name = "quantity", nullable = false)
    private int quantity;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "point_type_snapshot", nullable = false, length = 10)
    private PointType pointType = PointType.PAID;

    @Column(name = "vat_rate_snapshot", precision = 5, scale = 2)
    private BigDecimal vatRateSnapshot;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "options_snapshot", columnDefinition = "jsonb")
    private JsonNode optionsSnapshot;

    @Column(name = "note", length = 200)
    private String note;
}
